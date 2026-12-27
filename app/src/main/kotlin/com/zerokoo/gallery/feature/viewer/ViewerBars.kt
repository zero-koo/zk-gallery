package com.zerokoo.gallery.feature.viewer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.ui.DateShape
import com.zerokoo.gallery.core.ui.FittingText
import com.zerokoo.gallery.core.ui.GlassButton
import com.zerokoo.gallery.core.ui.MoreMenu
import com.zerokoo.gallery.core.ui.glass.Backdrop
import com.zerokoo.gallery.core.ui.glass.Glass
import com.zerokoo.gallery.core.ui.rememberDateNames
import com.zerokoo.gallery.core.ui.rememberTimeNames
import com.zerokoo.gallery.core.ui.titled
import com.zerokoo.gallery.data.model.GridPhoto
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private val TopHeight = 52.dp

/** 위에 뜨는 뒤로, 날짜와 시각, 정보. [photo] 가 없어진 사진이면 null 이고 뒤로만 있다. */
@Composable
fun ViewerTopBar(
    backdrop: Backdrop,
    photo: GridPhoto?,
    zone: ZoneId,
    today: LocalDate,
    onBack: () -> Unit,
    onInfo: (photoId: Long) -> Unit,
    onRemoveFromAlbum: ((photoId: Long) -> Unit)?,
    modifier: Modifier = Modifier,
) = Row(modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    GlassButton(backdrop, R.drawable.ic_back, stringResource(R.string.back), onClick = onBack)
    if (photo != null) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) { TakenAt(backdrop, photo.dateTakenUtc, zone, today) }
        if (onRemoveFromAlbum == null) {
            GlassButton(backdrop, R.drawable.ic_about, stringResource(R.string.info), onClick = { onInfo(photo.mediaStoreId) })
        } else {
            // 내 앨범에서는 할 일이 하나 더 있다. 단추를 늘리면 가운데의 날짜가 좁아져 펼침 목록에 둔다.
            MoreMenu(backdrop, R.string.more_actions) {
                Item(R.string.info, { onInfo(photo.mediaStoreId) })
                Item(R.string.remove_from_album, { onRemoveFromAlbum(photo.mediaStoreId) })
            }
        }
    }
}

/** 올해가 아니면 요일 대신 해를 적는다. */
@Composable
private fun TakenAt(
    backdrop: Backdrop,
    takenUtc: Long?,
    zone: ZoneId,
    today: LocalDate,
) {
    val days = rememberDateNames(DateShape.Day)
    val dates = rememberDateNames()
    val times = rememberTimeNames()
    val taken = takenUtc?.let { Instant.ofEpochMilli(it).atZone(zone) }
    Glass(backdrop, TopHeight / 2) {
        Column(
            Modifier.heightIn(min = TopHeight).padding(horizontal = 20.dp, vertical = 4.dp).semantics(mergeDescendants = true) {},
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            val names = if (taken?.year == today.year) days else dates
            FittingText(taken?.titled(names) ?: stringResource(R.string.date_unknown), MaterialTheme.typography.titleMedium)
            if (taken != null) {
                FittingText(taken.format(times), MaterialTheme.typography.labelMedium)
            }
        }
    }
}
