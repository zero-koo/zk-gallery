package com.zerokoo.gallery.core.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.ui.glass.Backdrop

/** 누르면 할 일의 목록이 펼쳐지는 둥근 유리 단추. 화면의 오른쪽 위에 둔다. */
@Composable
fun MoreMenu(
    backdrop: Backdrop,
    @StringRes label: Int,
    modifier: Modifier = Modifier,
    items: @Composable MoreMenuScope.() -> Unit,
) = Box(modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    GlassButton(backdrop, R.drawable.ic_more, stringResource(label), onClick = { open = true })
    DropdownMenu(open, onDismissRequest = { open = false }, shape = MaterialTheme.shapes.large) {
        MoreMenuScope { open = false }.items()
    }
}

class MoreMenuScope internal constructor(
    private val close: () -> Unit,
) {
    @Composable
    fun Item(
        @StringRes label: Int,
        onClick: () -> Unit,
        modifier: Modifier = Modifier,
    ) = DropdownMenuItem(
        text = { Text(stringResource(label), style = MaterialTheme.typography.titleMedium) },
        onClick = {
            close()
            onClick()
        },
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 20.dp),
    )
}
