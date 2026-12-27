package com.zerokoo.gallery.core.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.zerokoo.gallery.R

/** 이보다 낮은 창에서는 키보드가 제목과 글 칸, 단추를 쌓은 창을 가린다. */
private val StackedFrom = 600.dp

/** 적은 이름을 쓸 수 있는지. [note] 는 글 칸 아래에 적을 까닭이고, [confirm] 이 있으면 단추의 글을 대신한다. */
class NameVerdict(
    val isUsable: Boolean,
    val note: String? = null,
    val confirm: String? = null,
)

@Composable
fun AlbumNameDialog(
    title: String,
    confirm: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    name: String = "",
) = NameDialog(title, label = stringResource(R.string.album_name), confirm, onConfirm, onDismiss, name)

/** 앨범이나 태그의 이름을 묻는다. [judge] 와 [onConfirm] 은 앞뒤의 빈칸을 빼고 줄바꿈을 빈칸으로 바꾼 이름을 받는다. 쓸 수 없는 이름으로는 [onConfirm] 을 부르지 않는다. */
@Suppress("ModifierMissing") // 따로 뜨는 창이라 부르는 곳이 자리를 정하지 않는다.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NameDialog(
    title: String,
    label: String,
    confirm: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    name: String = "",
    judge: (String) -> NameVerdict = { NameVerdict(isUsable = it.isNotEmpty()) },
) {
    val typed = rememberTextFieldState(name, initialSelection = TextRange(0, name.length))
    // 한 줄 글 칸도 붙여넣은 줄바꿈은 그대로 지닌다.
    val trimmed =
        typed.text
            .toString()
            .replace('\n', ' ')
            .trim()
    val verdict = judge(trimmed)
    val submit = { if (verdict.isUsable) onConfirm(trimmed) }
    val confirmText = verdict.confirm ?: confirm

    if (LocalWindowInfo.current.containerDpSize.height >= StackedFrom) {
        AlertDialog(
            onDismissRequest = onDismiss,
            modifier = Modifier.showTagsToOtherApps(),
            title = { Text(title, style = MaterialTheme.typography.titleLarge) },
            text = { NameField(typed, label, verdict, submit, Modifier.testTag("album-name")) },
            confirmButton = {
                TextButton(submit, Modifier.testTag("album-name-confirm"), enabled = verdict.isUsable) { Text(confirmText) }
            },
            dismissButton = { CancelButton(onDismiss) },
        )
    } else {
        BasicAlertDialog(onDismiss) {
            Surface(shape = AlertDialogDefaults.shape, color = AlertDialogDefaults.containerColor) {
                NameField(
                    typed,
                    label = title,
                    verdict,
                    onDone = submit,
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    leadingIcon = { IconButton(onDismiss) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.cancel)) } },
                    trailingIcon = {
                        IconButton(submit, enabled = verdict.isUsable) { Icon(painterResource(R.drawable.ic_check), confirmText) }
                    },
                )
            }
        }
    }
}

@Composable
private fun NameField(
    typed: TextFieldState,
    label: String,
    verdict: NameVerdict,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
) {
    val focus = remember { FocusRequester() }
    // 접고 펴서 창이 새로 만들어지면 처음에는 초점을 받지 못한다.
    val canFocus = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(canFocus) { if (canFocus) focus.requestFocus() }
    OutlinedTextField(
        state = typed,
        label = { Text(label) },
        supportingText = verdict.note?.let { { Text(it) } },
        isError = verdict.note != null && !verdict.isUsable,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        shape = MaterialTheme.shapes.medium,
        colors = quietFieldColors(),
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        onKeyboardAction = { onDone() },
        modifier = modifier.focusRequester(focus),
    )
}

/** 쓰는 글 칸도 파랗게 하지 않는다. */
@Composable
fun quietFieldColors(): TextFieldColors =
    OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MaterialTheme.colorScheme.onSurface,
        focusedLabelColor = MaterialTheme.colorScheme.onSurface,
        cursorColor = MaterialTheme.colorScheme.onSurface,
    )
