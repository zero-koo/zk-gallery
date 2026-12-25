package com.zerokoo.gallery.tuning

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.ui.glass.Glass
import com.zerokoo.gallery.core.ui.glass.GlassStyle
import com.zerokoo.gallery.core.ui.glass.backdropSource
import com.zerokoo.gallery.core.ui.glass.rememberBackdrop

/** 메뉴, 둥근 단추, 이름표, 빠른 넘기기, 물방울을 시안의 크기와 자리로 [behind] 위에 띄운다. */
@Composable
fun GlassSamples(style: GlassStyle, hasGlass: Boolean, behind: @Composable () -> Unit) {
    val backdrop = rememberBackdrop()
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.backdropSource(backdrop)) { behind() }
        if (!hasGlass) return@Box
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            Glass(backdrop, 32.dp, Modifier.align(Alignment.BottomStart).padding(start = 20.dp, bottom = 20.dp).height(64.dp), style) {
                Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Labeled(R.drawable.ic_photos_selected, R.string.photos)
                    Labeled(R.drawable.ic_calendar, R.string.calendar)
                    Labeled(R.drawable.ic_albums, R.string.albums)
                }
            }
            Glass(backdrop, 32.dp, Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 20.dp).size(64.dp), style) {
                Icon(painterResource(R.drawable.ic_more), null)
            }
            Glass(backdrop, 21.dp, Modifier.align(Alignment.CenterStart).padding(start = 20.dp).height(42.dp), style) {
                Text(stringResource(R.string.favorites), Modifier.padding(horizontal = 17.dp), fontWeight = FontWeight.Bold)
            }
            Glass(backdrop, 19.dp, Modifier.align(Alignment.CenterEnd).padding(end = 6.dp).size(38.dp, 58.dp), style) {
                Icon(painterResource(R.drawable.ic_fast_scroll), null)
            }
            // 오늘을 감싸는 물방울. 흐리지 않고 휘기만 한다.
            Glass(
                backdrop, 30.dp, Modifier.align(Alignment.Center).offset(y = (-110).dp).size(74.dp, 78.dp),
                style.copy(blur = 0.dp, refraction = 22.dp, tint = style.tint.copy(alpha = 0.04f), darkest = 0f, brightest = 1f),
            ) {}
        }
    }
}

@Composable
private fun Labeled(@DrawableRes icon: Int, @StringRes label: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Icon(painterResource(icon), null)
        Text(stringResource(label), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
    }
}
