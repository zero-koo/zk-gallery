package com.zerokoo.gallery.data.billing

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.Purchase
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith

/** 구글 플레이가 주는 글을 결제 라이브러리로 읽어 본다. purchaseState 는 0 이 낸 것, 4 가 기다리는 것이다. */
@RunWith(AndroidJUnit4::class)
class StoreUpdateTest {
    private fun purchase(
        product: String = PlayStore.REMOVE_ADS,
        state: Int = 0,
        acknowledged: Boolean = false,
    ) = Purchase(
        """{"productId":"$product","purchaseToken":"token","purchaseState":$state,"acknowledged":$acknowledged,"purchaseTime":1}""",
        "signature",
    )

    private fun result(code: Int) = BillingResult.newBuilder().setResponseCode(code).build()

    private fun update(
        code: Int,
        vararg purchases: Purchase,
    ) = result(code).toUpdate(purchases.toList())

    @Test fun `낸 것과 기다리는 것을 가르고, 다른 상품은 버린다`() {
        update(BillingResponseCode.OK, purchase(acknowledged = true), purchase("another")) shouldBe
            StoreUpdate.Changed(listOf(StorePurchase("token", isPaid = true, isAcknowledged = true)))
        update(BillingResponseCode.OK, purchase(state = 4)) shouldBe
            StoreUpdate.Changed(listOf(StorePurchase("token", isPaid = false, isAcknowledged = false)))
    }

    @Test fun `그만둔 것과 이미 산 것은 실패가 아니다`() {
        update(BillingResponseCode.USER_CANCELED) shouldBe StoreUpdate.Cancelled
        update(BillingResponseCode.ITEM_ALREADY_OWNED) shouldBe StoreUpdate.AlreadyOwned
        update(BillingResponseCode.ERROR) shouldBe StoreUpdate.Failed
    }

    /** 잠시 닿지 않는 것을 살 수 없는 것으로 보면, 다시 깐 산 사람에게 광고가 나온다. */
    @Test fun `살 수 없는 기기와 잠시 닿지 않는 것을 가른다`() {
        result(BillingResponseCode.BILLING_UNAVAILABLE).toNoAnswer() shouldBe StoreAnswer.NoStore
        result(BillingResponseCode.SERVICE_UNAVAILABLE).toNoAnswer() shouldBe StoreAnswer.NoAnswer
        result(BillingResponseCode.SERVICE_DISCONNECTED).toNoAnswer() shouldBe StoreAnswer.NoAnswer
        result(BillingResponseCode.NETWORK_ERROR).toNoAnswer() shouldBe StoreAnswer.NoAnswer
    }
}
