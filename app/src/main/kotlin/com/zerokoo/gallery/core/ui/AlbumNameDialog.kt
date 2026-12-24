package com.zerokoo.gallery.core.ui

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.zerokoo.gallery.R

/** 앨범의 이름을 묻는다. [onConfirm] 은 앞뒤의 빈칸을 빼고 줄바꿈을 빈칸으로 바꾼 이름을 받고, 빈 이름으로는 부르지 않는다. */
@Composable
fun AlbumNameDialog(title: String, confirm: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit, name: String = "") {
    val typed = rememberTextFieldState(name, initialSelection = TextRange(0, name.length))
    // 한 줄 글 칸도 붙여넣은 줄바꿈은 그대로 지닌다.
    val trimmed = typed.text.toString().replace('\n', ' ').trim()
    val submit = { if (trimmed.isNotEmpty()) onConfirm(trimmed) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            OutlinedTextField(
                state = typed,
                label = { Text(stringResource(R.string.album_name)) },
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                onKeyboardAction = { submit() },
                modifier = Modifier.focusRequester(focus),
            )
        },
        confirmButton = { TextButton(submit, enabled = trimmed.isNotEmpty()) { Text(confirm) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
