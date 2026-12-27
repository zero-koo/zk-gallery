package com.zerokoo.gallery.app

import android.content.Intent
import android.os.strictmode.UnsafeIntentLaunchViolation
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** 넘기지 않으면 디버그 앱이 죽고, 너무 넘기면 이 앱이 어긴 것을 놓친다. */
@RunWith(AndroidJUnit4::class)
class GoogleViolationsTest {
    /** 광고 SDK 가 부른 연결은 다른 스레드에서 이어져 광고의 프레임이 남지 않는다. */
    @Test fun `connecting to Play services for the ads is let through`() {
        assertTrue(
            launchFrom(
                "com.google.android.gms.common.stats.ConnectionTracker",
                "com.google.android.gms.common.internal.BaseGmsClient",
                "com.google.android.gms.common.api.internal.GoogleApiManager",
            ).isFromAdsOrBilling(),
        )
    }

    @Test fun `what this app does is not let through`() {
        assertFalse(launchFrom("com.zerokoo.gallery.app.MainActivity").isFromAdsOrBilling())
    }

    private fun launchFrom(vararg classes: String) =
        UnsafeIntentLaunchViolation(Intent()).apply {
            val system = StackTraceElement("android.app.ContextImpl", "bindService", "ContextImpl.java", 1)
            stackTrace = arrayOf(system) + classes.map { StackTraceElement(it, "call", null, 1) }
        }
}
