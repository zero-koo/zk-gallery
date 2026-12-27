package com.zerokoo.gallery.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.zerokoo.gallery.BuildConfig
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.data.model.AdFree
import com.zerokoo.gallery.data.model.CrashLog
import com.zerokoo.gallery.data.model.Densities
import com.zerokoo.gallery.data.model.ThemeChoice
import com.zerokoo.gallery.data.repository.NoAdsRepository
import com.zerokoo.gallery.data.repository.di.RepositoryModule
import com.zerokoo.gallery.feature.permission.PermissionScreen
import com.zerokoo.gallery.feature.settings.PrivacyScreen
import com.zerokoo.gallery.feature.settings.SettingsContent
import com.zerokoo.gallery.feature.settings.SettingsPage
import com.zerokoo.gallery.feature.settings.SettingsUiState
import com.zerokoo.gallery.support.screenRule
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeSameInstanceAs
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 아무것도 고르지 않고 만든 앱에는 광고도, 살 것도, 광고가 있다는 글도 없다. -Pads=test 를 주고 돌리면 실패한다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en-w411dp-h2000dp-420dpi")
class NoAdsTest {
    @get:Rule val compose = screenRule()

    private fun words(text: String) = compose.onAllNodes(hasText(text, substring = true, ignoreCase = true)).fetchSemanticsNodes().size

    @Test fun `the build has no ad ids`() {
        BuildConfig.HAS_ADS shouldBe false
        BuildConfig.ADS_APP_ID shouldBe ""
        BuildConfig.ADS_BANNER_ID shouldBe ""
    }

    @Test fun `the app is given a store that never reaches Google Play`() =
        runTest {
            val given = RepositoryModule.provideAdFreeRepository(ApplicationProvider.getApplicationContext())
            given shouldBeSameInstanceAs NoAdsRepository
            given.check()
            given.restore()
            given.buy(Robolectric.buildActivity(ComponentActivity::class.java).get())
            given.price() shouldBe null
            given.state.value shouldBe AdFree.NoAds
        }

    @Test fun `the permission screen does not speak of ads`() {
        compose.setContent { GalleryTheme { PermissionScreen(canAsk = true, onAllow = {}, onOpenSettings = {}) } }
        words("only when you view the map") shouldBe 1
        words("ads, and purchases") shouldBe 0
    }

    @Test fun `the privacy page says there are no ads`() {
        compose.setContent { GalleryTheme { PrivacyScreen(onBack = {}) } }
        words("no ads") shouldBe 1
        words("Google ads") shouldBe 0
        words("Remove ads") shouldBe 0
        words("ads, and purchases") shouldBe 0
    }

    @Test fun `the settings have no offer to remove ads`() {
        val state = SettingsUiState(ThemeChoice.Device, Densities(), CrashLog(enabled = false, text = null), removeAds = null)
        compose.setContent {
            GalleryTheme {
                PlaceholderApp(settings = { page, _, onBack ->
                    if (page == SettingsPage.Settings) {
                        SettingsContent(
                            state,
                            onChooseTheme = {},
                            onChooseDensity = { _, _ -> },
                            onRebuildIndex = {},
                            onSwitchCrashLog = {},
                            onOpenCrashLog = {},
                            onBuyAdFree = {},
                            onRestoreAdFree = {},
                            onBack = onBack,
                            placeSwitch = {},
                        )
                    }
                })
            }
        }
        compose.onNode(hasContentDescription("More") and isSelectable()).performClick()
        compose.onNodeWithText("Settings").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Crash log").assertExists()
        compose.onNodeWithText("Ads").assertDoesNotExist()
        words("Remove ads") shouldBe 0
        words("Restore purchase") shouldBe 0
    }
}
