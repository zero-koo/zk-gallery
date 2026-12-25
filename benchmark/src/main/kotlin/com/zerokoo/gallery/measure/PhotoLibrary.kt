package com.zerokoo.gallery.measure

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.media.ExifInterface
import android.net.Uri
import android.provider.MediaStore
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.time.Duration
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executors
import java.util.concurrent.Future
import kotlin.random.Random

private const val FOLDER = "Pictures/zk-gallery-benchmark/"
private const val SPAN_HOURS = 10 * 365 * 24L
private const val KINDS = 8
private const val ALBUMS = 12

/** 만들어 넣는 사진. 기기에 있던 사진은 건드리지 않는다. 지우는 것은 measure.sh 가 폴더째로 한다. */
object PhotoLibrary {
    private val EXIF_DATE = DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss")
    private const val PLACEHOLDER = "1971:02:03 04:05:06"
    private const val MAX_PHOTOS = 20_000

    private val resolver get() = InstrumentationRegistry.getInstrumentation().context.contentResolver
    private val images: Uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI

    /** 1200만 화소 사진이 [total] 장이 될 때까지 더한다. 10년에 고르게 흩어진다. */
    fun fill(total: Int) = add("photo", total, List(KINDS) { drawn(it, 4000, 3000) })

    /** 줄의 수만 채우는 아주 작은 사진. */
    fun fillRows(total: Int) = add("row", total, List(KINDS) { drawn(it, 32, 24) })

    /** 하루에 몰린 아주 작은 사진. 지금부터 1초씩 거슬러 간다. */
    fun fillDay(total: Int) = add("day", total, List(KINDS) { drawn(it, 32, 24) }) { newest, i -> newest.minusSeconds(i.toLong()) }

    /** 다른 앱이 사진을 한 장 더하거나 지운 것처럼 한다. */
    fun change(turn: Int) {
        if (turn % 2 == 0) {
            insert("change-$turn.jpg", "changes", OffsetDateTime.now(ZoneOffset.UTC), drawn(turn % KINDS, 32, 24))
        } else {
            resolver.delete(images, "${MediaStore.Images.Media.RELATIVE_PATH} = ?", arrayOf("${FOLDER}changes/"))
        }
    }

    private fun add(
        kind: String,
        total: Int,
        drawn: List<ByteArray>,
        takenAt: (newest: OffsetDateTime, i: Int) -> OffsetDateTime = ::scattered,
    ) {
        val newest = OffsetDateTime.now(ZoneOffset.UTC)
        val existing = names(kind)
        val workers = Executors.newFixedThreadPool(4)
        val writes: List<Future<*>> =
            (0 until total).filter { name(kind, it) !in existing }.map { i ->
                workers.submit {
                    insert(name(kind, i), "album-%02d".format(i % ALBUMS), takenAt(newest, i), drawn[i % drawn.size])
                }
            }
        writes.forEach { it.get() }
        workers.shutdown()
        check(names(kind).size >= total) { "사진이 모자란다: ${names(kind).size} / $total" }
    }

    /** 5천 장만 있을 때도 10년에 흩어지도록 순서를 섞는다. 소수를 곱하면 겹치지 않는다. */
    private fun scattered(
        newest: OffsetDateTime,
        i: Int,
    ): OffsetDateTime {
        val place = i * 7_919L % MAX_PHOTOS
        return newest.minus(Duration.ofMinutes(SPAN_HOURS * 60 * place / MAX_PHOTOS))
    }

    private fun name(
        kind: String,
        i: Int,
    ) = "$kind-%05d.jpg".format(i)

    private fun names(kind: String): Set<String> =
        buildSet {
            checkNotNull(
                resolver.query(
                    images,
                    arrayOf(MediaStore.Images.Media.DISPLAY_NAME),
                    "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ? AND ${MediaStore.Images.Media.DISPLAY_NAME} LIKE ?",
                    arrayOf("$FOLDER%", "$kind-%"),
                    null,
                ),
            ).use { while (it.moveToNext()) add(it.getString(0)) }
        }

    private fun insert(
        name: String,
        album: String,
        takenAt: OffsetDateTime,
        jpeg: ByteArray,
    ) {
        val values =
            ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, "$FOLDER$album/")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        val uri = checkNotNull(resolver.insert(images, values))
        val date = takenAt.format(EXIF_DATE).toByteArray()
        checkNotNull(resolver.openOutputStream(uri)).use { out ->
            val at = jpeg.indexOf(PLACEHOLDER)
            out.write(jpeg, 0, at)
            out.write(date)
            out.write(jpeg, at + date.size, jpeg.size - at - date.size)
        }
        resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
    }

    /** 찍은 때의 자리에 [PLACEHOLDER] 가 든 JPEG. MediaStore 는 시간대가 없는 때를 버린다. */
    private fun drawn(
        kind: Int,
        width: Int,
        height: Int,
    ): ByteArray {
        val random = Random(kind)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        fun color(alpha: Int = 255) =
            Color
                .HSVToColor(
                    alpha,
                    floatArrayOf((kind * 45f + random.nextInt(60)) % 360, 0.3f + random.nextFloat() / 2, 0.4f + random.nextFloat() / 2),
                )
        paint.shader = LinearGradient(0f, 0f, 0f, height.toFloat(), color(), color(), Shader.TileMode.CLAMP)
        canvas.drawPaint(paint)
        paint.shader = null
        repeat(1_500) {
            paint.color = color(alpha = 120)
            canvas.drawCircle(random.nextFloat() * width, random.nextFloat() * height, random.nextFloat() * width / 40, paint)
        }
        val file = File.createTempFile("drawn", ".jpg", InstrumentationRegistry.getInstrumentation().context.cacheDir)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        bitmap.recycle()
        ExifInterface(file.path).run {
            setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, PLACEHOLDER)
            setAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL, "+00:00")
            saveAttributes()
        }
        return file.readBytes().also { file.delete() }
    }

    private fun ByteArray.indexOf(text: String): Int {
        val wanted = text.toByteArray()
        return (0..size - wanted.size).first { at -> wanted.indices.all { this[at + it] == wanted[it] } }
    }
}
