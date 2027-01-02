package com.zerokoo.gallery.data.repository

import android.app.Activity
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.zerokoo.gallery.data.billing.StoreAnswer
import com.zerokoo.gallery.data.billing.StorePurchase
import com.zerokoo.gallery.data.billing.StoreUpdate
import com.zerokoo.gallery.data.model.AdFree
import com.zerokoo.gallery.data.model.AdFreeNotice
import com.zerokoo.gallery.support.FakePlayStore
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 진짜 결제는 Play 계정이 있어야 볼 수 있다. 여기서는 구글 플레이가 줄 수 있는 답마다 앱이 할 일을 본다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdFreeRepositoryImplTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val store = FakePlayStore()
    private val activity = mockk<Activity>()

    private val paid = StorePurchase("token", isPaid = true, isAcknowledged = false)
    private val waiting = paid.copy(isPaid = false)

    /** 앱을 새로 켠 것과 같다. */
    private fun TestScope.appStarts() = AdFreeRepositoryImpl(context, store, backgroundScope, Dispatchers.Unconfined)

    private fun playKnows(vararg purchases: StorePurchase) {
        store.answer = StoreAnswer.Purchases(purchases.toList())
    }

    @Test fun `구글 플레이가 답하기 전에는 샀는지 모른다`() =
        runTest(UnconfinedTestDispatcher()) {
            val adFree = appStarts()
            adFree.state.value shouldBe AdFree.Unchecked
            store.answer = StoreAnswer.NoAnswer
            adFree.check()
            adFree.state.value shouldBe AdFree.Unchecked
            playKnows()
            adFree.check()
            adFree.state.value shouldBe AdFree.NotOwned
        }

    @Test fun `구글 플레이가 없는 기기에서는 사지 않은 것으로 본다`() =
        runTest(UnconfinedTestDispatcher()) {
            val adFree = appStarts()
            store.answer = StoreAnswer.NoStore
            adFree.check()
            adFree.state.value shouldBe AdFree.NotOwned
        }

    @Test fun `사면 바로 광고가 사라지고, 구글에 확인하고, 다음에 켜도 처음부터 안다`() =
        runTest(UnconfinedTestDispatcher()) {
            val adFree = appStarts()
            adFree.check()
            store.outcome = StoreUpdate.Changed(listOf(paid))
            adFree.notices.test {
                adFree.buy(activity)
                awaitItem() shouldBe AdFreeNotice.Owned
            }
            adFree.state.value shouldBe AdFree.Owned
            store.acknowledged shouldContainExactly listOf("token")

            appStarts().state.value shouldBe AdFree.Owned
        }

    @Test fun `확인하지 못했으면 다음에 물을 때 다시 확인한다`() =
        runTest(UnconfinedTestDispatcher()) {
            val adFree = appStarts()
            store.acknowledges = false
            store.outcome = StoreUpdate.Changed(listOf(paid))
            adFree.buy(activity)
            adFree.state.value shouldBe AdFree.Owned
            store.acknowledged shouldBe emptyList()

            store.acknowledges = true
            adFree.check()
            adFree.check()
            store.acknowledged shouldContainExactly listOf("token")
        }

    @Test fun `그만두면 아무 말 없이 그대로이고, 실패하면 알린다`() =
        runTest(UnconfinedTestDispatcher()) {
            val adFree = appStarts()
            adFree.check()
            adFree.notices.test {
                store.outcome = StoreUpdate.Cancelled
                adFree.buy(activity)
                expectNoEvents()
                store.outcome = StoreUpdate.Failed
                adFree.buy(activity)
                awaitItem() shouldBe AdFreeNotice.NotSold
                store.outcome = null
                adFree.buy(activity)
                awaitItem() shouldBe AdFreeNotice.NotSold
            }
            adFree.state.value shouldBe AdFree.NotOwned
        }

    @Test fun `결제를 기다리는 동안에는 산 것이 아니고, 끝나면 산 것이다`() =
        runTest(UnconfinedTestDispatcher()) {
            val adFree = appStarts()
            store.outcome = StoreUpdate.Changed(listOf(waiting))
            adFree.notices.test {
                adFree.buy(activity)
                awaitItem() shouldBe AdFreeNotice.Pending
                adFree.state.value shouldBe AdFree.Pending
                store.acknowledged shouldBe emptyList()
                appStarts().state.value shouldBe AdFree.Unchecked

                store.updates.emit(StoreUpdate.Changed(listOf(paid)))
                awaitItem() shouldBe AdFreeNotice.Owned
            }
            adFree.state.value shouldBe AdFree.Owned
        }

    @Test fun `다시 깔거나 다른 기기에서 켜면 물어서 안다`() =
        runTest(UnconfinedTestDispatcher()) {
            playKnows(paid.copy(isAcknowledged = true))
            val adFree = appStarts()
            adFree.check()
            adFree.state.value shouldBe AdFree.Owned
            store.acknowledged shouldBe emptyList()
        }

    @Test fun `산 사람은 인터넷이 없거나 구글 플레이가 없어도 광고를 보지 않는다`() =
        runTest(UnconfinedTestDispatcher()) {
            playKnows(paid)
            appStarts().check()
            for (answer in listOf(StoreAnswer.NoAnswer, StoreAnswer.NoStore)) {
                store.answer = answer
                val adFree = appStarts()
                adFree.check()
                adFree.state.value shouldBe AdFree.Owned
            }
        }

    @Test fun `돈을 돌려받으면 광고가 돌아온다`() =
        runTest(UnconfinedTestDispatcher()) {
            playKnows(paid)
            val adFree = appStarts()
            adFree.check()
            playKnows()
            adFree.check()
            adFree.state.value shouldBe AdFree.NotOwned
            appStarts().state.value shouldBe AdFree.Unchecked
        }

    @Test fun `사기 전에 물은 답이 늦게 와도 산 것을 되돌리지 않는다`() =
        runTest(UnconfinedTestDispatcher()) {
            val adFree = appStarts()
            store.whileAsking = {
                store.whileAsking = {}
                backgroundScope.launch { store.updates.emit(StoreUpdate.Changed(listOf(paid))) }
            }
            adFree.check()
            testScheduler.runCurrent()
            adFree.state.value shouldBe AdFree.Owned
        }

    @Test fun `되찾으면 찾은 대로 알린다`() =
        runTest(UnconfinedTestDispatcher()) {
            val adFree = appStarts()
            adFree.notices.test {
                adFree.restore()
                awaitItem() shouldBe AdFreeNotice.NotFound
                store.answer = StoreAnswer.NoAnswer
                adFree.restore()
                awaitItem() shouldBe AdFreeNotice.NoAnswer
                playKnows(waiting)
                adFree.restore()
                awaitItem() shouldBe AdFreeNotice.Pending
                playKnows(paid)
                adFree.restore()
                awaitItem() shouldBe AdFreeNotice.Owned
            }
        }

    @Test fun `이미 산 것을 또 사려 하면 물어서 되찾는다`() =
        runTest(UnconfinedTestDispatcher()) {
            val adFree = appStarts()
            adFree.check()
            playKnows(paid)
            store.outcome = StoreUpdate.AlreadyOwned
            adFree.buy(activity)
            adFree.state.value shouldBe AdFree.Owned
        }
}
