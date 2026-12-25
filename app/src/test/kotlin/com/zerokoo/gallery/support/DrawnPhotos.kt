package com.zerokoo.gallery.support

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.core.graphics.createBitmap
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import com.zerokoo.gallery.core.image.Thumbnail
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.model.PhotoDay
import com.zerokoo.gallery.data.model.PhotosByDay
import kotlinx.coroutines.Dispatchers
import org.junit.rules.ExternalResource
import java.io.IOException
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset

/** 사진의 번호로 하늘과 언덕을 그려 주는 이미지 로더. [broken] 에 든 번호는 읽지 못한다. [plain] 이 있으면 모두 그 색으로 칠한다. */
@OptIn(DelicateCoilApi::class)
class DrawnPhotos(
    private val broken: Set<Long> = emptySet(),
    private val plain: Int? = null,
) : ExternalResource() {
    override fun before() {
        SingletonImageLoader.setUnsafe(
            ImageLoader
                .Builder(ApplicationProvider.getApplicationContext())
                .components {
                    add(
                        Fetcher.Factory<Thumbnail> { thumbnail, _, _ ->
                            Fetcher {
                                val id = thumbnail.uri.lastPathSegment!!.toLong()
                                if (id in broken) throw IOException("깨진 사진")
                                ImageFetchResult(draw(id).asImage(), isSampled = false, dataSource = DataSource.MEMORY)
                            }
                        },
                    )
                }.coroutineContext(Dispatchers.Main.immediate)
                .build(),
        )
    }

    override fun after() = SingletonImageLoader.reset()

    private fun draw(id: Long): Bitmap {
        val side = 120
        val hue = (id * 47 % 360).toFloat()
        return createBitmap(side, side).also { bitmap ->
            val canvas = Canvas(bitmap)
            if (plain != null) return@also canvas.drawColor(plain)
            val paint = Paint()
            paint.shader =
                LinearGradient(
                    0f,
                    0f,
                    0f,
                    side.toFloat(),
                    Color.HSVToColor(floatArrayOf(hue, 0.35f, 0.95f)),
                    Color.HSVToColor(floatArrayOf((hue + 40) % 360, 0.5f, 0.75f)),
                    Shader.TileMode.CLAMP,
                )
            canvas.drawRect(0f, 0f, side.toFloat(), side.toFloat(), paint)
            paint.shader = null
            paint.color = Color.HSVToColor(floatArrayOf((hue + 180) % 360, 0.45f, 0.35f))
            canvas.drawRect(0f, 70f + id % 30, side.toFloat(), side.toFloat(), paint)
        }
    }
}

/** 최근 달부터 [counts] 장씩. 한 달 안에서는 28일부터 하루에 [perDay] 장씩 내려간다. */
fun photosByDay(
    vararg counts: Pair<YearMonth?, Int>,
    perDay: Int = 1,
    zone: ZoneId = ZoneOffset.UTC,
): PhotosByDay {
    val days =
        counts.flatMap { (month, count) ->
            if (month == null) return@flatMap listOf(null to count)
            require(count <= 28 * perDay) { "한 달에 다 들어가지 않는다" }
            List(count) { it }.chunked(perDay).mapIndexed { index, photos -> month.atDay(28 - index) to photos.size }
        }
    return photosOn(*days.toTypedArray(), zone = zone)
}

/** 최근 날부터 그 장수만큼. 번호는 최근 것일수록 크다. 오늘은 [TODAY] 다. */
fun photosOn(
    vararg days: Pair<LocalDate?, Int>,
    zone: ZoneId = ZoneOffset.UTC,
): PhotosByDay {
    var id = days.sumOf { it.second }.toLong()
    return PhotosByDay(
        zone,
        TODAY,
        days.map { (date, count) ->
            val taken =
                date
                    ?.atTime(12, 0)
                    ?.atZone(zone)
                    ?.toInstant()
                    ?.toEpochMilli()
            PhotoDay(date, List(count) { GridPhoto(id--, taken, dateModifiedUtc = 0L) })
        },
    )
}

val TODAY: LocalDate = LocalDate.of(2026, 6, 28)
