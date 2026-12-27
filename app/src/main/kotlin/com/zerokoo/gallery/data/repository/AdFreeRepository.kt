package com.zerokoo.gallery.data.repository

import android.app.Activity
import com.zerokoo.gallery.data.model.AdFree
import com.zerokoo.gallery.data.model.AdFreeNotice
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** 한 번 사면 광고가 사라지는 「광고 없애기」. */
interface AdFreeRepository {
    /** 첫 화면에 광고의 자리를 비울지 알아야 하므로 처음 볼 때 디스크에서 바로 읽는다. */
    val state: StateFlow<AdFree>

    /** 사거나 되찾으려고 한 뒤에 알릴 일. 보는 화면이 없으면 버린다. */
    val notices: Flow<AdFreeNotice>

    /** 산 기록을 구글 플레이에 다시 묻는다. 닿지 않으면 알던 것에 머문다. */
    suspend fun check()

    /** 다시 묻고 결과를 알린다. */
    suspend fun restore()

    /** 구글 플레이가 주는 그대로의 가격. 모르면 null. */
    suspend fun price(): String?

    /** 결제 창을 연다. */
    suspend fun buy(activity: Activity)
}
