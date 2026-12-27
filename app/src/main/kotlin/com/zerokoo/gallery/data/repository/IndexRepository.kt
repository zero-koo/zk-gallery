package com.zerokoo.gallery.data.repository

import kotlinx.coroutines.flow.Flow

interface IndexRepository {
    /** 첫 색인을 만드는 동안 0 에서 100. 그 밖에는 null. */
    val firstIndexPercent: Flow<Int?>

    /** 첫 색인을 끝낸 적이 없으면 만들기 시작한다. 사진 권한이 있을 때 부른다. */
    suspend fun startFirstIndex()

    /** [rebuild] 를 하는 동안 0 에서 100. 그 밖에는 null. */
    val rebuildPercent: Flow<Int?>

    /**
     * 색인을 처음부터 다시 만든다. 즐겨찾기와 내 앨범, 태그에서는 완전히 지워진 것이 확실한 사진만 빠진다(ADR 0011).
     * 부른 화면이 닫혀도 끝까지 한다. 끝내지 못했으면 거짓이다.
     */
    suspend fun rebuild(): Boolean
}
