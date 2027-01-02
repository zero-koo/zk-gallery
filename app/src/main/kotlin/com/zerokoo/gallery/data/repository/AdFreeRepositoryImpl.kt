package com.zerokoo.gallery.data.repository

import android.app.Activity
import android.content.Context
import androidx.core.content.edit
import com.zerokoo.gallery.data.billing.PlayStore
import com.zerokoo.gallery.data.billing.StoreAnswer
import com.zerokoo.gallery.data.billing.StorePurchase
import com.zerokoo.gallery.data.billing.StoreUpdate
import com.zerokoo.gallery.data.model.AdFree
import com.zerokoo.gallery.data.model.AdFreeNotice
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** 서버가 없어 구글 플레이의 답을 그대로 믿는다. 산 것은 기기에 적어 두어 인터넷이 없어도 광고가 돌아오지 않는다. See docs/adr/0034. */
class AdFreeRepositoryImpl(
    private val context: Context,
    private val store: PlayStore,
    scope: CoroutineScope = CoroutineScope(Dispatchers.Default),
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : AdFreeRepository {
    private val prefs by lazy { context.getSharedPreferences("ad-free", Context.MODE_PRIVATE) }

    private val _state by lazy { MutableStateFlow(if (prefs.getBoolean(OWNED, false)) AdFree.Owned else AdFree.Unchecked) }
    override val state: StateFlow<AdFree> get() = _state

    private val _notices = MutableSharedFlow<AdFreeNotice>()
    override val notices: Flow<AdFreeNotice> = _notices

    /** 사기 전에 물은 답이 산 뒤에 와서 산 것을 되돌리지 않게 차례를 지킨다. */
    private val inOrder = Mutex()

    init {
        scope.launch(start = CoroutineStart.UNDISPATCHED) { store.updates.collect(::onUpdate) }
    }

    override suspend fun check() {
        ask()
    }

    override suspend fun restore() {
        val answered = ask() is StoreAnswer.Purchases
        _notices.emit(
            when (state.value) {
                AdFree.Owned -> AdFreeNotice.Owned
                AdFree.Pending -> AdFreeNotice.Pending
                AdFree.Unchecked, AdFree.NotOwned, AdFree.NoAds -> if (answered) AdFreeNotice.NotFound else AdFreeNotice.NoAnswer
            },
        )
    }

    override suspend fun price(): String? = store.price()

    override suspend fun buy(activity: Activity) {
        if (!store.buy(activity)) _notices.emit(AdFreeNotice.NotSold)
    }

    private suspend fun ask(): StoreAnswer =
        inOrder.withLock {
            store.purchases().also { answer ->
                when (answer) {
                    is StoreAnswer.Purchases -> {
                        record(answer.all)
                    }

                    StoreAnswer.NoStore -> {
                        if (state.value == AdFree.Unchecked) _state.value = AdFree.NotOwned
                    }

                    StoreAnswer.NoAnswer -> {}
                }
            }
        }

    private suspend fun onUpdate(update: StoreUpdate) {
        when (update) {
            is StoreUpdate.Changed -> {
                if (update.purchases.isEmpty()) return
                inOrder.withLock { record(update.purchases) }
                _notices.emit(if (state.value == AdFree.Owned) AdFreeNotice.Owned else AdFreeNotice.Pending)
            }

            StoreUpdate.AlreadyOwned -> {
                restore()
            }

            StoreUpdate.Cancelled -> {}

            StoreUpdate.Failed -> {
                _notices.emit(AdFreeNotice.NotSold)
            }
        }
    }

    /** 확인이 실패해도 산 것이다. 다음에 앱을 열 때 다시 확인한다. */
    private suspend fun record(purchases: List<StorePurchase>) {
        val paid = purchases.filter { it.isPaid }
        val now =
            when {
                paid.isNotEmpty() -> AdFree.Owned
                purchases.isNotEmpty() -> AdFree.Pending
                else -> AdFree.NotOwned
            }
        withContext(io) { prefs.edit(commit = true) { putBoolean(OWNED, now == AdFree.Owned) } }
        _state.value = now
        paid.filterNot { it.isAcknowledged }.forEach { store.acknowledge(it) }
    }

    private companion object {
        const val OWNED = "owned"
    }
}
