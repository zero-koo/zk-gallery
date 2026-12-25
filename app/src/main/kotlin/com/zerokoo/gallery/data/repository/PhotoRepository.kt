package com.zerokoo.gallery.data.repository

import android.content.IntentSender
import com.zerokoo.gallery.data.model.Photo
import com.zerokoo.gallery.data.model.PhotosByMonth
import kotlinx.coroutines.flow.Flow

interface PhotoRepository {
    /**
     * 격자에 놓을 모든 사진. 사진이나 기기의 시간대가 바뀌면 다시 읽어 보내고, 그때 하던 읽기는 버린다.
     * [reuse] 면 뒤에 있는 격자가 쥔 목록부터 준다. 그 뒤로 사진이 바뀌었다는 알림이 없었을 때만이다. See docs/adr/0021.
     */
    fun photosByMonthFlow(reuse: Boolean = false): Flow<PhotosByMonth>

    suspend fun getById(id: Long): Photo?

    suspend fun buildTrashRequest(ids: List<Long>): IntentSender
}
