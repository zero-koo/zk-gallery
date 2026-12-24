package com.zerokoo.gallery.data.repository

import android.content.IntentSender
import androidx.paging.PagingConfig
import androidx.paging.testing.asSnapshot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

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

    @Test fun `비우기는 한 요청에 담을 수 없는 수여도 허락할 때마다 이어서 모두 지운다`() = runTest {
        val requested = mutableListOf<List<Long>>()
        val mutations = mockk<AndroidPhotoMutations> {
            every { buildDeletePermanentlyRequest(capture(requested)) } returns mockk<IntentSender>()
        }
        val emptying = TrashRepositoryImpl(source, mutations)
        source.setPhotos((1L..4_001L).map { photo(it, isTrashed = true) } + photo(5_000L))

        while (emptying.buildNextEmptyTrashRequest() != null) {
            requested.last().forEach(source::delete)
        }

        requested.map { it.size } shouldBe listOf(2_000, 2_000, 1)
        requested.flatten() shouldContainExactlyInAnyOrder (1L..4_001L).toList()
    }

    @Test fun `휴지통이 비어 있으면 비우기 요청도 없다`() = runTest {
        source.setPhotos(listOf(photo(1L)))
        repo.buildNextEmptyTrashRequest() shouldBe null
    }

    @Test fun `휴지통을 읽지 못하면 비었다고 하지 않는다`() = runTest {
        source.setPhotos(listOf(photo(1L, isTrashed = true)))
        source.failsToAnswer = true
        shouldThrow<IOException> { repo.buildNextEmptyTrashRequest() }
    }
}
