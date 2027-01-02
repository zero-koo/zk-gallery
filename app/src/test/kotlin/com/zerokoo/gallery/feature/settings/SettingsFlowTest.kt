package com.zerokoo.gallery.feature.settings

import android.content.Intent
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import com.zerokoo.gallery.app.PlaceholderApp
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.data.billing.StorePurchase
import com.zerokoo.gallery.data.billing.StoreUpdate
import com.zerokoo.gallery.data.model.CrashLog
import com.zerokoo.gallery.data.model.Densities
import com.zerokoo.gallery.data.model.Density
import com.zerokoo.gallery.data.model.ThemeChoice
import com.zerokoo.gallery.data.repository.AdFreeRepository
import com.zerokoo.gallery.data.repository.AdFreeRepositoryImpl
import com.zerokoo.gallery.data.repository.CrashLogRepository
import com.zerokoo.gallery.data.repository.IndexRepository
import com.zerokoo.gallery.data.repository.NoAdsRepository
import com.zerokoo.gallery.data.repository.ThemeRepository
import com.zerokoo.gallery.support.FakeGridSettings
import com.zerokoo.gallery.support.FakePlayStore
import com.zerokoo.gallery.support.UNFOLDED
import com.zerokoo.gallery.support.screenRule
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** 메뉴에서 설정과 앱 정보까지 들어가 바꾸고 돌아온다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ko-rKR-w411dp-h914dp-420dpi")
class SettingsFlowTest {
    @get:Rule val compose = screenRule()

    private val themes =
        object : ThemeRepository {
            override val theme = MutableStateFlow(ThemeChoice.Device)

            override suspend fun choose(theme: ThemeChoice) {
                this.theme.value = theme
            }

            override fun applyToSystem() = Unit
        }
    private val grid = FakeGridSettings()
    private val crashLogs =
        object : CrashLogRepository {
            override val log = MutableStateFlow(CrashLog(enabled = false, text = null))

            override suspend fun setEnabled(enabled: Boolean) {
                log.value = CrashLog(enabled, text = null)
            }
        }
    private val index =
        object : IndexRepository {
            override val firstIndexPercent = MutableStateFlow<Int?>(null)

            override suspend fun startFirstIndex() = Unit

            override val rebuildPercent = MutableStateFlow<Int?>(null)
            var rebuilds = 0
            val answer = CompletableDeferred<Boolean>()

            override suspend fun rebuild(): Boolean {
                rebuilds++
                rebuildPercent.value = 0
                return answer.await().also { rebuildPercent.value = null }
            }
        }

    private val store = FakePlayStore()
    private var adFree: AdFreeRepository =
        AdFreeRepositoryImpl(
            ApplicationProvider.getApplicationContext(),
            store,
            CoroutineScope(Dispatchers.Unconfined),
            Dispatchers.Unconfined,
        )

    private val settings by lazy { SettingsViewModel(themes, grid, crashLogs, index, adFree) }

    @Before
    fun showApp() {
        val crashLog = CrashLogViewModel(crashLogs)
        compose.setContent {
            GalleryTheme {
                PlaceholderApp(settings = { page, onOpen, onBack ->
                    when (page) {
                        SettingsPage.Settings -> SettingsScreen(onOpen, onBack, settings, placeSwitch = {})
                        SettingsPage.CrashLog -> CrashLogScreen(onBack, crashLog)
                        SettingsPage.About -> AboutContent("0.1.0", onOpen, onBack)
                        SettingsPage.Privacy -> PrivacyScreen(onBack)
                        SettingsPage.Libraries -> LibrariesContent(emptyList(), { onOpen(SettingsPage.License) }, onBack)
                        SettingsPage.License -> LicenseContent(listOf("the license"), onBack)
                    }
                })
            }
        }
    }

    private fun openFromMore(label: String) {
        compose.onNode(hasContentDescription("더보기") and isSelectable()).performClick()
        compose.onNodeWithText(label).performClick()
        compose.waitForIdle()
    }

    private fun press(text: String) {
        compose.onNodeWithText(text).performScrollTo().performClick()
        compose.waitForIdle()
    }

    private fun chip(text: String) = compose.onNode(hasText(text) and isSelectable())

    /** 화면의 끝에 있다. 끝까지 넘기지 않으면 메뉴에 가려 메뉴가 대신 눌린다. */
    private fun scrollToCrashLog() = compose.onNode(hasScrollAction()).performTouchInput { swipeUp() }

    private val crashLogSwitch: SemanticsNodeInteraction
        get() {
            scrollToCrashLog()
            return compose.onNode(isToggleable())
        }

    @Test
    fun `the theme and the columns are chosen with one tap`() {
        openFromMore("설정")
        chip("기기 설정").assertIsSelected()
        chip("4열").assertIsSelected()

        chip("다크").performClick()
        chip("6열").performClick()

        chip("다크").assertIsSelected()
        chip("6열").assertIsSelected()
        themes.theme.value shouldBe ThemeChoice.Dark
        grid.densities.value shouldBe Densities(narrow = Density.Six)
    }

    @Test
    fun `buying from the settings removes the offer and says so`() {
        openFromMore("설정")
        compose.onNodeWithText("광고 없애기").performScrollTo()
        compose.onNodeWithText("₩3,300").assertExists()
        store.outcome = StoreUpdate.Changed(listOf(StorePurchase("token", isPaid = true, isAcknowledged = false)))

        press("광고 없애기")

        compose.onNodeWithText("광고를 없앴어요").assertExists()
        compose.onNodeWithText("산 것 되찾기").assertDoesNotExist()
        compose.onNodeWithText("₩3,300").assertDoesNotExist()
    }

    @Test
    fun `an app built without ads has nothing to buy or restore`() {
        adFree = NoAdsRepository
        openFromMore("설정")
        compose.onNodeWithText("오류 기록").assertExists()
        for (text in listOf("광고", "광고 없애기", "산 것 되찾기", "광고를 없앴어요. 고마워요.")) compose.onNodeWithText(text).assertDoesNotExist()
    }

    @Test
    fun `restoring says when nothing was bought`() {
        openFromMore("설정")
        press("산 것 되찾기")
        compose.onNodeWithText("지금 구글 계정으로 산 기록이 없어요").assertExists()
    }

    @Test
    @Config(qualifiers = "$UNFOLDED-420dpi")
    fun `the columns chosen on a wide screen are only for wide screens`() {
        openFromMore("설정")
        chip("6열").assertIsSelected()

        chip("8열").performClick()

        chip("8열").assertIsSelected()
        grid.densities.value shouldBe Densities(wide = Density.Eight)
    }

    @Test
    fun `the index is rebuilt once at a time and the end is told`() {
        openFromMore("설정")
        press("색인 다시 만들기")
        compose.waitUntil(5_000L) { compose.onAllNodes(hasText("색인 만드는 중 0%", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("색인 다시 만들기").assertIsNotEnabled()

        compose.runOnIdle(settings::rebuildIndex)

        index.answer.complete(true)
        compose.waitUntil(5_000L) { compose.onAllNodes(hasText("색인을 다시 만들었어요")).fetchSemanticsNodes().isNotEmpty() }
        index.rebuilds shouldBe 1
    }

    @Test
    fun `an index that could not be rebuilt is told`() {
        openFromMore("설정")
        index.answer.complete(false)
        press("색인 다시 만들기")
        compose.waitUntil(5_000L) { compose.onAllNodes(hasText("다시 만들지 못했어요", substring = true)).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `the crash log is off until it is turned on, and turning it off asks only when something would be deleted`() {
        openFromMore("설정")
        crashLogSwitch.assertIsOff()
        compose.onNodeWithText("오류 기록 보기").assertDoesNotExist()

        crashLogSwitch.performClick()
        crashLogSwitch.assertIsOn()
        crashLogSwitch.performClick()
        crashLogSwitch.assertIsOff()

        crashLogs.log.value = CrashLog(enabled = true, text = "java.lang.IllegalStateException")
        crashLogSwitch.performClick()
        compose.onNodeWithText("남아 있는 기록도 지워져요.").assertExists()
        compose.onNodeWithText("취소").performClick()
        crashLogs.log.value.text shouldBe "java.lang.IllegalStateException"

        crashLogSwitch.performClick()
        compose.onNodeWithText("끄기").performClick()
        crashLogs.log.value shouldBe CrashLog(enabled = false, text = null)
    }

    @Test
    fun `the whole crash log is read before it can be shared`() {
        crashLogs.log.value = CrashLog(enabled = true, text = "java.lang.IllegalStateException")
        openFromMore("설정")
        scrollToCrashLog()
        compose.onNodeWithText("오류 기록 보기").performClick()
        compose.onNodeWithText("java.lang.IllegalStateException").assertExists()
        compose.onNodeWithContentDescription("공유").performClick()
        val sent = shadowOf(compose.activity).nextStartedActivity.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)!!
        sent.getStringExtra(Intent.EXTRA_TEXT) shouldBe "java.lang.IllegalStateException"

        crashLogs.log.value = CrashLog(enabled = true, text = null)
        compose.onNodeWithText("남은 오류 기록이 없어요").assertExists()
        compose.onNodeWithContentDescription("공유").assertDoesNotExist()
        compose.onNodeWithContentDescription("뒤로").performClick()
        compose.onNodeWithText("오류 기록 보기").assertExists()
    }

    @Test
    fun `about leads to privacy and the licenses, and back returns one step`() {
        openFromMore("앱 정보")
        press("개인정보 안내")
        compose.onNodeWithText("사진은 이 기기를 떠나지 않아요").assertExists()
        compose.onNodeWithContentDescription("뒤로").performClick()

        press("오픈소스 라이선스")
        compose.onNodeWithText("라이선스 전문 보기").performClick()
        compose.onNodeWithText("the license").assertExists()
        Espresso.pressBackUnconditionally()
        compose.onNodeWithText("라이선스 전문 보기").assertExists()
        Espresso.pressBackUnconditionally()
        compose.onNodeWithText("버전 0.1.0").assertExists()
        compose.onNode(hasContentDescription("더보기") and isSelectable()).assertIsSelected()
        compose.onNodeWithContentDescription("뒤로").performClick()
        chip("사진").assertIsSelected()
    }
}
