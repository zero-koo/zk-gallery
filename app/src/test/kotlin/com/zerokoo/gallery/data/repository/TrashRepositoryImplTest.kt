package com.zerokoo.gallery.data.repository

import androidx.paging.PagingConfig
import androidx.paging.testing.asSnapshot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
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
}
