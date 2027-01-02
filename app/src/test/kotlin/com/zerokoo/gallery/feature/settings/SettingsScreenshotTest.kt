package com.zerokoo.gallery.feature.settings

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.zerokoo.gallery.app.PlaceholderApp
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.data.model.AdFree
import com.zerokoo.gallery.data.model.CrashLog
import com.zerokoo.gallery.data.model.Densities
import com.zerokoo.gallery.data.model.Library
import com.zerokoo.gallery.data.model.ThemeChoice
import com.zerokoo.gallery.feature.map.PlaceAccessViewModel
import com.zerokoo.gallery.feature.map.PlaceSwitch
import com.zerokoo.gallery.support.FOLDED
import com.zerokoo.gallery.support.FakePlaces
import com.zerokoo.gallery.support.PHONE
import com.zerokoo.gallery.support.SPANISH
import com.zerokoo.gallery.support.UNFOLDED
import com.zerokoo.gallery.support.screenRule
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class SettingsScreenshotTest(
    private val name: String,
    private val qualifiers: String,
    private val fontScale: Float,
    private val page: SettingsPage,
) {
    private val compose = screenRule()

    @get:Rule
    val rules: RuleChain =
        RuleChain
            .outerRule(
                object : ExternalResource() {
                    override fun before() {
                        RuntimeEnvironment.setQualifiers(qualifiers)
                        RuntimeEnvironment.setFontScale(fontScale)
                    }
                },
            ).around(compose)

    @Test
    fun settings() {
        val dark = "-night" in qualifiers
        val log = CrashLog(enabled = true, text = LOG.takeIf { name != "crash-log-none" })
        val state =
            SettingsUiState(
                if (dark) ThemeChoice.Dark else ThemeChoice.Device,
                Densities(),
                log,
                rebuildPercent = 42.takeIf { name == "rebuilding" },
                removeAds =
                    when (name) {
                        "ads-pending" -> RemoveAds(AdFree.Pending)
                        "ads-owned" -> RemoveAds(AdFree.Owned)
                        "ads-spanish" -> RemoveAds(AdFree.NotOwned, price = "3,29 €")
                        else -> RemoveAds(AdFree.NotOwned, price = "₩3,300").takeIf { name.startsWith("ads-") }
                    },
            )
        val place = PlaceAccessViewModel(FakePlaces())
        compose.setContent {
            GalleryTheme {
                PlaceholderApp(settings = { shown, onOpen, onBack ->
                    when (shown) {
                        SettingsPage.Settings -> {
                            SettingsContent(
                                state,
                                onChooseTheme = {},
                                onChooseDensity = { _, _ -> },
                                onRebuildIndex = {},
                                onSwitchCrashLog = {},
                                onOpenCrashLog = { onOpen(SettingsPage.CrashLog) },
                                onBuyAdFree = {},
                                onRestoreAdFree = {},
                                onBack,
                                placeSwitch = { PlaceSwitch(partialAccess = false, onAnswer = {}, place) },
                            )
                        }

                        SettingsPage.CrashLog -> {
                            CrashLogContent(log, onShare = {}, onBack)
                        }

                        SettingsPage.About -> {
                            AboutContent("0.1.0", onOpen, onBack)
                        }

                        SettingsPage.Privacy -> {
                            PrivacyScreen(onBack, hasAds = "ads-" in name)
                        }

                        SettingsPage.Libraries -> {
                            LibrariesContent(LIBRARIES, { onOpen(SettingsPage.License) }, onBack)
                        }

                        SettingsPage.License -> {
                            LicenseContent(LICENSE, onBack)
                        }
                    }
                })
            }
        }
        val (more, settings, about, privacy) = MENU.getValue(qualifiers.substringBefore('-'))
        compose
            .onNode(hasContentDescription(more) and isSelectable())
            .performSemanticsAction(SemanticsActions.OnClick)
        press(if (page <= SettingsPage.CrashLog) settings else about)
        when (page) {
            SettingsPage.CrashLog -> {
                press("오류 기록 보기")
            }

            SettingsPage.Privacy -> {
                press(privacy)
            }

            SettingsPage.Libraries -> {
                press("오픈소스 라이선스")
            }

            SettingsPage.License -> {
                press("오픈소스 라이선스")
                press("라이선스 전문 보기")
            }

            SettingsPage.Settings, SettingsPage.About -> {}
        }
        val file = "src/test/snapshots/settings-$name.png"
        if (name.startsWith("ads-")) {
            // performScrollTo 로는 광고 묶음이 떠 있는 메뉴 뒤에 놓인다.
            val scrolled = compose.onNode(hasScrollAction())
            if (name == "ads-spanish") {
                // 글이 커서 끝까지 넘기면 광고 묶음이 지나간다.
                compose.onNodeWithText("Quitar anuncios").performScrollTo()
                scrolled.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 150f) }
            } else {
                scrolled.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 10_000f) }
            }
            compose.waitForIdle()
        }
        if (name == "stop-crash-log") {
            compose.onNode(isToggleable() and hasText("오류 기록", substring = true)).performSemanticsAction(SemanticsActions.OnClick)
            compose.onNode(isDialog()).captureRoboImage(file)
        } else {
            captureScreenRoboImage(file)
        }
    }

    private fun press(text: String) {
        compose.onNodeWithText(text).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    companion object {
        /** 더보기, 설정, 앱 정보, 개인정보 안내. */
        private val MENU =
            mapOf(
                "ko" to listOf("더보기", "설정", "앱 정보", "개인정보 안내"),
                "en" to listOf("More", "Settings", "About", "Privacy"),
                "es" to listOf("Más", "Configuración", "Acerca de la app", "Privacidad"),
            )

        private val LOG =
            """
            app=0.1.0 model=Pixel 6 api=36
            java.lang.IllegalStateException
              photo: 1042
                at com.zerokoo.gallery.data.indexer.PhotoIndexer.populate(PhotoIndexer.kt:58)
                at android.os.Handler.dispatchMessage(Handler.java:106)
            ---
            """.trimIndent()

        private val LICENSE =
            List(12) {
                "${it + 1}. Terms. Subject to the terms and conditions of this License, each Contributor hereby grants to You a perpetual license."
            }

        private val LIBRARIES =
            listOf(
                Library("Activity Compose", "androidx.activity:activity-compose", "1.12.4"),
                Library("coil-core", "io.coil-kt.coil3:coil-core", "3.0.4"),
                Library("Compose Material3 Components", "androidx.compose.material3:material3", "1.4.0"),
                Library("Hilt Android", "com.google.dagger:hilt-android", "2.56.2"),
                Library("kotlinx-coroutines-core", "org.jetbrains.kotlinx:kotlinx-coroutines-core", "1.9.0"),
                Library("Material Adaptive Navigation Suite", "androidx.compose.material3:material3-adaptive-navigation-suite", "1.4.0"),
                Library("Room-Runtime", "androidx.room:room-runtime", "2.7.2"),
            )

        @JvmStatic
        @Parameters(name = "{0}")
        fun cases(): List<Array<Any>> =
            listOf(
                arrayOf("phone-light", "$PHONE-notnight-420dpi", 1f, SettingsPage.Settings),
                arrayOf("phone-dark", "$PHONE-night-420dpi", 1f, SettingsPage.Settings),
                arrayOf("folded-light", "$FOLDED-notnight-420dpi", 1f, SettingsPage.Settings),
                arrayOf("unfolded-light", "$UNFOLDED-notnight-420dpi", 1f, SettingsPage.Settings),
                arrayOf("unfolded-dark", "$UNFOLDED-night-420dpi", 1f, SettingsPage.Settings),
                arrayOf("large-text", "en-w360dp-h800dp-notnight-420dpi", 2f, SettingsPage.Settings),
                arrayOf("ads-phone-light", "$PHONE-notnight-420dpi", 1f, SettingsPage.Settings),
                arrayOf("ads-unfolded-dark", "$UNFOLDED-night-420dpi", 1f, SettingsPage.Settings),
                arrayOf("ads-pending", "$FOLDED-notnight-420dpi", 1f, SettingsPage.Settings),
                arrayOf("ads-owned", "$FOLDED-night-420dpi", 1f, SettingsPage.Settings),
                arrayOf("ads-spanish", SPANISH, 2f, SettingsPage.Settings),
                arrayOf("rebuilding", "$PHONE-notnight-420dpi", 1f, SettingsPage.Settings),
                arrayOf("stop-crash-log", "$PHONE-notnight-420dpi", 1f, SettingsPage.Settings),
                arrayOf("crash-log-phone-light", "$PHONE-notnight-420dpi", 1f, SettingsPage.CrashLog),
                arrayOf("crash-log-folded-light", "$FOLDED-notnight-420dpi", 1f, SettingsPage.CrashLog),
                arrayOf("crash-log-unfolded-dark", "$UNFOLDED-night-420dpi", 1f, SettingsPage.CrashLog),
                arrayOf("crash-log-none", "$PHONE-notnight-420dpi", 1f, SettingsPage.CrashLog),
                arrayOf("about-phone-light", "$PHONE-notnight-420dpi", 1f, SettingsPage.About),
                arrayOf("about-folded-light", "$FOLDED-notnight-420dpi", 1f, SettingsPage.About),
                arrayOf("about-unfolded-dark", "$UNFOLDED-night-420dpi", 1f, SettingsPage.About),
                arrayOf("privacy-phone-dark", "$PHONE-night-420dpi", 1f, SettingsPage.Privacy),
                arrayOf("privacy-folded-dark", "$FOLDED-night-420dpi", 1f, SettingsPage.Privacy),
                arrayOf("privacy-unfolded-light", "$UNFOLDED-notnight-420dpi", 1f, SettingsPage.Privacy),
                arrayOf("privacy-large-text", "en-w360dp-h800dp-notnight-420dpi", 2f, SettingsPage.Privacy),
                arrayOf("privacy-ads-phone-light", "$PHONE-notnight-420dpi", 1f, SettingsPage.Privacy),
                arrayOf("privacy-ads-spanish", SPANISH, 2f, SettingsPage.Privacy),
                arrayOf("libraries-phone-light", "$PHONE-notnight-420dpi", 1f, SettingsPage.Libraries),
                arrayOf("libraries-folded-light", "$FOLDED-notnight-420dpi", 1f, SettingsPage.Libraries),
                arrayOf("libraries-unfolded-dark", "$UNFOLDED-night-420dpi", 1f, SettingsPage.Libraries),
                arrayOf("license-phone-dark", "$PHONE-night-420dpi", 1f, SettingsPage.License),
                arrayOf("license-folded-dark", "$FOLDED-night-420dpi", 1f, SettingsPage.License),
                arrayOf("license-unfolded-light", "$UNFOLDED-notnight-420dpi", 1f, SettingsPage.License),
            )
    }
}
