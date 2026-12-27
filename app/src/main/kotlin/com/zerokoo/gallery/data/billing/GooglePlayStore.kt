package com.zerokoo.gallery.data.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingFlowParams.ProductDetailsParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** 구글 플레이가 이만큼 답하지 않으면 닿지 않는 것으로 본다. */
private const val PATIENCE_MILLIS = 15_000L

class GooglePlayStore(
    private val context: Context,
) : PlayStore {
    // 받는 쪽은 앱과 함께 살아 늘 받지만, 잠시 늦어도 결제의 결과를 잃지 않게 담아 둔다.
    private val _updates = MutableSharedFlow<StoreUpdate>(extraBufferCapacity = 8)
    override val updates: Flow<StoreUpdate> = _updates

    // enableAutoServiceReconnection 은 켜지 않는다. 켜면 늘 이어진 것처럼 답해, 구글 플레이가 없는 기기를 잠시 끊긴 것과 가를 수 없다.
    private val client by lazy {
        BillingClient
            .newBuilder(context)
            .setListener { result, purchases -> _updates.tryEmit(result.toUpdate(purchases)) }
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .build()
    }

    private val connecting = Mutex()

    override suspend fun purchases(): StoreAnswer {
        val params = QueryPurchasesParams.newBuilder().setProductType(ProductType.INAPP).build()
        return ask(otherwise = { it }) { answer ->
            client.queryPurchasesAsync(params) { result, purchases ->
                answer(if (result.isOk) StoreAnswer.Purchases(purchases.removingAds()) else result.toNoAnswer())
            }
        }
    }

    override suspend fun price(): String? = product()?.offer?.formattedPrice

    override suspend fun buy(activity: Activity): Boolean {
        val product = product() ?: return false
        val offer = product.offer ?: return false
        val item = ProductDetailsParams.newBuilder().setProductDetails(product)
        offer.offerToken?.let(item::setOfferToken)
        val params = BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(item.build())).build()
        return withContext(Dispatchers.Main) { client.launchBillingFlow(activity, params).isOk }
    }

    override suspend fun acknowledge(purchase: StorePurchase): Boolean {
        val params = AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.token).build()
        return ask(otherwise = { false }) { answer -> client.acknowledgePurchase(params) { answer(it.isOk) } }
    }

    /** 가격과 파는 것이 바뀔 수 있어 담아 두지 않고 그때마다 묻는다. */
    private suspend fun product(): ProductDetails? {
        val product =
            QueryProductDetailsParams.Product
                .newBuilder()
                .setProductId(PlayStore.REMOVE_ADS)
                .setProductType(ProductType.INAPP)
                .build()
        val params = QueryProductDetailsParams.newBuilder().setProductList(listOf(product)).build()
        return ask(otherwise = { null }) { answer ->
            client.queryProductDetailsAsync(params) { _, found -> answer(found.productDetailsList.firstOrNull()) }
        }
    }

    /** 이어진 뒤에 묻고 답을 기다린다. 답을 받지 못하면 그 까닭을 [otherwise] 로 바꾼다. */
    private suspend fun <T> ask(
        otherwise: (StoreAnswer) -> T,
        request: (answer: (T) -> Unit) -> Unit,
    ): T {
        connect()?.let { return otherwise(it) }
        val asked = CompletableDeferred<Answer<T>>()
        request { asked.complete(Answer(it)) }
        val answer: Answer<T>? = withTimeoutOrNull(PATIENCE_MILLIS) { asked.await() }
        return if (answer == null) otherwise(StoreAnswer.NoAnswer) else answer.value
    }

    /** 시간이 다 된 것과 null 이라는 답을 가른다. */
    private class Answer<T>(
        val value: T,
    )

    /** 구글 플레이와 잇는다. 잇지 못하면 그 까닭을 준다. 끊기면 다음에 물을 때 다시 잇는다. */
    private suspend fun connect(): StoreAnswer? =
        connecting.withLock {
            if (client.isReady) return@withLock null
            val connected = CompletableDeferred<BillingResult>()
            client.startConnection(
                object : BillingClientStateListener {
                    override fun onBillingSetupFinished(result: BillingResult) {
                        connected.complete(result)
                    }

                    override fun onBillingServiceDisconnected() = Unit
                },
            )
            val result = withTimeoutOrNull(PATIENCE_MILLIS) { connected.await() }
            when {
                result == null -> StoreAnswer.NoAnswer
                result.isOk -> null
                else -> result.toNoAnswer()
            }
        }
}

private val BillingResult.isOk get() = responseCode == BillingResponseCode.OK

private fun BillingResult.toNoAnswer() =
    when (responseCode) {
        BillingResponseCode.BILLING_UNAVAILABLE, BillingResponseCode.FEATURE_NOT_SUPPORTED -> StoreAnswer.NoStore
        else -> StoreAnswer.NoAnswer
    }

internal fun BillingResult.toUpdate(purchases: List<Purchase>?): StoreUpdate =
    when (responseCode) {
        BillingResponseCode.OK -> StoreUpdate.Changed(purchases.orEmpty().removingAds())
        BillingResponseCode.USER_CANCELED -> StoreUpdate.Cancelled
        BillingResponseCode.ITEM_ALREADY_OWNED -> StoreUpdate.AlreadyOwned
        else -> StoreUpdate.Failed
    }

internal fun List<Purchase>.removingAds() =
    filter { purchase -> purchase.productsList.any { it.productId == PlayStore.REMOVE_ADS } }
        .map { StorePurchase(it.purchaseToken, it.purchaseState == Purchase.PurchaseState.PURCHASED, it.isAcknowledged) }

private val ProductDetails.offer get() = oneTimePurchaseOfferDetailsList?.firstOrNull()
