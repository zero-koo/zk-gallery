package com.zerokoo.gallery.support

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CompletableDeferred

/** 사진을 옮기거나 지울 때 시스템이 묻는 창. 화면에는 LocalActivityResultRegistryOwner 로 준다. */
class FakeSystemDialog(
    private val compose: () -> ComposeTestRule,
) : ActivityResultRegistryOwner {
    /** 물은 일과 사진. */
    val asked = mutableListOf<Pair<String, List<Long>>>()

    /** 있으면 끝날 때까지 요청이 만들어지지 않는다. */
    var hold: CompletableDeferred<Unit>? = null

    /** 떠 있는 창에 답하는 법. 떠 있지 않으면 null 이다. */
    var reply: ((Int) -> Unit)? = null

    override val activityResultRegistry =
        object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?,
            ) {
                reply = { dispatchResult(requestCode, it, null) }
            }
        }

    suspend fun request(
        change: String,
        ids: List<Long>,
    ): IntentSender {
        hold?.await()
        asked += change to ids
        val app = ApplicationProvider.getApplicationContext<Context>()
        return PendingIntent.getActivity(app, 0, Intent(change), PendingIntent.FLAG_IMMUTABLE).intentSender
    }

    fun waitToBeAsked() =
        compose().run {
            waitUntil(5_000L) {
                waitForIdle()
                reply != null
            }
        }

    fun answer(result: Int) {
        waitToBeAsked()
        val send = reply!!
        reply = null
        compose().runOnUiThread { send(result) }
        compose().waitForIdle()
    }
}
