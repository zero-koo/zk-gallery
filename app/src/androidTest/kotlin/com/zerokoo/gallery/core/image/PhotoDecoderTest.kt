package com.zerokoo.gallery.core.image

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.media.ExifInterface
import android.provider.MediaStore
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zerokoo.gallery.support.MediaStoreTestHelper
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.matchers.ints.shouldBeInRange
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class PhotoDecoderTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val decoder = AndroidPhotoDecoder(context.contentResolver)
    private val uri = MediaStoreTestHelper.insertTestJpeg()
    private val file =
        MediaStoreTestHelper.resolver.query(uri, arrayOf(MediaStore.Images.Media.DATA), null, null)!!.use { rows ->
            rows.moveToFirst()
            File(rows.getString(0))
        }

    @After fun cleanup() {
        MediaStoreTestHelper.delete(uri)
    }

    /** 가로 넷, 세로 셋으로 나눈 칸마다 색이 다르다. */
    private fun writeCells(orientation: Int = ExifInterface.ORIENTATION_NORMAL) {
        val bitmap = createBitmap(COLUMNS * CELL, ROWS * CELL)
        val canvas = Canvas(bitmap)
        for (row in 0 until ROWS) {
            for (column in 0 until COLUMNS) {
                val paint = Paint().apply { color = Color.rgb(40 + column * 60, 40 + row * 80, 128) }
                canvas.drawRect(column * CELL.toFloat(), row * CELL.toFloat(), (column + 1f) * CELL, (row + 1f) * CELL, paint)
            }
        }
        // ExifInterface 는 옆에 새 파일을 만들어 바꾼다. 안드로이드 11 은 사진 폴더에서 그것을 막는다.
        val draft = File(context.cacheDir, "cells.jpg")
        draft.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 100, it) }
        bitmap.recycle()
        ExifInterface(draft.path).run {
            setAttribute(ExifInterface.TAG_ORIENTATION, orientation.toString())
            saveAttributes()
        }
        file.writeBytes(draft.readBytes())
        draft.delete()
    }

    private suspend fun part(
        area: Rect,
        screen: IntSize,
    ) = decoder.parts(uri, flowOf(VisiblePart(area, screen))).filterNotNull().first()

    private fun Bitmap.at(
        x: Float,
        y: Float,
    ): Int =
        copy(Bitmap.Config.ARGB_8888, false).run {
            get((x * width).toInt().coerceAtMost(width - 1), (y * height).toInt().coerceAtMost(height - 1))
        }

    private fun isNear(
        a: Int,
        b: Int,
    ) = abs(Color.red(a) - Color.red(b)) < 12 && abs(Color.green(a) - Color.green(b)) < 12 && abs(Color.blue(a) - Color.blue(b)) < 12

    @Test fun a_part_shows_the_same_place_as_the_whole_photo_however_it_was_turned() =
        runBlocking<Unit> {
            for (orientation in ExifInterface.ORIENTATION_FLIP_HORIZONTAL..ExifInterface.ORIENTATION_ROTATE_270) {
                writeCells(orientation)
                val whole = decoder.whole(uri, IntSize(CELL * 4, CELL * 4)).bitmap
                // 칸의 경계를 피해 고른 자리다.
                val part = part(Rect(0.55f, 0.05f, 0.95f, 0.6f), IntSize(CELL, CELL))
                for ((x, y) in listOf(0.6f to 0.1f, 0.9f to 0.1f, 0.6f to 0.55f, 0.9f to 0.55f)) {
                    val inPart = part.bitmap.at((x - part.area.left) / part.area.width, (y - part.area.top) / part.area.height)
                    withClue("방향 $orientation, 자리 $x $y: ${Integer.toHexString(whole.at(x, y))} ${Integer.toHexString(inPart)}") {
                        isNear(whole.at(x, y), inPart) shouldBe true
                    }
                }
            }
        }

    @Test fun a_part_is_about_as_big_as_the_screen_it_fills() =
        runBlocking<Unit> {
            writeCells()
            val screen = IntSize(300, 225)
            for (side in listOf(1f, 0.7f, 0.5f, 0.3f)) {
                val bitmap = part(Rect(0f, 0f, side, side), screen).bitmap
                withClue("보이는 만큼 $side") { bitmap.width shouldBeInRange 150..430 }
            }
        }

    @Test fun a_photo_is_made_to_fit_but_never_enlarged() =
        runBlocking<Unit> {
            writeCells(ExifInterface.ORIENTATION_ROTATE_90)
            decoder.whole(uri, IntSize(150, 1000)).run {
                source shouldBe IntSize(ROWS * CELL, COLUMNS * CELL)
                IntSize(bitmap.width, bitmap.height) shouldBe IntSize(150, 200)
            }
            decoder.whole(uri, IntSize(9000, 9000)).bitmap.width shouldBe ROWS * CELL
        }

    /** 절반, 4분의 1, 8분의 1 을 넘으면 한 단계 큰 그림부터 풀어야 해서 메모리를 몇 배로 쓴다. */
    @Test fun a_big_photo_a_little_over_a_clean_fraction_is_read_at_that_fraction() =
        runBlocking<Unit> {
            val big = createBitmap(4000, 3000, Bitmap.Config.RGB_565)
            file.outputStream().use { big.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            for ((asked, given) in listOf(
                510 to 500,
                620 to 620,
                1000 to 1000,
                1080 to 1000,
                1300 to 1300,
                1800 to 1800,
                2000 to 2000,
                2200 to 2000,
                2600 to 2600,
            )) {
                withClue("너비 $asked") { decoder.whole(uri, IntSize(asked, asked)).bitmap.width shouldBe given }
            }
        }

    @Test fun a_small_photo_fills_what_was_asked() =
        runBlocking<Unit> {
            writeCells()
            decoder.whole(uri, IntSize(880, 880)).bitmap.width shouldBe 880
        }

    @Test fun a_file_that_is_not_a_photo_or_is_gone_can_not_be_read() =
        runBlocking<Unit> {
            file.writeText("사진이 아니다")
            shouldThrow<IOException> { decoder.whole(uri, IntSize(100, 100)) }
            decoder.parts(uri, flowOf(VisiblePart(Rect(0f, 0f, 1f, 1f), IntSize(100, 100)))).toList() shouldBe emptyList()
            file.delete()
            shouldThrow<IOException> { decoder.whole(uri, IntSize(100, 100)) }
        }

    private companion object {
        const val COLUMNS = 4
        const val ROWS = 3
        const val CELL = 400
    }
}
