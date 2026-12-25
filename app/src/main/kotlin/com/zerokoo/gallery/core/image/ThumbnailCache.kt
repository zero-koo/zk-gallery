package com.zerokoo.gallery.core.image

import android.graphics.Bitmap
import coil3.disk.DiskCache
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import okio.ByteString.Companion.encodeUtf8
import okio.ByteString.Companion.toByteString
import okio.Path
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean

/** 썸네일을 두는 디스크. 쓰지 못해도 던지지 않는다. 없으면 다시 만들면 된다. */
class ThumbnailCache(
    private val disk: DiskCache,
) {
    private val told = AtomicBoolean()
    private val failures = Channel<Unit>(Channel.CONFLATED)

    /** 디스크에 쓰지 못한 것을 앱이 떠 있는 동안 한 번만 알린다. */
    val writeFailure: Flow<Unit> = failures.receiveAsFlow()

    val fileSystem get() = disk.fileSystem

    /** 다 적히지 않은 것은 지우고 없는 것으로 친다. */
    fun open(key: String): DiskCache.Snapshot? =
        try {
            disk.openSnapshot(key)?.let { saved ->
                if (isWhole(saved.data)) return saved
                saved.close()
                disk.remove(key)
                null
            }
        } catch (_: IOException) {
            null
        }

    private fun isWhole(file: Path): Boolean =
        fileSystem.openReadOnly(file).use { saved ->
            val end = ByteArray(END.size)
            val at = saved.size() - end.size
            at > 0 && saved.read(at, end, 0, end.size) == end.size && end.toByteString() == END
        }

    fun write(
        key: String,
        bitmap: Bitmap,
    ) {
        var editor: DiskCache.Editor? = null
        try {
            // null 이면 다른 칸이 같은 것을 쓰고 있다.
            editor = disk.openEditor(key) ?: return
            fileSystem.write(editor.data) {
                if (!bitmap.compress(formatOf(bitmap), QUALITY, outputStream())) throw IOException("압축하지 못했다")
                write(END)
            }
            editor.commit()
        } catch (_: IOException) {
            runCatching { editor?.abort() }
            if (told.compareAndSet(false, true)) failures.trySend(Unit)
        }
    }

    private fun formatOf(bitmap: Bitmap) = if (bitmap.hasAlpha()) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.JPEG

    private companion object {
        const val QUALITY = 85

        /**
         * 다 쓴 파일의 끝에 붙이는 표. 그림을 푸는 쪽은 그림이 끝난 뒤의 글자를 읽지 않는다.
         * 쓴 직후에 기기가 꺼지면 이름만 남고 내용은 비거나 잘리거나 0 으로 찬다. 잘린 JPEG 는 오류 없이 풀려 반쯤 회색인 그림이 된다.
         */
        val END = "zk-whole".encodeUtf8()
    }
}
