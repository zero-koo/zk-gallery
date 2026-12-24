package com.zerokoo.gallery.data.repository

import android.content.IntentSender
import androidx.paging.PagingData
import com.zerokoo.gallery.data.model.Photo
import kotlinx.coroutines.flow.Flow

interface TrashRepository {
    fun trashedPagingFlow(): Flow<PagingData<Photo>>

    suspend fun buildRestoreRequest(ids: List<Long>): IntentSender
    suspend fun buildDeletePermanentlyRequest(ids: List<Long>): IntentSender

    /**
     * 휴지통을 비우는 다음 요청. 한 요청에 다 담지 못할 수 있으니 허락을 받을 때마다 null 이 나올 때까지 다시 부른다.
     * MediaStore 는 새 요청을 만들면 앞의 요청을 취소하므로 한꺼번에 만들어 두지 않는다.
     * 휴지통을 읽지 못하면 IOException 을 던진다.
     */
    suspend fun buildNextEmptyTrashRequest(): IntentSender?
}
