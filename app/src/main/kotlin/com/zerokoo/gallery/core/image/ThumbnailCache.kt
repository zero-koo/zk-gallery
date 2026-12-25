package com.zerokoo.gallery.core.image

import android.graphics.Bitmap
import coil3.disk.DiskCache
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/** 썸네일을 두는 디스크. 쓰지 못해도 던지지 않는다. 없으면 다시 만들면 된다. */
class ThumbnailCache(
    private val disk: DiskCache,
) {
    private val told = AtomicBoolean()
    private val writing = ConcurrentHashMap.newKeySet<String>()
    private val failures = Channel<Unit>(Channel.CONFLATED)

    /** 디스크에 쓰지 못한 것을 앱이 떠 있는 동안 한 번만 알린다. */
    val writeFailure: Flow<Unit> = failures.receiveAsFlow()

    val fileSystem get() = disk.fileSystem

    fun open(key: String): DiskCache.Snapshot? =
        try {
            disk.openSnapshot(key)
        } catch (_: IOException) {
            null
        }

    fun write(
        key: String,
        bitmap: Bitmap,
    ) {
        if (!writing.add(key)) return
        var editor: DiskCache.Editor? = null
        try {
            editor = disk.openEditor(key)
            if (editor == null) {
                // Coil 은 읽고 있는 것을 고치려 할 때와, 자기 목록 파일에 쓰지 못할 때 모두 null 을 준다.
                open(key)?.close() ?: throw IOException("목록 파일에 쓰지 못했다")
                return
            }
            fileSystem.write(editor.data) {
                if (!bitmap.compress(formatOf(bitmap), QUALITY, outputStream())) throw IOException("압축하지 못했다")
            }
            editor.commit()
        } catch (_: IOException) {
            runCatching { editor?.abort() }
            if (told.compareAndSet(false, true)) failures.trySend(Unit)
        } finally {
            writing.remove(key)
        }
    }

    private fun formatOf(bitmap: Bitmap) = if (bitmap.hasAlpha()) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.JPEG

    private companion object {
        const val QUALITY = 85
    }
}
