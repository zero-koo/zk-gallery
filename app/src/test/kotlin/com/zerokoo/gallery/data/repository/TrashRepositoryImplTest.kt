package com.zerokoo.gallery.data.repository

import android.content.IntentSender
import androidx.paging.PagingConfig
import androidx.paging.testing.asSnapshot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TrashRepositoryImplTest {

    private val source = FakeMediaStorePhotoSource()
    private val repo: TrashRepository = TrashRepositoryImpl(source, mutations = null, pagingConfig = PagingConfig(10))

    @Test fun `trashedPagingFlow returns only trashed photos`() = runTest {
        source.setPhotos(listOf(
            photo(1L, isTrashed = false),
            photo(2L, isTrashed = true),
            photo(3L, isTrashed = true),
            photo(4L, isTrashed = false),
        ))
        val snapshot = repo.trashedPagingFlow().asSnapshot { }
        snapshot.map { it.mediaStoreId } shouldContainExactlyInAnyOrder listOf(2L, 3L)
    }

    @Test fun `queryTrashedIds on source returns only trashed photo ids`() = runTest {
        source.setPhotos(listOf(
            photo(1L, isTrashed = false),
            photo(2L, isTrashed = true),
            photo(3L, isTrashed = true),
        ))
        source.queryTrashedIds() shouldContainExactlyInAnyOrder listOf(2L, 3L)
    }

    @Test fun `비우기는 한 요청에 담을 수 없는 수여도 휴지통의 사진을 모두 지운다`() = runTest {
        val requested = mutableListOf<List<Long>>()
        val mutations = mockk<AndroidPhotoMutations> {
            every { buildDeletePermanentlyRequest(capture(requested)) } returns mockk<IntentSender>()
        }
        source.setPhotos((1L..4_001L).map { photo(it, isTrashed = true) } + photo(5_000L))

        TrashRepositoryImpl(source, mutations).buildEmptyTrashRequests() shouldHaveSize 3

        requested.forEach { it.size shouldBeLessThanOrEqual 2_000 }
        requested.flatten() shouldContainExactlyInAnyOrder (1L..4_001L).toList()
    }

    @Test fun `휴지통이 비어 있으면 비우기 요청도 없다`() = runTest {
        source.setPhotos(listOf(photo(1L)))
        repo.buildEmptyTrashRequests() shouldBe emptyList()
    }
}
