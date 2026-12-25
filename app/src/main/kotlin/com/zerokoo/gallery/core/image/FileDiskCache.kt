package com.zerokoo.gallery.core.image

import coil3.disk.DiskCache
import okio.ByteString.Companion.encodeUtf8
import okio.FileSystem
import okio.Path
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * 목록 없이 파일의 이름으로 찾고, 고친 때가 오래된 것부터 지운다.
 * Coil 의 것은 앱을 켤 때마다 목록 파일을 읽으며 썸네일마다 객체를 수십 개 만든다. 100MB 가 차면 자바 힙에 십몇 MB 가 쌓인다.
 */
class FileDiskCache(
    override val directory: Path,
    override val maxSize: Long,
    override val fileSystem: FileSystem = FileSystem.SYSTEM,
) : DiskCache {
    private val drafts = ConcurrentHashMap<Path, Draft>()
    private val draftNumber = AtomicInteger()

    /** 처음 쓸 때 센다. 읽기만 하는 동안에는 폴더를 훑지 않는다. */
    private var counted: Long? = null

    override val size: Long
        @Synchronized get() = counted ?: files().sumOf { it.length() }.also { counted = it }

    /** 고친 때를 마지막으로 본 때로 쓴다. 파일이 없으면 고치지 못한다. */
    override fun openSnapshot(key: String): DiskCache.Snapshot? {
        val file = fileOf(key)
        return if (file.toFile().setLastModified(System.currentTimeMillis())) Saved(key, file) else null
    }

    override fun openEditor(key: String): DiskCache.Editor? {
        fileSystem.createDirectories(directory)
        val file = fileOf(key)
        val draft = Draft(key, file)
        return if (drafts.putIfAbsent(file, draft) == null) draft else null
    }

    @Synchronized
    override fun remove(key: String): Boolean {
        val file = fileOf(key).toFile()
        val length = file.length()
        return file.delete().also { if (it) counted = counted?.minus(length) }
    }

    /** 쓰던 것도 버린다. 비운 뒤에 옛 사진이 남지 않는다. */
    @Synchronized
    override fun clear() {
        drafts.clear()
        files().forEach { it.delete() }
        counted = null
    }

    override fun shutdown() = Unit

    @Synchronized
    private fun commit(draft: Draft) {
        val file = draft.file
        if (!drafts.remove(file, draft)) return fileSystem.delete(draft.data)
        val grown = draft.data.toFile().length() - file.toFile().length()
        fileSystem.atomicMove(draft.data, file)
        counted = counted?.plus(grown)
        if (size > maxSize) trim()
    }

    private fun trim() {
        val oldestFirst = files().map { Triple(it, it.lastModified(), it.length()) }.sortedBy { (_, seen, _) -> seen }
        var left = oldestFirst.sumOf { (_, _, length) -> length }
        for ((file, _, length) in oldestFirst) {
            if (left <= maxSize * KEPT_WHEN_TRIMMED) break
            if (file.delete()) left -= length
        }
        counted = left
    }

    private fun fileOf(key: String) = directory / key.encodeUtf8().sha256().hex()

    private fun files() = directory.toFile().listFiles().orEmpty()

    private inner class Saved(
        private val key: String,
        override val data: Path,
    ) : DiskCache.Snapshot {
        override val metadata: Path get() = noMetadata()

        override fun close() = Unit

        override fun closeAndOpenEditor() = openEditor(key)
    }

    private inner class Draft(
        private val key: String,
        val file: Path,
    ) : DiskCache.Editor {
        override val metadata: Path get() = noMetadata()

        /** 비운 뒤에 다른 이가 같은 것을 새로 쓰고 있을 수 있어 이름을 나눈다. */
        override val data = directory / "${file.name}.${draftNumber.incrementAndGet()}.tmp"

        override fun commit() = commit(this)

        override fun commitAndOpenSnapshot(): DiskCache.Snapshot? {
            commit()
            return openSnapshot(key)
        }

        override fun abort() {
            drafts.remove(file, this)
            fileSystem.delete(data)
        }
    }

    private companion object {
        /** 쓸 때마다 폴더를 훑지 않게 조금 더 지운다. */
        const val KEPT_WHEN_TRIMMED = 0.9

        fun noMetadata(): Nothing = throw UnsupportedOperationException("썸네일에는 메타데이터가 없다")
    }
}
