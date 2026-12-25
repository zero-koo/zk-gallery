package com.zerokoo.gallery.data.indexer

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.InMemoryRoomRule
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import io.kotest.common.ExperimentalKotest
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.bind
import io.kotest.property.arbitrary.choice
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.long
import io.kotest.property.arbitrary.map
import io.kotest.property.checkAll
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PhotoIndexerPropertyTest {
    @get:Rule val rule = InMemoryRoomRule()

    sealed interface Op {
        data class Add(
            val id: Long,
        ) : Op

        data class Delete(
            val id: Long,
        ) : Op

        data class Mutate(
            val id: Long,
            val newDateModified: Long,
        ) : Op
    }

    private val addArb: Arb<Op> = Arb.long(1L..10L).map { id -> Op.Add(id) }
    private val deleteArb: Arb<Op> = Arb.long(1L..10L).map { id -> Op.Delete(id) }
    private val mutateArb: Arb<Op> =
        Arb.bind(Arb.long(1L..10L), Arb.long(1L..1000L)) { id, mod ->
            Op.Mutate(id, mod)
        }
    private val opArb: Arb<Op> = Arb.choice(addArb, deleteArb, mutateArb)

    @Test
    @OptIn(ExperimentalKotest::class)
    fun `photo_index converges to MediaStore for any op sequence`() =
        runTest {
            checkAll(PropTestConfig(iterations = 50), Arb.list(opArb, 1..20)) { ops ->
                // Fresh state per iteration.
                rule.db.clearAllTables()
                val source = FakeMediaStorePhotoSource()
                val tokenFile =
                    java.io.File
                        .createTempFile("gen", ".preferences_pb")
                        .apply { deleteOnExit() }
                val token =
                    GenerationToken(
                        androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(
                            scope = kotlinx.coroutines.test.TestScope(kotlinx.coroutines.test.UnconfinedTestDispatcher()),
                        ) { tokenFile },
                    )
                val indexer =
                    PhotoIndexer(
                        source,
                        db = rule.db,
                        photoIndexDao = rule.db.photoIndexDao(),
                        favoriteDao = rule.db.favoriteDao(),
                        albumDao = rule.db.albumDao(),
                        generationToken = token,
                        batchSize = 10,
                    )

                // Reference model
                val model = HashMap<Long, Long>() // id -> dateModified

                for (op in ops) {
                    when (op) {
                        is Op.Add -> {
                            if (op.id !in model) {
                                val p = photo(op.id, dateModifiedUtc = 1L)
                                source.add(p)
                                model[op.id] = 1L
                            }
                        }

                        is Op.Delete -> {
                            source.delete(op.id)
                            model.remove(op.id)
                        }

                        is Op.Mutate -> {
                            if (model.containsKey(op.id)) {
                                source.mutate(op.id) { it.copy(dateModifiedUtc = op.newDateModified) }
                                model[op.id] = op.newDateModified
                            }
                        }
                    }
                }

                indexer.incrementalSync()

                val indexIds =
                    rule.db
                        .photoIndexDao()
                        .allIdsForSync()
                        .toSet()
                assert(indexIds == model.keys) {
                    "Set mismatch.\nOps=$ops\nIndex=$indexIds\nModel=${model.keys}"
                }
                val indexRows =
                    rule.db
                        .photoIndexDao()
                        .rowsForSync()
                        .associate { it.mediaStoreId to it.dateModified }
                assert(indexRows == model) {
                    "dateModified mismatch.\nOps=$ops\nIndex=$indexRows\nModel=$model"
                }
            }
        }
}
