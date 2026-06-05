package com.zerokoo.gallery.data.mediastore

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.zerokoo.gallery.data.model.Photo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AndroidMediaStorePhotoSource(
    private val context: Context,
) : MediaStorePhotoSource {

    private val resolver: ContentResolver get() = context.contentResolver
    private val imagesUri: Uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI

    override suspend fun currentGeneration(): Long = withContext(Dispatchers.IO) {
        try {
            MediaStore.getGeneration(context, MediaStore.VOLUME_EXTERNAL)
        } catch (e: Throwable) {
            // Robolectric or older OEM may not implement; treat as monotonically increasing
            // (fallback: SystemClock-based) — return 0 so the indexer's fast-skip simply never matches.
            0L
        }
    }

    override suspend fun queryRowsForSync(): List<MediaStoreSyncRow> = withContext(Dispatchers.IO) {
        val selection = "${MediaStore.Images.Media.IS_TRASHED} = 0"
        val args = Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
            putStringArray(
                MediaStoreColumns.ARG_SORT_COLUMNS,
                arrayOf(MediaStore.Images.Media.DATE_TAKEN, MediaStore.Images.Media.DATE_MODIFIED),
            )
            putInt(MediaStoreColumns.ARG_SORT_DIRECTION, ContentResolver.QUERY_SORT_DIRECTION_DESCENDING)
        }
        resolver.query(imagesUri, MediaStoreColumns.SYNC, args, /* signal = */ null).useToList { c ->
            val idIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val takenIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
            val modIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
            val bucketIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_ID)
            MediaStoreSyncRow(
                mediaStoreId = c.getLong(idIdx),
                dateTakenUtc = if (c.isNull(takenIdx)) null else c.getLong(takenIdx),
                // DATE_MODIFIED is in seconds in MediaStore; normalize to millis everywhere.
                dateModifiedUtc = c.getLong(modIdx) * 1000L,
                bucketId = if (c.isNull(bucketIdx)) null else c.getLong(bucketIdx),
            )
        }
    }

    override suspend fun getById(id: Long): Photo? = withContext(Dispatchers.IO) {
        val args = Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, "${MediaStore.Images.Media._ID} = ?")
            putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, arrayOf(id.toString()))
        }
        resolver.query(imagesUri, MediaStoreColumns.FULL, args, null).useToList { c -> cursorToPhoto(c) }.firstOrNull()
    }

    override suspend fun queryTrashedIds(): List<Long> = withContext(Dispatchers.IO) {
        val args = Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, "${MediaStore.Images.Media.IS_TRASHED} = 1")
        }
        resolver.query(imagesUri, arrayOf(MediaStore.Images.Media._ID), args, null).useToList { c ->
            c.getLong(c.getColumnIndexOrThrow(MediaStore.Images.Media._ID))
        }
    }

    override fun pagingSource(): PagingSource<Int, Photo> =
        MediaStorePagingSource(
            resolver, imagesUri,
            baseSelection = "${MediaStore.Images.Media.IS_TRASHED} = 0",
            selectionArgs = emptyArray(),
        )

    override fun pagingSourceForBucket(bucketId: Long): PagingSource<Int, Photo> =
        MediaStorePagingSource(
            resolver, imagesUri,
            baseSelection = "${MediaStore.Images.Media.IS_TRASHED} = 0 AND ${MediaStore.Images.Media.BUCKET_ID} = ?",
            selectionArgs = arrayOf(bucketId.toString()),
        )

    override fun pagingSourceTrashed(): PagingSource<Int, Photo> =
        MediaStorePagingSource(
            resolver, imagesUri,
            baseSelection = "${MediaStore.Images.Media.IS_TRASHED} = 1",
            selectionArgs = emptyArray(),
        )

    // --- helpers ---

    private inline fun <T> Cursor?.useToList(parse: (Cursor) -> T): List<T> {
        if (this == null) return emptyList()
        return use { c ->
            buildList {
                while (c.moveToNext()) add(parse(c))
            }
        }
    }

    private fun cursorToPhoto(c: Cursor): Photo {
        val id = c.getLong(c.getColumnIndexOrThrow(MediaStore.Images.Media._ID))
        val takenIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
        val modIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
        val bucketIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_ID)
        val bucketNameIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
        val dnIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
        val mimeIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.MIME_TYPE)
        val widthIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
        val heightIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
        val sizeIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
        val orientIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.ORIENTATION)
        val trashIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.IS_TRASHED)
        val expIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_EXPIRES)
        return Photo(
            mediaStoreId = id,
            contentUri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id),
            displayName = if (c.isNull(dnIdx)) null else c.getString(dnIdx),
            dateTakenUtc = if (c.isNull(takenIdx)) null else c.getLong(takenIdx),
            dateModifiedUtc = c.getLong(modIdx) * 1000L,
            bucketId = if (c.isNull(bucketIdx)) null else c.getLong(bucketIdx),
            bucketDisplayName = if (c.isNull(bucketNameIdx)) null else c.getString(bucketNameIdx),
            width = if (c.isNull(widthIdx)) null else c.getInt(widthIdx),
            height = if (c.isNull(heightIdx)) null else c.getInt(heightIdx),
            mimeType = if (c.isNull(mimeIdx)) null else c.getString(mimeIdx),
            sizeBytes = if (c.isNull(sizeIdx)) null else c.getLong(sizeIdx),
            orientationDegrees = if (c.isNull(orientIdx)) 0 else c.getInt(orientIdx),
            isTrashed = c.getInt(trashIdx) != 0,
            expiresUtc = if (c.isNull(expIdx)) null else c.getLong(expIdx) * 1000L,
        )
    }

    private inner class MediaStorePagingSource(
        private val resolver: ContentResolver,
        private val uri: Uri,
        private val baseSelection: String,
        private val selectionArgs: Array<String>,
    ) : PagingSource<Int, Photo>() {

        override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Photo> = withContext(Dispatchers.IO) {
            val offset = params.key ?: 0
            val limit = params.loadSize
            val args = Bundle().apply {
                putString(ContentResolver.QUERY_ARG_SQL_SELECTION, baseSelection)
                putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, selectionArgs)
                putStringArray(
                    MediaStoreColumns.ARG_SORT_COLUMNS,
                    arrayOf(
                        MediaStore.Images.Media.DATE_TAKEN,
                        MediaStore.Images.Media.DATE_MODIFIED,
                        MediaStore.Images.Media._ID,
                    ),
                )
                putInt(MediaStoreColumns.ARG_SORT_DIRECTION, ContentResolver.QUERY_SORT_DIRECTION_DESCENDING)
                putInt(MediaStoreColumns.ARG_LIMIT, limit)
                putInt(MediaStoreColumns.ARG_OFFSET, offset)
            }
            val items = resolver.query(uri, MediaStoreColumns.FULL, args, null).useToList { c -> cursorToPhoto(c) }
            LoadResult.Page(
                data = items,
                prevKey = if (offset == 0) null else (offset - limit).coerceAtLeast(0),
                nextKey = if (items.size < limit) null else offset + limit,
            )
        }

        override fun getRefreshKey(state: PagingState<Int, Photo>): Int? =
            state.anchorPosition?.let { anchor ->
                state.closestPageToPosition(anchor)?.prevKey?.plus(state.config.pageSize)
                    ?: state.closestPageToPosition(anchor)?.nextKey?.minus(state.config.pageSize)
            }
    }
}
