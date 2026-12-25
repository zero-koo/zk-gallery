package com.zerokoo.gallery.core.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zerokoo.gallery.core.ui.glass.Backdrop
import com.zerokoo.gallery.core.ui.glass.Glass
import com.zerokoo.gallery.core.ui.glass.backdropSource
import com.zerokoo.gallery.core.ui.glass.rememberBackdrop

private val Size = 52.dp

/** 화면의 제목 옆에 뜨는 둥근 유리 단추. 뒤에는 화면의 바탕이 비친다. 그 바탕이 단추 밖으로 보이지 않게 둥글게 자른다. */
@Composable
fun GlassButton(
    @DrawableRes icon: Int,
    name: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val backdrop = rememberBackdrop()
    Box(modifier.size(Size)) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .backdropSource(backdrop)
                .background(MaterialTheme.colorScheme.surface),
        )
        Glass(backdrop, Size / 2) {
            GlassButtonIcon(icon, name, Size, onClick)
        }
    }
}

/** [backdrop] 위에 뜨는 둥근 유리 단추. */
@Composable
fun GlassButton(
    backdrop: Backdrop,
    @DrawableRes icon: Int,
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = Size,
    onClick: () -> Unit,
) = Glass(backdrop, size / 2, modifier) { GlassButtonIcon(icon, name, size, onClick) }

@Composable
private fun GlassButtonIcon(
    @DrawableRes icon: Int,
    name: String,
    size: Dp,
    onClick: () -> Unit,
) = Box(Modifier.size(size).clip(CircleShape).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
    Icon(painterResource(icon), name)
}
