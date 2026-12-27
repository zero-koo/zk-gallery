package com.zerokoo.gallery.data.room

import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.data.model.TagPath
import com.zerokoo.gallery.data.room.entity.AlbumMemberEntity
import com.zerokoo.gallery.data.room.entity.FavoriteEntity
import com.zerokoo.gallery.data.room.entity.PhotoIndexEntity
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/** 저장하는 도중에 연 화면들도 저장한 것을 본다. 쓰는 동안 옛 것을 읽을 수 있게 메모리가 아니라 앱처럼 파일에 둔다. */
@RunWith(AndroidJUnit4::class)
class ChangesWhileOpeningTest {
    private val db = AppDatabase.open(ApplicationProvider.getApplicationContext())

    @After
    fun close() = db.close()

    @Test
    fun `screens opened while an album changes show the change`() =
        runBlocking<Unit> {
            val album = db.albumDao().createAlbum("여행", 1L)
            seenBy(db.albumDao().membersFlow(album)) { db.albumDao().addMembers(listOf(AlbumMemberEntity(album, 1L, 1L))) } shouldBe BOTH
        }

    @Test
    fun `screens opened while a favorite changes show the change`() =
        runBlocking<Unit> {
            seenBy(db.favoriteDao().favoriteIdsFlow()) { db.favoriteDao().insert(FavoriteEntity(1L, 1L)) } shouldBe BOTH
        }

    @Test
    fun `screens opened while a tag changes show the change`() =
        runBlocking<Unit> {
            seenBy(db.tagDao().allMembersFlow()) { db.tagDao().tag(TagPath("여행"), setOf(1L)) } shouldBe BOTH
        }

    @Test
    fun `screens opened while the photos of a day change show the change`() =
        runBlocking<Unit> {
            seenBy(db.photoIndexDao().takenBetween(0L, 10L)) {
                db.photoIndexDao().upsertAll(listOf(PhotoIndexEntity(1L, dateTakenUtc = 5L, dateModified = 5L, bucketId = 1L)))
            } shouldBe BOTH
        }

    /** 비어 있던 것에 하나를 넣는 [write] 가 끝나기 전에 [rows] 를 둘이 듣기 시작한다. 다 저장한 뒤에 둘이 저마다 본 줄 수를 준다. */
    private suspend fun seenBy(
        rows: Flow<List<*>>,
        write: suspend () -> Unit,
    ): List<Int?> =
        withContext(Dispatchers.Default) {
            val seen = List(2) { MutableStateFlow<Int?>(null) }
            val both = combine(seen) { it.toList() }
            val written = CompletableDeferred<Unit>()
            val maySave = CompletableDeferred<Unit>()
            val saving =
                launch {
                    db.withTransaction {
                        write()
                        written.complete(Unit)
                        maySave.await()
                    }
                }
            written.await()
            val screens = seen.map { launch { rows.collect { now -> it.value = now.size } } }
            // 하나라도 옛 것을 읽으면 바로 저장한다. 화면이 저장이 끝나기를 기다리면 아무도 읽지 않으니 500ms 뒤에 저장한다.
            withTimeoutOrNull(500L) { both.first { now -> now.any { it != null } } }
            maySave.complete(Unit)
            saving.join()
            withTimeoutOrNull(5_000L) { both.first { it == BOTH } }
            screens.forEach { it.cancelAndJoin() }
            seen.map { it.value }
        }

    private companion object {
        val BOTH = listOf(1, 1)
    }
}
