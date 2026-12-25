package com.zerokoo.gallery.core.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.zerokoo.gallery.R

/** 사진을 넣을 내 앨범을 고르는 판. 넣었으면 알릴 글을 [onClose] 에 주고, 그만두었으면 null 을 준다. */
typealias AlbumPicker = @Composable (photoIds: Set<Long>, onClose: (added: String?) -> Unit) -> Unit

/** 사진을 지우는 것이 아님을 알리고 묻는다. */
@Composable
fun RemoveFromAlbumDialog(
    count: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(pluralStringResource(R.plurals.remove_from_album_question, count, count), style = MaterialTheme.typography.titleLarge)
        },
        text = { Text(stringResource(R.string.remove_keeps_photos)) },
        confirmButton = {
            TextButton({
                onDismiss()
                onConfirm()
            }) { Text(stringResource(R.string.remove)) }
        },
        dismissButton = { CancelButton(onDismiss) },
    )
}
