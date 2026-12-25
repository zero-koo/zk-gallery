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

    @Test fun `기기의 시간대가 바뀌면 새 시간대를 보내고, 그만 보면 듣지 않는다`() =
        runTest {
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Seoul"))
            val receivers = shadowOf(app).registeredReceivers.size

            deviceZoneFlow(app).test {
                awaitItem() shouldBe ZoneId.of("Asia/Seoul")

                TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
                // 받는 쪽은 이 시험이 등록한 것이다. Robolectric 은 다른 앱에 보내지 않는다.
                //noinspection UnsafeImplicitIntentLaunch
                app.sendBroadcast(Intent(Intent.ACTION_TIMEZONE_CHANGED))
                shadowOf(app.mainLooper).idle()

                awaitItem() shouldBe ZoneId.of("America/New_York")
                cancelAndIgnoreRemainingEvents()
            }
            shadowOf(app).registeredReceivers.size shouldBe receivers
        }

    @Test fun `자정이 지나거나 시계를 고치면 알린다`() =
        runTest {
            dateChangeFlow(app).test {
                awaitItem()
                listOf(Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIME_CHANGED).forEach { action ->
                    app.sendBroadcast(Intent(action))
                    shadowOf(app.mainLooper).idle()
                    awaitItem()
                }
            }
        }
}
