package com.zerokoo.gallery.data.repository

import android.content.ContentResolver
import android.content.ContentUris
import android.content.IntentSender
import android.net.Uri
import android.provider.MediaStore

/**
 * Wraps MediaStore's IntentSender-returning APIs for trash/delete operations.
 * The UI launches the returned IntentSender via ActivityResultContracts.StartIntentSenderForResult.
 *
 * Not unit-testable — requires a real device's MediaStore. Instrumented tests live in
 * AndroidPhotoMutationsTest.
 */
class AndroidPhotoMutations(
    private val resolver: ContentResolver,
) {
    private fun urisFor(ids: List<Long>): List<Uri> =
        ids.map { ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, it) }

    fun buildTrashRequest(ids: List<Long>): IntentSender =
        MediaStore.createTrashRequest(resolver, urisFor(ids), /* value = */ true).intentSender

    fun buildRestoreRequest(ids: List<Long>): IntentSender =
        MediaStore.createTrashRequest(resolver, urisFor(ids), /* value = */ false).intentSender

    fun buildDeletePermanentlyRequest(ids: List<Long>): IntentSender =
        MediaStore.createDeleteRequest(resolver, urisFor(ids)).intentSender
}
