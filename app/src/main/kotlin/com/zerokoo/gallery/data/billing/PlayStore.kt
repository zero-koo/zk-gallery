package com.zerokoo.gallery.data.billing

import android.app.Activity
import kotlinx.coroutines.flow.Flow

/** 구글 플레이의 결제. 시험에서는 가짜로 바꾼다. */
interface PlayStore {
    /** 결제 창이 닫히거나, 기다리던 결제가 끝날 때 온다. */
    val updates: Flow<StoreUpdate>

    /** 지금 구글 계정이 산 것. */
    suspend fun purchases(): StoreAnswer

    /** 구글 플레이가 주는 그대로의 가격. 팔 수 없으면 null. */
    suspend fun price(): String?

    /** 결제 창을 연다. 팔 것이 없으면 false. 그 밖의 결과는 모두 [updates] 로 온다. */
    suspend fun buy(activity: Activity): Boolean

    /** 사흘 안에 확인하지 않은 결제는 구글이 돌려준다. */
    suspend fun acknowledge(purchase: StorePurchase): Boolean

    companion object {
        /** Play Console 에 만들 한 번 사는 상품의 이름. 만든 뒤에는 바꿀 수 없다. */
        const val REMOVE_ADS = "remove_ads"
    }
}

/** 「광고 없애기」를 산 기록 하나. */
data class StorePurchase(
    val token: String,
    val isPaid: Boolean,
    val isAcknowledged: Boolean,
)

sealed interface StoreAnswer {
    data class Purchases(
        val all: List<StorePurchase>,
    ) : StoreAnswer

    /** 이 기기에서는 구글 플레이로 살 수 없다. */
    data object NoStore : StoreAnswer

    /** 잠시 닿지 않는다. 다시 물으면 답할 수 있다. */
    data object NoAnswer : StoreAnswer
}

sealed interface StoreUpdate {
    /** 바뀐 것만 온다. */
    data class Changed(
        val purchases: List<StorePurchase>,
    ) : StoreUpdate

    data object AlreadyOwned : StoreUpdate

    data object Cancelled : StoreUpdate

    data object Failed : StoreUpdate
}
