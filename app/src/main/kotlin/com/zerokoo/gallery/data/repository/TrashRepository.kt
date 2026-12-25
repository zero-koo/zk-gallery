package com.zerokoo.gallery.data.repository

import android.content.IntentSender
import com.zerokoo.gallery.data.model.TrashedPhotos
import kotlinx.coroutines.flow.Flow

interface TrashRepository {
    /** 휴지통의 모든 사진. 사진이나 기기의 시간대가 바뀌면 다시 읽어 보낸다. */
    fun photosFlow(): Flow<TrashedPhotos>

    /** [ids] 가운데 지금 휴지통에 있는 것. 읽지 못하면 IOException 을 던진다. */
    suspend fun stillTrashed(ids: Collection<Long>): Set<Long>

    /** [ids] 가운데 기기에서 완전히 지워진 것이 확실한 것. */
    suspend fun deletedAmong(ids: Collection<Long>): Set<Long>

    suspend fun buildRestoreRequest(ids: List<Long>): IntentSender

    suspend fun buildDeletePermanentlyRequest(ids: List<Long>): IntentSender
}
