package com.zerokoo.gallery.data.repository

import android.content.IntentSender
import androidx.paging.PagingData
import com.zerokoo.gallery.data.model.Photo
import kotlinx.coroutines.flow.Flow

interface TrashRepository {
    fun trashedPagingFlow(): Flow<PagingData<Photo>>

    suspend fun buildRestoreRequest(ids: List<Long>): IntentSender
    suspend fun buildDeletePermanentlyRequest(ids: List<Long>): IntentSender

    /** 휴지통의 모든 사진을 완전히 지우는 요청들. 요청마다 시스템이 확인을 받는다. 비어 있으면 요청도 없다. */
    suspend fun buildEmptyTrashRequests(): List<IntentSender>
}
