package com.zerokoo.gallery.support

import android.app.Activity
import com.zerokoo.gallery.data.billing.PlayStore
import com.zerokoo.gallery.data.billing.StoreAnswer
import com.zerokoo.gallery.data.billing.StorePurchase
import com.zerokoo.gallery.data.billing.StoreUpdate
import kotlinx.coroutines.flow.MutableSharedFlow

/** 구글 플레이가 적어 둔 것과, 다음 결제가 어떻게 끝날지를 테스트가 정한다. */
class FakePlayStore : PlayStore {
    var answer: StoreAnswer = StoreAnswer.Purchases(emptyList())
    var price: String? = "₩3,300"
    var acknowledges = true
    val acknowledged = mutableListOf<String>()

    /** [purchases] 가 답을 주기 바로 전에 부른다. */
    var whileAsking: suspend () -> Unit = {}

    /** [buy] 를 부르면 올 것. null 이면 결제 창이 열리지 않는다. */
    var outcome: StoreUpdate? = null

    override val updates = MutableSharedFlow<StoreUpdate>()

    override suspend fun purchases(): StoreAnswer {
        val asked = answer
        whileAsking()
        return asked
    }

    override suspend fun price(): String? = price

    override suspend fun buy(activity: Activity): Boolean {
        val update = outcome ?: return false
        if (update is StoreUpdate.Changed) answer = StoreAnswer.Purchases(update.purchases)
        updates.emit(update)
        return true
    }

    override suspend fun acknowledge(purchase: StorePurchase): Boolean {
        if (!acknowledges) return false
        acknowledged += purchase.token
        val known = answer
        if (known is StoreAnswer.Purchases) {
            answer = StoreAnswer.Purchases(known.all.map { if (it.token == purchase.token) it.copy(isAcknowledged = true) else it })
        }
        return true
    }
}
