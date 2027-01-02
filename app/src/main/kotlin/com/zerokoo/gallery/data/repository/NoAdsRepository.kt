package com.zerokoo.gallery.data.repository

import android.app.Activity
import com.zerokoo.gallery.data.model.AdFree
import com.zerokoo.gallery.data.model.AdFreeNotice
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow

/** 광고를 켜지 않고 만든 앱의 것. 구글 플레이에 잇지 않는다. */
object NoAdsRepository : AdFreeRepository {
    override val state: StateFlow<AdFree> = MutableStateFlow(AdFree.NoAds)

    override val notices: Flow<AdFreeNotice> = emptyFlow()

    override suspend fun check() = Unit

    override suspend fun restore() = Unit

    override suspend fun price(): String? = null

    override suspend fun buy(activity: Activity) = Unit
}
