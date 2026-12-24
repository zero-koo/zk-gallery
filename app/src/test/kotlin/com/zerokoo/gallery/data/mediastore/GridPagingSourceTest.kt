package com.zerokoo.gallery.data.mediastore

import android.Manifest
import android.app.Application
import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.OperationCanceledException
import android.provider.MediaStore
import androidx.paging.PagingConfig
import androidx.paging.PagingSource.LoadResult
import androidx.paging.testing.TestPager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.data.model.Photo
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class GridPagingSourceTest {

    private val media = Robolectric.buildContentProvider(NumberedPhotos::class.java).create(MediaStore.AUTHORITY).get()
    private val source = AndroidMediaStorePhotoSource(ApplicationProvider.getApplicationContext())
    private val config = PagingConfig(pageSize = 60, initialLoadSize = 180)

    @Test fun `가운데에서 새로 읽어도 앞뒤로 빠지거나 겹치는 사진이 없다`() = runTest {
        media.total = 500
        for (start in listOf(0, 1, 59, 60, 119, 120, 200, 499)) {
            val pager = TestPager(config, source.pagingSourceForBucket(1L))
            pager.refresh(initialKey = start)
            while (pager.prepend() != null) Unit
            while (pager.append() != null) Unit
            pager.getPages().flatMap { page -> page.data.map { it.mediaStoreId } } shouldBe (0L until 500L).toList()
        }
    }

    @Test fun `새로 읽는 자리는 보던 사진을 담는다`() = runTest {
        media.total = 500
        val pager = TestPager(config, source.pagingSourceForBucket(1L))
        pager.refresh(initialKey = 200)
        pager.prepend()
        val state = pager.getPagingState(anchorPosition = 100)
        val seen = state.pages.flatMap { it.data }[100].mediaStoreId

        val key = source.pagingSourceForBucket(1L).getRefreshKey(state)

        val again = TestPager(config, source.pagingSourceForBucket(1L)).refresh(initialKey = key)
        (seen in again.shouldBeInstanceOf<LoadResult.Page<Int, Photo>>().data.map { it.mediaStoreId }) shouldBe true
    }

    @Test fun `보던 자리보다 사진이 줄어도 남은 사진이 나온다`() = runTest {
        media.total = 10
        val page = TestPager(config, source.pagingSourceForBucket(1L)).refresh(initialKey = 400)
        page.shouldBeInstanceOf<LoadResult.Page<Int, Photo>>().data.map { it.mediaStoreId } shouldBe (0L until 10L).toList()
    }

    @Test fun `버려진 읽기는 MediaStore 의 질의를 멈춘다`() = runBlocking<Unit> {
        media.blocks = true
        val load = launch(Dispatchers.Default) { TestPager(config, source.pagingSourceForBucket(1L)).refresh() }
        media.started.await(5, TimeUnit.SECONDS) shouldBe true

        withTimeout(5_000L) { load.cancelAndJoin() }

        media.canceled shouldBe true
    }

    @Test fun `일부 허용에서 고른 사진을 바꾸면 이어 붙이지 않는다`() = runTest {
        media.total = 500
        val pager = TestPager(config, source.pagingSourceForBucket(1L))
        pager.refresh()
        pager.append().shouldBeInstanceOf<LoadResult.Page<Int, Photo>>()

        media.total = 501 // 고른 사진을 바꿔도 세대 번호는 오르지 않는다.

        pager.append().shouldBeInstanceOf<LoadResult.Invalid<Int, Photo>>()
    }

    @Test fun `새로 읽기 전에 사진이 늘거나 줄면 이어 붙이지 않는다`() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_EXTERNAL_STORAGE)
        media.total = 500
        for (after in listOf(501, 499)) {
            val pager = TestPager(config, source.pagingSourceForBucket(1L))
            pager.refresh()
            media.total = after
            media.generation++

            pager.append().shouldBeInstanceOf<LoadResult.Invalid<Int, Photo>>()
        }
    }

    @Test fun `첫 쪽을 읽는 사이에 바뀌어도 첫 쪽은 보여 준다`() = runTest {
        media.total = 10
        media.changesWhileReading = true
        TestPager(config, source.pagingSourceForBucket(1L)).refresh().shouldBeInstanceOf<LoadResult.Page<Int, Photo>>()
    }

    @Test fun `사진이 바뀌었다고 하면 기기 앨범과 휴지통이 모두 새로 읽는다`() {
        val sources = listOf(source.pagingSourceForBucket(1L), source.pagingSourceTrashed())
        source.markChanged()
        sources.map { it.invalid } shouldBe listOf(true, true)
    }

    /** id 가 0 부터 차례인 사진을 주는 MediaStore. 순서는 기기 테스트가 본다. */
    class NumberedPhotos : ContentProvider() {
        @Volatile var total = 0
        @Volatile var generation = 1L
        @Volatile var changesWhileReading = false
        @Volatile var blocks = false
        @Volatile var canceled = false
        val started = CountDownLatch(1)

        override fun query(uri: Uri, projection: Array<String>?, args: Bundle?, signal: CancellationSignal?): Cursor {
            if (blocks) {
                started.countDown()
                repeat(300) {
                    if (signal?.isCanceled == true) { canceled = true; throw OperationCanceledException() }
                    Thread.sleep(10L)
                }
            }
            if (changesWhileReading) generation++
            val offset = args!!.getInt(ContentResolver.QUERY_ARG_OFFSET)
            val limit = args.getInt(ContentResolver.QUERY_ARG_LIMIT, total)
            return MatrixCursor(projection!!).apply {
                for (id in offset until minOf(offset + limit, total)) {
                    newRow().add(MediaStore.Images.Media._ID, id).add(MediaStore.Images.Media.DATE_MODIFIED, 1)
                        .add(MediaStore.Images.Media.IS_TRASHED, 0)
                }
            }
        }

        /** MediaStore.getGeneration 이 묻는다. */
        override fun call(authority: String, method: String, arg: String?, extras: Bundle?) =
            Bundle().apply { putLong(Intent.EXTRA_INDEX, generation) }

        override fun onCreate() = true
        override fun query(u: Uri, p: Array<String>?, s: String?, a: Array<String>?, o: String?) = error("쓰지 않는다")
        override fun getType(uri: Uri) = null
        override fun insert(uri: Uri, values: ContentValues?) = null
        override fun delete(uri: Uri, s: String?, a: Array<String>?) = 0
        override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<String>?) = 0
    }
}
