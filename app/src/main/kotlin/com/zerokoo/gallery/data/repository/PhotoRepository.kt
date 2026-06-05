package com.zerokoo.gallery.data.repository

import android.content.IntentSender
import androidx.paging.PagingData
import com.zerokoo.gallery.data.model.Photo
import kotlinx.coroutines.flow.Flow

interface PhotoRepository {
    fun pagingFlow(): Flow<PagingData<Photo>>
    fun pagingFlowForBucket(bucketId: Long): Flow<PagingData<Photo>>
    suspend fun getById(id: Long): Photo?

    suspend fun buildTrashRequest(ids: List<Long>): IntentSender
    suspend fun buildRestoreRequest(ids: List<Long>): IntentSender
    suspend fun buildDeletePermanentlyRequest(ids: List<Long>): IntentSender
}
