package com.zerokoo.gallery.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.core.ui.glass.rememberBackdrop
import com.zerokoo.gallery.support.screenRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ko-rKR-w411dp-h914dp-160dpi")
class FastScrollerTest {
    @get:Rule
    val compose = screenRule()

    private var height by mutableIntStateOf(400)

    @Test
    fun `the handle does not appear where it has no room to move`() {
        compose.setContent {
            val list = rememberLazyListState()
            GalleryTheme {
                Box(Modifier.size(width = 300.dp, height = height.dp)) {
                    LazyColumn(state = list, modifier = Modifier.testTag("list")) {
                        items(500) { Box(Modifier.fillMaxWidth().height(20.dp)) }
                    }
                    FastScroller(
                        heights = Rows(height),
                        list = list,
                        backdrop = rememberBackdrop(),
                        firstHeight = { list.firstVisibleItemIndex * 20 },
                        onScrollTo = list::requestScrollToItem,
                        month = null,
                    )
                }
            }
        }
        compose.mainClock.autoAdvance = false
        swipe()
        compose.onNodeWithTag("fast-scroller").assertExists()

        height = 50
        swipe()
        compose.onNodeWithTag("fast-scroller").assertDoesNotExist()
    }

    private fun swipe() {
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithTag("list").performTouchInput { swipeUp(durationMillis = 100) }
        compose.mainClock.advanceTimeBy(500L)
    }

    /** 20px 짜리 줄 오백. */
    private class Rows(
        override val viewport: Int,
    ) : ScrollHeights {
        override val scrollable = 500 * 20 - viewport

        override fun itemAt(height: Int) = height / 20 to height % 20
    }
}
