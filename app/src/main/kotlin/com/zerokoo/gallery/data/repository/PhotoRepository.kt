package com.zerokoo.gallery.data.repository

import android.content.IntentSender
import androidx.paging.PagingData
import com.zerokoo.gallery.data.model.Photo
import kotlinx.coroutines.flow.Flow

interface PhotoRepository {
    fun pagingFlow(): Flow<PagingData<Photo>>
    fun pagingFlowForBucket(bucketId: Long): Flow<PagingData<Photo>>
    /** 지금 볼 수 있는 사진의 수. 모을 때마다 MediaStore 에서 다시 세고, 색인이 바뀔 때도 다시 센다. */
    fun visibleCountFlow(): Flow<Int>
    suspend fun getById(id: Long): Photo?

    suspend fun buildTrashRequest(ids: List<Long>): IntentSender
    suspend fun buildRestoreRequest(ids: List<Long>): IntentSender
    suspend fun buildDeletePermanentlyRequest(ids: List<Long>): IntentSender
}
