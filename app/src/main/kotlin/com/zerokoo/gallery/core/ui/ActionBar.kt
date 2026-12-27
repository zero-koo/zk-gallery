package com.zerokoo.gallery.core.ui

import androidx.annotation.DrawableRes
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
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.common.ScreenWidth
import com.zerokoo.gallery.core.ui.glass.Backdrop
import com.zerokoo.gallery.core.ui.glass.Glass

/** 아래 단추의 높이. 이름이 아이콘 아래로 가고 글자가 크면 가운데의 알약만 더 높다. */
val ActionBarHeight = 64.dp
private val IconGap = 7.dp
private val IconSize = 24.dp
private val PillPadding = 6.dp

/** 이름과 아이콘을 함께 보이는 할 일. [description] 은 이름만으로 모자랄 때 낭독기가 읽는다. [isOn] 이 null 이면 켜고 끄는 것이 아니다. */
class PillAction(
    @param:DrawableRes val icon: Int,
    val label: String,
    val description: String? = null,
    val isOn: Boolean? = null,
    val modifier: Modifier = Modifier,
    val onClick: () -> Unit,
)

/**
 * 사진 한 장이나 고른 사진들에 하는 일. 공유, 즐겨찾기와 앨범과 태그의 알약, 휴지통이다.
 * 좁은 화면에서는 양 끝으로 벌리고 넓은 화면에서는 가운데로 모은다. 한 줄에 다 들어가지 않는 창에서는 알약이 위의 줄로 간다.
 */
@Composable
fun PhotoActionBar(
    backdrop: Backdrop,
    isFavorite: Boolean,
    onShare: () -> Unit,
    onSetFavorite: (Boolean) -> Unit,
    onAddToAlbum: () -> Unit,
    onEditTags: () -> Unit,
    onTrash: () -> Unit,
    modifier: Modifier = Modifier,
) = BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    val isWide = currentScreenWidth() == ScreenWidth.Wide
    val isTight = maxWidth < RoomyFrom
    val isStacked = maxWidth < OneRowFrom
    val side = sideOf(maxWidth)
    val button = if (isTight) 48.dp else ActionBarHeight
    val beside = if (isStacked) 0.dp else button * 2 + if (isTight) 8.dp else 16.dp
    val pill =
        @Composable {
            Pill(
                backdrop,
                listOf(
                    PillAction(
                        if (isFavorite) R.drawable.ic_favorites_selected else R.drawable.ic_favorites,
                        stringResource(R.string.favorites),
                        isOn = isFavorite,
                        onClick = { onSetFavorite(!isFavorite) },
                    ),
                    PillAction(
                        R.drawable.ic_add_to_album,
                        stringResource(R.string.album),
                        description = stringResource(R.string.add_to_album),
                        modifier = Modifier.testTag("add-to-album"),
                        onClick = onAddToAlbum,
                    ),
                    PillAction(
                        R.drawable.ic_tag,
                        stringResource(R.string.tags),
                        modifier = Modifier.testTag("edit-tags"),
                        onClick = onEditTags,
                    ),
                ),
                room = maxWidth - side * 2 - beside,
            )
        }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (isStacked) pill()
        Row(
            modifier = if (isWide) Modifier else Modifier.fillMaxWidth().padding(horizontal = side),
            horizontalArrangement = if (isWide) Arrangement.spacedBy(16.dp) else Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassButton(backdrop, R.drawable.ic_share, stringResource(R.string.share), size = button, onClick = onShare)
            if (!isStacked) pill()
            GlassButton(
                backdrop = backdrop,
                icon = R.drawable.ic_trash,
                name = stringResource(R.string.move_to_trash),
                onClick = onTrash,
                modifier = Modifier.testTag("move-to-trash"),
                size = button,
            )
        }
    }
}

/** 아래 가운데에 뜨는 알약 하나. */
@Composable
fun PillBar(
    backdrop: Backdrop,
    actions: List<PillAction>,
    modifier: Modifier = Modifier,
) = BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    Pill(backdrop, actions, room = maxWidth - sideOf(maxWidth) * 2)
}

/** 이보다 좁은 창에서는 둥근 단추를 줄여 알약 안의 단추도 48dp 가 되게 한다. */
private val RoomyFrom = 336.dp

/** 48dp 의 단추 다섯이 한 줄에 들어가는 가장 좁은 창. */
private val OneRowFrom = 276.dp

private fun sideOf(width: Dp) =
    when {
        width < RoomyFrom -> 8.dp
        width < 360.dp -> 12.dp
        else -> 20.dp
    }

/** 이름이 아이콘 옆에 놓여 [room] 에 들어가지 않으면 메뉴처럼 아이콘 아래에 둔다. */
@Composable
private fun Pill(
    backdrop: Backdrop,
    actions: List<PillAction>,
    room: Dp,
) {
    val beside = widthOf(actions.map { it.label }) + (IconSize + IconGap + 36.dp) * actions.size + PillPadding * 2 <= room
    // 접고 펼 때 창이 새 크기를 받기 전에 자리 없이 한 번 놓인다.
    val each = ((room - PillPadding * 2) / actions.size).coerceIn(0.dp, 160.dp)
    // 둥근 끝이 아이콘 아래에 둔 이름의 모서리를 깎지 않을 만큼이다.
    val namePadding = each / 8
    val belowStyle = if (beside) null else sharedNameStyle(actions.map { it.label }, each - namePadding * 2)
    val height = if (beside) ActionBarHeight else namedIconHeight
    Glass(backdrop, height / 2) {
        Row(Modifier.padding(PillPadding)) {
            actions.forEach { action ->
                Action(
                    action,
                    beside,
                    belowStyle,
                    namePadding,
                    Modifier
                        .heightIn(min = height - PillPadding * 2)
                        .then(if (beside) Modifier else Modifier.width(each))
                        .clip(CircleShape)
                        .then(action.modifier)
                        .then(
                            if (action.isOn == null) {
                                Modifier.clickable(role = Role.Button, onClick = action.onClick)
                            } else {
                                Modifier.toggleable(action.isOn, role = Role.Checkbox) { action.onClick() }
                            },
                        ).then(
                            if (action.description == null && (beside || belowStyle != null)) {
                                Modifier
                            } else {
                                Modifier.semantics { contentDescription = action.description ?: action.label }
                            },
                        ),
                )
            }
        }
    }
}

@Composable
private fun widthOf(labels: List<String>): Dp {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.titleMedium
    return with(LocalDensity.current) { labels.sumOf { measurer.measure(it, style, maxLines = 1).size.width }.toDp() }
}

/** [belowStyle] 은 이름을 아이콘 아래에 둘 때의 글자다. null 이면 자리가 모자라 이름을 적지 않는다. */
@Composable
private fun Action(
    action: PillAction,
    beside: Boolean,
    belowStyle: TextStyle?,
    namePadding: Dp,
    modifier: Modifier = Modifier,
) = if (beside) {
    Row(modifier.padding(horizontal = 18.dp), Arrangement.spacedBy(IconGap), Alignment.CenterVertically) {
        ActionIcon(action.icon, isLit = action.isOn == true)
        Text(action.label, style = MaterialTheme.typography.titleMedium, maxLines = 1)
    }
} else {
    Column(
        modifier.padding(horizontal = namePadding),
        Arrangement.spacedBy(1.dp, Alignment.CenterVertically),
        Alignment.CenterHorizontally,
    ) {
        ActionIcon(action.icon, isLit = action.isOn == true)
        if (belowStyle != null) Text(action.label, style = belowStyle, maxLines = 1, softWrap = false)
    }
}

/** 켠 것은 노랗다. 밝은 유리 위의 노란 별은 바탕과 비슷해 아래에 그림자를 둔다. */
@Composable
private fun ActionIcon(
    @DrawableRes icon: Int,
    isLit: Boolean,
) = Box {
    val painter = painterResource(icon)
    if (isLit) Icon(painter, null, Modifier.offset(y = 1.dp), tint = Color.Black.copy(alpha = 0.3f))
    Icon(painter, null, tint = if (isLit) MaterialTheme.colorScheme.tertiaryFixedDim else LocalContentColor.current)
}
