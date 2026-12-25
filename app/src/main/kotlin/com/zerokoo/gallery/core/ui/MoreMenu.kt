package com.zerokoo.gallery.core.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.zerokoo.gallery.R

/** 막대의 끝에 두는 메뉴. [items] 는 고른 뒤에 부를 닫기를 받는다. */
@Composable
fun MoreMenu(
    @StringRes label: Int,
    modifier: Modifier = Modifier,
    items: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box(modifier) {
        IconButton({ open = true }) { Icon(painterResource(R.drawable.ic_more), stringResource(label)) }
        DropdownMenu(open, onDismissRequest = { open = false }) { items { open = false } }
    }
}
