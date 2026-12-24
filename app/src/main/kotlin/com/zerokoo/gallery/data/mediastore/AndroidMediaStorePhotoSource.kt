package com.zerokoo.gallery.data.mediastore

import android.Manifest
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.OperationCanceledException
import android.provider.MediaStore
import androidx.core.content.PermissionChecker
import androidx.core.content.edit
import androidx.paging.PagingSource
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.model.Photo
import com.zerokoo.gallery.data.model.TrashedPhoto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

class AndroidMediaStorePhotoSource(
    private val context: Context,
) : MediaStorePhotoSource {

    private val resolver: ContentResolver get() = context.contentResolver
    private val imagesUri: Uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI

    override suspend fun generationToken(): String? = withContext(Dispatchers.IO) {
        if (hasFullAccess()) mediaVersion() else null
    }

    private fun mediaVersion(): String? {
        val generation = try {
            MediaStore.getGeneration(context, MediaStore.VOLUME_EXTERNAL)
        } catch (e: Throwable) {
            // Robolectric or older OEM may not implement; without a number nothing can be skipped.
            return null
        }
        // 저장소를 빼거나 꽂아도 세대 번호는 오르지 않을 수 있다.
        return "$generation ${MediaStore.getExternalVolumeNames(context).sorted()}"
    }

    /** MediaStore 는 권한이 있어도 app-op 이 막혀 있으면 다른 앱의 사진을 감춘다. 그래서 둘 다 본다. */
    private fun hasFullAccess(): Boolean {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return PermissionChecker.checkSelfPermission(context, permission) == PermissionChecker.PERMISSION_GRANTED
    }

    override suspend fun queryRowsForSync(): List<MediaStoreSyncRow>? {
        val selection = "${MediaStore.Images.Media.IS_TRASHED} = 0"
        val args = Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
            putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER, MediaStoreColumns.newestFirst(System.currentTimeMillis()))
        }
        val rows = cancellableQuery { signal ->
            resolver.query(imagesUri, MediaStoreColumns.SYNC, args, signal).readAllOrNull { c -> cursorToSyncRow(c) }
        }
        // 커서는 몇만 줄마다 질의를 다시 돌린다. 그사이 사진이 더해지면 같은 줄이 두 번 온다.
        return rows?.distinctBy { it.mediaStoreId }
    }

    private fun cursorToSyncRow(c: Cursor): MediaStoreSyncRow {
        val bucketIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_ID)
        return MediaStoreSyncRow(
            mediaStoreId = c.getLong(c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)),
            dateTakenUtc = takenOrModified(c),
            dateModifiedUtc = modifiedMillis(c),
            bucketId = if (c.isNull(bucketIdx)) null else c.getLong(bucketIdx),
        )
    }

    override suspend fun queryDeletedIds(ids: Collection<Long>): Set<Long>? = withContext(Dispatchers.IO) {
        if (!hasFullAccess()) return@withContext null
        val uris = urisOfEveryVolume()
        val deleted = ids.toMutableSet()
        for (chunk in ids.chunked(IDS_PER_QUERY)) {
            val args = Bundle().apply {
                putString(
                    ContentResolver.QUERY_ARG_SQL_SELECTION,
                    "${MediaStore.Images.Media._ID} IN (${chunk.joinToString(",")})",
                )
                putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_INCLUDE)
                putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_INCLUDE)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    putBoolean(MediaStore.QUERY_ARG_INCLUDE_RECENTLY_UNMOUNTED_VOLUMES, true)
                }
            }
            for (uri in uris) {
                val existing = try {
                    resolver.query(uri, arrayOf(MediaStore.Images.Media._ID), args, null)
                        .readAllOrNull { c -> c.getLong(c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)) }
                } catch (e: IllegalArgumentException) {
                    null // 빠진 저장소의 이름으로 물었다.
                }
                deleted -= existing?.toSet() ?: return@withContext null
            }
        }
        deleted
    }

    /**
     * API 30 은 빠진 저장소까지 한 번에 묻는 인자가 없다. 한 번이라도 본 저장소에 하나씩 묻고,
     * 하나라도 빠져 있으면 MediaStore 가 예외로 알린다.
     */
    private fun urisOfEveryVolume(): List<Uri> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) return listOf(imagesUri)
        val prefs = context.getSharedPreferences("media_volumes", Context.MODE_PRIVATE)
        val seen = prefs.getStringSet("seen", null).orEmpty() + MediaStore.getExternalVolumeNames(context)
        prefs.edit { putStringSet("seen", seen) }
        return seen.map { MediaStore.Images.Media.getContentUri(it) }
    }

    override suspend fun getById(id: Long): Photo? = withContext(Dispatchers.IO) {
        val args = Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, "${MediaStore.Images.Media._ID} = ?")
            putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, arrayOf(id.toString()))
        }
        resolver.query(imagesUri, MediaStoreColumns.FULL, args, null).useToList { c -> cursorToPhoto(c) }.firstOrNull()
    }

    override suspend fun queryTrashed(): List<TrashedPhoto>? {
        val args = Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, "${MediaStore.Images.Media.IS_TRASHED} = 1")
            putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY)
            putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER, MediaStoreColumns.newestFirst(System.currentTimeMillis()))
        }
        val trashed = cancellableQuery { signal ->
            resolver.query(imagesUri, MediaStoreColumns.TRASHED, args, signal).readAllOrNull { c ->
                TrashedPhoto(
                    GridPhoto(c.getLong(c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)), takenOrModified(c), modifiedMillis(c)),
                    expiresMillis(c),
                )
            }
        }
        return trashed?.distinctBy { it.photo.mediaStoreId }
    }

    private val livePagingSources = LivePagingSources()

    private val _revision = MutableStateFlow(0)
    override val revision: StateFlow<Int> = _revision.asStateFlow()

    override fun markChanged() {
        _revision.update { it + 1 }
        livePagingSources.invalidateAll()
    }

    override fun pagingSourceForBucket(bucketId: Long): PagingSource<Int, Photo> =
        newestFirst("${MediaStore.Images.Media.IS_TRASHED} = 0 AND ${MediaStore.Images.Media.BUCKET_ID} = $bucketId")

    private fun newestFirst(selection: String): PagingSource<Int, Photo> {
        // 쪽마다 지금이 달라지면 앞날의 사진이 쪽 사이에서 자리를 옮긴다.
        val order = MediaStoreColumns.newestFirst(System.currentTimeMillis())
        val pages = OffsetPagingSource(version = { visibleVersion(selection) }) { offset, limit ->
            val args = Bundle().apply {
                putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
                putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER, order)
                putInt(ContentResolver.QUERY_ARG_LIMIT, limit)
                putInt(ContentResolver.QUERY_ARG_OFFSET, offset)
            }
            cancellableQuery { signal ->
                resolver.query(imagesUri, MediaStoreColumns.FULL, args, signal).readAllOrNull { c -> cursorToPhoto(c) }
            }
        }
        return livePagingSources.track(pages)
    }

    /** 이어 붙여도 되는지 가리는 판. 고른 사진을 바꿔도 세대 번호는 오르지 않으므로, 전체 허용이 아니면 보이는 id 까지 견준다. */
    private suspend fun visibleVersion(selection: String): String? = withContext(Dispatchers.IO) {
        if (hasFullAccess()) return@withContext mediaVersion()
        val args = Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
        }
        val visibleIds = cancellableQuery { signal ->
            resolver.query(imagesUri, arrayOf(MediaStore.Images.Media._ID), args, signal)
                .useToList { c -> c.getLong(c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)) }
        }
        "${mediaVersion()} $visibleIds"
    }

    // --- helpers ---

    /** 부른 코루틴이 취소되면 MediaStore 에서 돌고 있는 질의도 멈춘다. */
    private suspend fun <T> cancellableQuery(query: (CancellationSignal) -> T): T = coroutineScope {
        val signal = CancellationSignal()
        val result = async(Dispatchers.IO) {
            try {
                query(signal)
            } catch (e: OperationCanceledException) {
                throw CancellationException("MediaStore query canceled", e)
            }
        }
        try {
            result.await()
        } catch (e: CancellationException) {
            signal.cancel()
            throw e
        }
    }

    private inline fun <T> Cursor?.useToList(parse: (Cursor) -> T): List<T> {
        if (this == null) return emptyList()
        return use { c ->
            buildList {
                while (c.moveToNext()) add(parse(c))
            }
        }
    }

    /** 커서가 없거나, MediaStore 의 프로세스가 도중에 죽어 줄이 모자라면 null. */
    private inline fun <T> Cursor?.readAllOrNull(parse: (Cursor) -> T): List<T>? {
        val expected = this?.count ?: return null
        return useToList(parse).takeIf { it.size == expected }
    }

    /** DATE_MODIFIED is in seconds in MediaStore; normalize to millis everywhere. */
    private fun modifiedMillis(c: Cursor): Long =
        c.getLong(c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)) * 1000L

    /** 0 은 1970년이 아니라 없는 것이다. 비어 있는 열도 getLong 은 0 으로 준다. [MediaStoreColumns.newestFirst] 와 같은 규칙이다. */
    private fun takenOrModified(c: Cursor): Long? =
        c.getLong(c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)).takeIf { it != 0L }
            ?: modifiedMillis(c).takeIf { it != 0L }

    /** DATE_EXPIRES 도 초다. */
    private fun expiresMillis(c: Cursor): Long? {
        val index = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_EXPIRES)
        return if (c.isNull(index)) null else c.getLong(index) * 1000L
    }

    private fun cursorToPhoto(c: Cursor): Photo {
        val id = c.getLong(c.getColumnIndexOrThrow(MediaStore.Images.Media._ID))
        val bucketIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_ID)
        val bucketNameIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
        val dnIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
        val mimeIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.MIME_TYPE)
        val widthIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
        val heightIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
        val sizeIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
        val orientIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.ORIENTATION)
        val trashIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.IS_TRASHED)
        return Photo(
            mediaStoreId = id,
            contentUri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id),
            displayName = if (c.isNull(dnIdx)) null else c.getString(dnIdx),
            dateTakenUtc = takenOrModified(c),
            dateModifiedUtc = modifiedMillis(c),
            bucketId = if (c.isNull(bucketIdx)) null else c.getLong(bucketIdx),
            bucketDisplayName = if (c.isNull(bucketNameIdx)) null else c.getString(bucketNameIdx),
            width = if (c.isNull(widthIdx)) null else c.getInt(widthIdx),
            height = if (c.isNull(heightIdx)) null else c.getInt(heightIdx),
            mimeType = if (c.isNull(mimeIdx)) null else c.getString(mimeIdx),
            sizeBytes = if (c.isNull(sizeIdx)) null else c.getLong(sizeIdx),
            orientationDegrees = if (c.isNull(orientIdx)) 0 else c.getInt(orientIdx),
            isTrashed = c.getInt(trashIdx) != 0,
            expiresUtc = expiresMillis(c),
        )
    }

    private companion object {
        const val IDS_PER_QUERY = 500
    }
}
