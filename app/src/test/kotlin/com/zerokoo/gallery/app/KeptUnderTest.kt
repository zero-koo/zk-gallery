package com.zerokoo.gallery.app

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.core.ui.CollectWhileUncovered
import com.zerokoo.gallery.support.screenRule
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 전체 화면이 덮은 격자는 버리지 않되, 없는 것과 같아야 한다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en-w411dp-h914dp-420dpi")
class KeptUnderTest {
    @get:Rule
    val compose = screenRule()

    private val app = StateRestorationTester(compose)
    private var timesMade = 0
    private var hasButtons by mutableStateOf(true)
    private val events = Channel<String>(Channel.BUFFERED)
    private val told = mutableListOf<String>()
    private val focused = mutableListOf<String>()
    private var inFocus: String? = null
    private lateinit var focus: FocusManager
    private lateinit var inputMode: InputModeManager

    @Before
    fun showApp() {
        app.setContent {
            focus = LocalFocusManager.current
            inputMode = LocalInputModeManager.current
            GalleryTheme {
                GalleryApp(
                    photos = { _, onOpen ->
                        remember { timesMade++ }
                        CollectWhileUncovered(remember { events.receiveAsFlow() }) { told += it }
                        var count by rememberSaveable { mutableIntStateOf(0) }
                        Column {
                            Link("count $count") { count++ }
                            Link("open") { onOpen(1L) }
                        }
                    },
                    calendar = {},
                    day = { _, _, _ -> },
                    map = { _, _ -> },
                    place = { _, _, _ -> },
                    favorites = { _, _, _ -> },
                    trash = {},
                    albums = { _, _ -> },
                    album = { _, _, _ -> },
                    tag = { _, _, _ -> },
                    cover = {},
                    settings = { _, _, _ -> },
                    viewer = { _, onBack ->
                        Column {
                            if (hasButtons) {
                                Link("leave", onBack)
                                Link("star") {}
                            }
                        }
                    },
                )
            }
        }
    }

    @Composable
    private fun Link(
        name: String,
        onClick: () -> Unit,
    ) = TextButton(
        onClick,
        Modifier.onFocusChanged { state ->
            if (state.isFocused) focused += name
            if (state.isFocused) {
                inFocus = name
            } else if (inFocus == name) {
                inFocus = null
            }
        },
    ) { Text(name) }

    private fun press(name: String) {
        compose.onNodeWithText(name).performClick()
        compose.waitForIdle()
    }

    private fun focusAround() {
        focused.clear()
        compose.runOnIdle { inputMode.requestInputMode(InputMode.Keyboard) }
        for (direction in listOf(FocusDirection.Next, FocusDirection.Previous, FocusDirection.Down, FocusDirection.Up)) {
            repeat(8) { compose.runOnIdle { focus.moveFocus(direction) } }
        }
    }

    @Test
    fun `the grid is not made again when the viewer closes`() {
        press("open")
        press("leave")
        compose.onNodeWithText("count 0").assertExists()
        timesMade shouldBe 1
    }

    @Test
    fun `the covered grid is neither read nor focused`() {
        focusAround()
        focused shouldContain "open"

        press("open")
        compose.onNodeWithText("open").assertDoesNotExist()
        focusAround()
        focused shouldContain "star"
        focused shouldNotContain "open"

        press("leave")
        focusAround()
        focused shouldContain "open"
    }

    @Test
    fun `the covered grid is not focused even when the viewer hid its buttons`() {
        press("open")
        hasButtons = false
        compose.waitForIdle()
        focusAround()
        focused.shouldBeEmpty()
    }

    @Test
    fun `what the covered grid has to tell waits until the viewer closes`() {
        press("open")
        events.trySend("not saved")
        compose.waitForIdle()
        told.shouldBeEmpty()

        press("leave")
        told shouldBe listOf("not saved")
    }

    @Test
    fun `opening a photo does not leave the focus on the covered grid`() {
        focusAround()
        compose.runOnIdle { while (inFocus != "open") focus.moveFocus(FocusDirection.Next) }
        press("open")
        compose.runOnIdle { inFocus shouldNotBe "open" }
    }

    @Test
    fun `the grid keeps its place when the activity is made again twice under the viewer`() {
        press("count 0")
        press("open")
        repeat(2) { app.emulateSavedInstanceStateRestore() }
        press("leave")
        compose.onNodeWithText("count 1").assertExists()
    }
}
