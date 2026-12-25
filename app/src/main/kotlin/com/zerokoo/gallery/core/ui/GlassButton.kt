package com.zerokoo.gallery.core.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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

/** 화면의 위에 뜨는 둥근 단추. */
val GlassButtonSize = 52.dp
private val TextButtonHeight = 48.dp

/** 사진 위에 뜨는 알약 모양의 유리 단추. [backdrop] 은 뒤의 사진을 담은 것이다. */
@Composable
fun GlassTextButton(
    backdrop: Backdrop,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Glass(backdrop, TextButtonHeight / 2, modifier) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            modifier =
                Modifier
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onClick)
                    .height(TextButtonHeight)
                    .wrapContentHeight()
                    .padding(horizontal = 20.dp),
        )
    }
}

/** [backdrop] 위에 뜨는 둥근 유리 단추. */
@Composable
fun GlassButton(
    backdrop: Backdrop,
    @DrawableRes icon: Int,
    name: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = GlassButtonSize,
) = Glass(backdrop, size / 2, modifier) {
    Box(Modifier.size(size).clip(CircleShape).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), name)
    }
}
