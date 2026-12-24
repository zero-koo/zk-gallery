package com.zerokoo.gallery.feature.grid

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.data.repository.PhotoRepository
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ko-rKR-w411dp-h914dp-420dpi")
class GridScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var picks = 0

    private fun show(pickedCount: Int?) =
        compose.setContent { GalleryTheme { GridContent(pickedCount, onPickPhotos = { picks++ }) } }

    @Test
    fun `picked photos are counted again every time the screen comes back to the front`() {
        var picked = 2
        val photos = mockk<PhotoRepository> { every { visibleCountFlow() } returns flow { emit(picked) } }
        val viewModel = GridViewModel(photos)
        compose.setContent {
            GalleryTheme { GridScreen(partialAccess = true, onPickPhotos = {}, viewModel = { viewModel }) }
        }
        compose.onNodeWithText("고른 사진 2장 ·").assertExists()

        // 시스템의 권한 창은 앱을 멈추기만 한다.
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        picked = 0
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)

        compose.onNodeWithText("아직 고른 사진이 없어요").assertExists()
    }

    @Test
    fun `full access has nothing to change`() {
        show(pickedCount = null)
        compose.onNode(hasClickAction()).assertDoesNotExist()
    }

    @Test
    fun `partial access shows how many photos are picked and lets them be changed`() {
        show(pickedCount = 1234)
        compose.onNodeWithText("고른 사진 1,234장 ·").assertExists()
        compose.onNodeWithText("바꾸기").performClick()
        picks shouldBe 1
    }

    @Test
    fun `partial access without picked photos asks to pick some`() {
        show(pickedCount = 0)
        compose.onNodeWithText("아직 고른 사진이 없어요").assertExists()
        compose.onNodeWithText("사진 고르기").performClick()
        picks shouldBe 1
    }
}
