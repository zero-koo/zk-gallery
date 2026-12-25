package com.zerokoo.gallery.data.repository

import android.app.UiModeManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.zerokoo.gallery.data.model.ThemeChoice
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ThemeRepositoryImplTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val system = shadowOf(context.getSystemService(UiModeManager::class.java))

    /** 앱을 새로 켠 것과 같다. */
    private fun appStarts() = ThemeRepositoryImpl(context)

    @Test fun `처음에는 기기의 설정을 따르고, 고른 테마는 다음에 켜도 남는다`() =
        runTest {
            appStarts().theme.value shouldBe ThemeChoice.Device
            for (theme in listOf(ThemeChoice.Dark, ThemeChoice.Light, ThemeChoice.Device)) {
                appStarts().choose(theme)
                appStarts().theme.value shouldBe theme
            }
        }

    @Test fun `고르면 시스템에 바로 알리고, 켤 때도 다시 알린다`() =
        runTest {
            appStarts().choose(ThemeChoice.Dark)
            system.applicationNightMode shouldBe UiModeManager.MODE_NIGHT_YES
            appStarts().choose(ThemeChoice.Device)
            system.applicationNightMode shouldBe UiModeManager.MODE_NIGHT_AUTO

            appStarts().choose(ThemeChoice.Light)
            context.getSystemService(UiModeManager::class.java).setApplicationNightMode(UiModeManager.MODE_NIGHT_AUTO)
            appStarts().applyToSystem()
            system.applicationNightMode shouldBe UiModeManager.MODE_NIGHT_NO
        }
}
