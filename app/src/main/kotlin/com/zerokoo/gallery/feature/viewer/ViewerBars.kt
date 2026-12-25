package com.zerokoo.gallery.feature.viewer

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.common.ScreenWidth
import com.zerokoo.gallery.core.ui.GlassButton
import com.zerokoo.gallery.core.ui.currentScreenWidth
import com.zerokoo.gallery.core.ui.glass.Backdrop
import com.zerokoo.gallery.core.ui.glass.Glass
import com.zerokoo.gallery.core.ui.rememberDateNames
import com.zerokoo.gallery.core.ui.rememberDayNames
import com.zerokoo.gallery.data.model.GridPhoto
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val TopHeight = 52.dp
private val BottomHeight = 64.dp
private val IconGap = 7.dp
private val IconSize = 24.dp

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
            GlassButton(backdrop, R.drawable.ic_about, stringResource(R.string.info)) { onInfo(photo.mediaStoreId) }
        } else {
            MoreActions(backdrop, onInfo = { onInfo(photo.mediaStoreId) }, onRemove = { onRemoveFromAlbum(photo.mediaStoreId) })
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
    val days = rememberDayNames()
    val dates = rememberDateNames()
    val locale = LocalConfiguration.current.locales[0]
    val taken = takenUtc?.let { Instant.ofEpochMilli(it).atZone(zone) }
    Glass(backdrop, TopHeight / 2) {
        Column(
            Modifier.heightIn(min = TopHeight).padding(horizontal = 20.dp, vertical = 4.dp).semantics(mergeDescendants = true) {},
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            val names = if (taken?.year == today.year) days else dates
            FittingText(taken?.format(names) ?: stringResource(R.string.date_unknown), MaterialTheme.typography.titleMedium)
            if (taken != null) {
                val times = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)
                FittingText(taken.format(times), MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/** 내 앨범에서는 할 일이 하나 더 있다. 단추를 늘리면 가운데의 날짜가 좁아져, 정보와 함께 펼침 목록에 둔다. */
@Composable
private fun MoreActions(
    backdrop: Backdrop,
    onInfo: () -> Unit,
    onRemove: () -> Unit,
) = Box {
    var open by rememberSaveable { mutableStateOf(false) }

    @Composable
    fun Item(
        @StringRes label: Int,
        onClick: () -> Unit,
    ) = DropdownMenuItem(
        { Text(stringResource(label)) },
        onClick = {
            open = false
            onClick()
        },
    )
    GlassButton(backdrop, R.drawable.ic_more, stringResource(R.string.more_actions)) { open = true }
    DropdownMenu(open, onDismissRequest = { open = false }) {
        Item(R.string.info, onInfo)
        Item(R.string.remove_from_album, onRemove)
    }
}

/**
 * 아래에 뜨는 공유, 즐겨찾기와 앨범, 휴지통. 좁은 화면에서는 양 끝으로 벌리고 넓은 화면에서는 가운데로 모은다.
 * 아이콘 옆에 이름이 들어가지 않으면 메뉴처럼 아이콘 아래에 둔다.
 */
@Composable
fun ViewerBottomBar(
    backdrop: Backdrop,
    isFavorite: Boolean,
    onShare: () -> Unit,
    onSetFavorite: (Boolean) -> Unit,
    onAddToAlbum: () -> Unit,
    onTrash: () -> Unit,
    modifier: Modifier = Modifier,
) = BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    val isWide = currentScreenWidth() == ScreenWidth.Wide
    val side = if (maxWidth < 360.dp) 12.dp else 20.dp
    val favorite = stringResource(R.string.favorites)
    val album = stringResource(R.string.album)
    val room = maxWidth - side * 2 - BottomHeight * 2 - 16.dp
    val beside = widthOf(favorite, album) + (IconSize + IconGap + 36.dp) * 2 + 12.dp <= room
    Row(
        modifier = if (isWide) Modifier else Modifier.fillMaxWidth().padding(horizontal = side),
        horizontalArrangement = if (isWide) Arrangement.spacedBy(16.dp) else Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassButton(backdrop, R.drawable.ic_share, stringResource(R.string.share), size = BottomHeight, onClick = onShare)
        val height = if (beside) BottomHeight else 48.dp + with(LocalDensity.current) { 16.sp.toDp() }
        Glass(backdrop, height / 2) {
            Row(Modifier.padding(6.dp)) {
                val each =
                    Modifier
                        .heightIn(min = height - 12.dp)
                        .then(if (beside) Modifier else Modifier.width(minOf((room - 12.dp) / 2, 96.dp)))
                        .clip(CircleShape)
                Action(
                    if (isFavorite) R.drawable.ic_favorites_selected else R.drawable.ic_favorites,
                    favorite,
                    beside,
                    each.toggleable(isFavorite, role = Role.Checkbox, onValueChange = onSetFavorite),
                    lit = if (isFavorite) MaterialTheme.colorScheme.tertiaryFixedDim else null,
                )
                val addToAlbum = stringResource(R.string.add_to_album)
                Action(
                    R.drawable.ic_add_to_album,
                    album,
                    beside,
                    each.clickable(role = Role.Button, onClick = onAddToAlbum).semantics { contentDescription = addToAlbum },
                )
            }
        }
        GlassButton(backdrop, R.drawable.ic_trash, stringResource(R.string.move_to_trash), size = BottomHeight, onClick = onTrash)
    }
}

@Composable
private fun widthOf(vararg labels: String): Dp {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.titleMedium
    return with(LocalDensity.current) { labels.sumOf { measurer.measure(it, style, maxLines = 1).size.width }.toDp() }
}

/** [lit] 은 켠 아이콘의 색이다. */
@Composable
private fun Action(
    @DrawableRes icon: Int,
    label: String,
    beside: Boolean,
    modifier: Modifier = Modifier,
    lit: Color? = null,
) = if (beside) {
    Row(modifier.padding(horizontal = 18.dp), Arrangement.spacedBy(IconGap), Alignment.CenterVertically) {
        ActionIcon(icon, lit)
        Text(label, style = MaterialTheme.typography.titleMedium, maxLines = 1)
    }
} else {
    Column(modifier.padding(horizontal = 6.dp), Arrangement.spacedBy(1.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        ActionIcon(icon, lit)
        FittingText(label, MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
    }
}

/** 밝은 유리 위의 노란 별은 바탕과 비슷해 아래에 그림자를 둔다. */
@Composable
private fun ActionIcon(
    @DrawableRes icon: Int,
    lit: Color?,
) = Box {
    val painter = painterResource(icon)
    if (lit != null) Icon(painter, null, Modifier.offset(y = 1.dp), tint = Color.Black.copy(alpha = 0.3f))
    Icon(painter, null, tint = lit ?: LocalContentColor.current)
}

/** 한 줄에 들어갈 때까지 줄인다. */
@Composable
private fun FittingText(
    text: String,
    style: TextStyle,
) = Text(
    text = text,
    style = style,
    textAlign = TextAlign.Center,
    maxLines = 1,
    autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = style.fontSize),
)
