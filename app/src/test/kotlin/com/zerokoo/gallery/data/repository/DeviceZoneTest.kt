package com.zerokoo.gallery.data.repository

import android.app.Application
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.ZoneId
import java.util.TimeZone

@RunWith(AndroidJUnit4::class)
class DeviceZoneTest {

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val before = TimeZone.getDefault()

    @After fun restore() = TimeZone.setDefault(before)

    @Test fun `기기의 시간대가 바뀌면 새 시간대를 보내고, 그만 보면 듣지 않는다`() = runTest {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Seoul"))
        val receivers = shadowOf(app).registeredReceivers.size

        deviceZoneFlow(app).test {
            awaitItem() shouldBe ZoneId.of("Asia/Seoul")

            TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
            app.sendBroadcast(Intent(Intent.ACTION_TIMEZONE_CHANGED))
            shadowOf(app.mainLooper).idle()

            awaitItem() shouldBe ZoneId.of("America/New_York")
            cancelAndIgnoreRemainingEvents()
        }
        shadowOf(app).registeredReceivers.size shouldBe receivers
    }
}
