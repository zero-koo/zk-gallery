package com.zerokoo.gallery.data.repository

import kotlinx.coroutines.flow.Flow

interface IndexRepository {
    /** 첫 색인을 만드는 동안 0 에서 100. 그 밖에는 null. */
    val firstIndexPercent: Flow<Int?>

    /** 첫 색인을 끝낸 적이 없으면 만들기 시작한다. 사진 권한이 있을 때 부른다. */
    suspend fun startFirstIndex()
}
