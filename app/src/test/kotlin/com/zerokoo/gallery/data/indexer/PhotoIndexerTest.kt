package com.zerokoo.gallery.data.indexer

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.core.common.DefaultTimeProvider
import com.zerokoo.gallery.data.repository.CalendarRepositoryImpl
import com.zerokoo.gallery.data.room.entity.PhotoIndexEntity
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.InMemoryRoomRule
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.YearMonth
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class PhotoIndexerTest {
    @get:Rule val rule = InMemoryRoomRule()

    private val source = FakeMediaStorePhotoSource()
    private val tokenFile =
        java.io.File
            .createTempFile("gen", ".preferences_pb")
            .apply { deleteOnExit() }
    private val token =
        GenerationToken(
            PreferenceDataStoreFactory.create(
                scope = TestScope(UnconfinedTestDispatcher()),
            ) { tokenFile },
        )
    private val indexer by lazy {
        PhotoIndexer(
            source = source,
            db = rule.db,
            photoIndexDao = rule.db.photoIndexDao(),
            favoriteDao = rule.db.favoriteDao(),
            albumDao = rule.db.albumDao(),
            generationToken = token,
            batchSize = 10,
        )
    }

    @Test fun `populateIndex inserts all photos into photo_index`() =
        runTest {
            source.setPhotos(
                listOf(
                    photo(1L, dateTakenUtc = 100L, dateModifiedUtc = 1L, bucketId = 10L),
                    photo(2L, dateTakenUtc = 200L, dateModifiedUtc = 2L, bucketId = 10L),
                    photo(3L, dateTakenUtc = 300L, dateModifiedUtc = 3L, bucketId = 11L),
                ),
            )
            indexer.populateIndex()
            rule.db.photoIndexDao().allIdsForSync() shouldContainExactlyInAnyOrder listOf(1L, 2L, 3L)
        }

    @Test fun `populateIndex stores dateModified for mutation detection`() =
        runTest {
            source.setPhotos(listOf(photo(1L, dateTakenUtc = 100L, dateModifiedUtc = 999L, bucketId = 10L)))
            indexer.populateIndex()
            val row =
                rule.db
                    .photoIndexDao()
                    .rowsForSync()
                    .single()
            row.dateModified shouldBe 999L
        }

    @Test fun `populateIndex handles batches larger than batchSize`() =
        runTest {
            val many = (1L..25L).map { photo(it, dateTakenUtc = it * 100L, dateModifiedUtc = it) }
            source.setPhotos(many)
            indexer.populateIndex()
            rule.db.photoIndexDao().count() shouldBe 25
        }

    @Test fun `populateIndex is idempotent — running twice does not duplicate`() =
        runTest {
            source.setPhotos(listOf(photo(1L), photo(2L), photo(3L)))
            indexer.populateIndex()
            indexer.populateIndex()
            rule.db.photoIndexDao().count() shouldBe 3
        }

    @Test fun `populateIndex writes the generation token`() =
        runTest {
            source.setPhotos(listOf(photo(1L)))
            indexer.populateIndex()
            token.last() shouldBe source.generationToken()
        }

    @Test fun `incrementalSync detects new arrivals`() =
        runTest {
            source.setPhotos(listOf(photo(1L), photo(2L)))
            indexer.populateIndex()

            source.add(photo(3L, dateTakenUtc = 999L))
            indexer.incrementalSync()

            rule.db.photoIndexDao().allIdsForSync() shouldContainExactlyInAnyOrder listOf(1L, 2L, 3L)
        }

    @Test fun `incrementalSync detects departures`() =
        runTest {
            source.setPhotos(listOf(photo(1L), photo(2L), photo(3L)))
            indexer.populateIndex()

            source.delete(2L)
            indexer.incrementalSync()

            rule.db.photoIndexDao().allIdsForSync() shouldContainExactlyInAnyOrder listOf(1L, 3L)
        }

    @Test fun `예전에 1970년으로 담은 색인은 고친 때가 같아도 다시 쓴다`() =
        runTest {
            rule.db.photoIndexDao().upsertAll(listOf(PhotoIndexEntity(1L, dateTakenUtc = 0L, dateModified = NOV_2023, bucketId = 1L)))
            source.setPhotos(listOf(photo(1L, dateTakenUtc = NOV_2023, dateModifiedUtc = NOV_2023)))

            indexer.incrementalSync() shouldBe true

            val days =
                CalendarRepositoryImpl(
                    rule.db.photoIndexDao(),
                    DefaultTimeProvider,
                    flowOf(ZoneOffset.UTC),
                    flowOf(Unit),
                    flowOf(emptySet()),
                )
            days.daysFlow(YearMonth.of(1970, 1)).first() shouldBe emptyMap()
            days
                .daysFlow(YearMonth.of(2023, 11))
                .first()
                .values
                .map { it.count } shouldBe listOf(1)
        }

    @Test fun `5만 장이 한꺼번에 사라져도 맞추기가 끝난다`() =
        runTest {
            rule.db.photoIndexDao().upsertAll((1L..50_000L).map { PhotoIndexEntity(it, 1L, 1L, 1L) })
            source.setPhotos(listOf(photo(50_001L)))

            indexer.incrementalSync() shouldBe true

            rule.db.photoIndexDao().allIdsForSync() shouldBe listOf(50_001L)
        }

    @Test fun `다른 앱이 사진을 더하거나 지우면 격자와 휴지통을 새로 읽는다`() =
        runTest {
            source.setPhotos(listOf(photo(1L), photo(2L, isTrashed = true)))
            indexer.populateIndex()

            val grid = source.revision.value
            source.add(photo(3L))
            indexer.incrementalSync()
            source.revision.value shouldNotBe grid

            val trash = source.revision.value
            source.delete(2L)
            indexer.incrementalSync()
            source.revision.value shouldNotBe trash
        }

    @Test fun `바뀐 것이 없으면 격자를 새로 읽지 않는다`() =
        runTest {
            source.setPhotos(listOf(photo(1L)))
            indexer.populateIndex()
            val grid = source.revision.value

            indexer.incrementalSync()
            indexer.populateIndex()

            source.revision.value shouldBe grid
        }

    @Test fun `첫 색인을 만드는 동안만 진행률이 오르고, 다시 만들 때는 알리지 않는다`() =
        runTest {
            source.setPhotos((1L..40L).map { photo(it) })
            val seen = mutableListOf<Int?>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { indexer.firstIndexPercent.collect { seen += it } }

            indexer.populateFirstIndex()
            seen shouldBe listOf(null, 0, 25, 50, 75, null)

            seen.clear()
            indexer.populateIndex()
            seen.filterNotNull() shouldBe emptyList()
        }

    @Test fun `첫 색인은 한 번만 만들고, 권한이 없어 빈 것은 치지 않는다`() =
        runTest {
            source.setPhotos(listOf(photo(1L)))
            source.allowOnly()
            indexer.populateFirstIndex()
            indexer.hasFirstIndex() shouldBe false

            source.allowAll()
            indexer.populateFirstIndex()
            indexer.hasFirstIndex() shouldBe true

            val reads = source.reads
            indexer.populateFirstIndex()
            source.reads shouldBe reads
        }

    private companion object {
        const val NOV_2023 = 1_700_000_000_000L
    }
}
