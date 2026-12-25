package com.zerokoo.gallery.app

import android.content.res.Configuration
import androidx.core.view.WindowCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zerokoo.gallery.data.model.ThemeChoice
import com.zerokoo.gallery.data.repository.ThemeRepository
import com.zerokoo.gallery.support.OtherAppPhoto.Companion.shell
import dagger.hilt.android.EntryPointAccessors
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Duration.Companion.seconds

/** 기기와 다른 테마를 고르면 액티비티의 설정과 시스템 막대의 아이콘이 함께 바뀐다. */
@RunWith(AndroidJUnit4::class)
class ThemeTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val themes: ThemeRepository =
        EntryPointAccessors.fromApplication<ThemedActivity.ThemeEntryPoint>(context.applicationContext).themes()

    @After fun restore() {
        runBlocking { themes.choose(ThemeChoice.Device) }
        shell("cmd uimode night no")
    }

    private data class Shown(
        val night: Boolean,
        val darkIcons: Boolean,
    )

    private fun ActivityScenario<MainActivity>.shown(): Shown {
        lateinit var shown: Shown
        onActivity { activity ->
            val bars = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
            shown =
                Shown(
                    night = activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES,
                    darkIcons = bars.isAppearanceLightStatusBars,
                )
        }
        return shown
    }

    private val dark = Shown(night = true, darkIcons = false)
    private val light = Shown(night = false, darkIcons = true)

    @Test fun the_chosen_theme_wins_over_the_device_and_survives_a_new_activity() =
        runBlocking<Unit> {
            for ((device, theme, expected) in listOf(
                Triple("no", ThemeChoice.Dark, dark),
                Triple("yes", ThemeChoice.Light, light),
                Triple("yes", ThemeChoice.Device, dark),
                Triple("no", ThemeChoice.Device, light),
            )) {
                withClue("기기 night=$device, 고른 것 $theme") {
                    shell("cmd uimode night $device")
                    ActivityScenario.launch(MainActivity::class.java).use {
                        themes.choose(theme)
                        eventually(10.seconds) { it.shown() shouldBe expected }
                    }
                    ActivityScenario.launch(MainActivity::class.java).use { eventually(10.seconds) { it.shown() shouldBe expected } }
                }
            }
        }
}
