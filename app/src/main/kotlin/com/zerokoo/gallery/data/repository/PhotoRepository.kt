package com.zerokoo.gallery.data.repository

import android.content.IntentSender
import androidx.paging.PagingData
import com.zerokoo.gallery.data.model.Photo
import com.zerokoo.gallery.data.model.PhotosByMonth
import kotlinx.coroutines.flow.Flow

interface PhotoRepository {
    /** 격자에 놓을 모든 사진. 사진이나 기기의 시간대가 바뀌면 다시 읽어 보내고, 그때 하던 읽기는 버린다. */
    fun photosByMonthFlow(): Flow<PhotosByMonth>
    fun pagingFlowForBucket(bucketId: Long): Flow<PagingData<Photo>>
    suspend fun getById(id: Long): Photo?

    suspend fun buildTrashRequest(ids: List<Long>): IntentSender
    suspend fun buildRestoreRequest(ids: List<Long>): IntentSender
    suspend fun buildDeletePermanentlyRequest(ids: List<Long>): IntentSender
}
