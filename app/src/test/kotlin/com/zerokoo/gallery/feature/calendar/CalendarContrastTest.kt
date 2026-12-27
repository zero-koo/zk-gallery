package com.zerokoo.gallery.feature.calendar

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.get
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.data.model.DayBucket
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.support.DrawnPhotos
import com.zerokoo.gallery.support.contrastWith
import com.zerokoo.gallery.support.pixels
import com.zerokoo.gallery.support.screenRule
import io.kotest.assertions.assertSoftly
import io.kotest.assertions.withClue
import io.kotest.matchers.doubles.shouldBeGreaterThanOrEqual
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.YearMonth

/** 흰 사진 위에서도 날짜가 읽히는지 본다. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ko-rKR-w360dp-h800dp-420dpi")
class CalendarContrastTest {
    @get:Rule(order = 0)
    val drawn = DrawnPhotos(plain = Color.White.toArgb())

    @get:Rule(order = 1)
    val compose = screenRule()

    @Test fun `보통 글자`() = check()

    @Test
    @Config(fontScale = 2f)
    fun `가장 큰 글자`() = check()

    private fun check() {
        val june = YearMonth.of(2026, 6)
        val days = listOf(4, 9).associate { june.atDay(it) to DayBucket(1, GridPhoto(it.toLong(), 0L, 0L)) }
        val state = CalendarUiState(today = june.atDay(9), months = listOf(june), unknown = null, isIndexing = false, indexPercent = null)
        compose.setContent { GalleryTheme { CalendarContent(state, { MutableStateFlow(days) }, onOpenDay = {}) } }
        compose.waitForIdle()
        val pixels = compose.activity.window.pixels()
        val density = Density(compose.activity)
        assertSoftly {
            listOf("4일 목요일", "9일 화요일").forEach { day ->
                val cell = compose.onNodeWithContentDescription("2026년 6월 $day, 사진 1장").fetchSemanticsNode().boundsInWindow
                // 숫자의 위쪽 끝과 가운데. 한 자리 숫자라 칸의 왼쪽에는 글이 없다.
                val size = with(density) { 18.sp.toPx() }
                for (up in listOf(0.9f, 0.5f)) {
                    withClue("$day, 글자의 $up") {
                        val y = cell.bottom - with(density) { 3.dp.toPx() } - size * up
                        val pixel = pixels[(cell.left + cell.width * 0.2f).toInt(), y.toInt()]
                        Color(pixel).contrastWith(Color.White) shouldBeGreaterThanOrEqual 4.5
                    }
                }
            }
        }
    }
}
