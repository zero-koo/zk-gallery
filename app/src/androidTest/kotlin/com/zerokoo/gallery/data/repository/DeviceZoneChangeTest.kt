package com.zerokoo.gallery.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zerokoo.gallery.support.OtherAppPhoto.Companion.shell
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class DeviceZoneChangeTest {
    private val before = ZoneId.systemDefault().id

    @After fun restore() {
        shell("cmd alarm set-timezone $before")
    }

    @Test
    fun changing_the_device_time_zone_is_followed() =
        runBlocking<Unit> {
            val other = listOf("Asia/Seoul", "America/New_York").first { it != before }
            withTimeout(10_000L) {
                deviceZoneFlow(InstrumentationRegistry.getInstrumentation().targetContext)
                    .onEach { if (it.id == before) shell("cmd alarm set-timezone $other") }
                    .first { it.id == other }
            }
        }
}
