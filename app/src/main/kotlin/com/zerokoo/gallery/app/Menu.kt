package com.zerokoo.gallery.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.ui.MenuRoom
import com.zerokoo.gallery.core.ui.glass.Backdrop
import com.zerokoo.gallery.core.ui.glass.Glass
import com.zerokoo.gallery.core.ui.glass.GlassKind
import com.zerokoo.gallery.core.ui.glass.LocalGlassStyle
import com.zerokoo.gallery.core.ui.localNumber

private val RoundButton = 64.dp

/** 이보다 좁은 창에서는 가장자리를 줄여 자리를 넓힌다. */
private val RoomyFrom = 320.dp

/** 자리 하나의 너비. 자리가 넷이 되어도 360dp 의 화면에서 더보기 단추와 겹치지 않게 줄어든다. */
private val TabWidth = 72.dp
private val MenuPadding = 6.dp

/** 이름과 자리의 끝 사이. */
private val NamePadding = 2.dp

/** 이름을 이보다 작게 적지 않는다. */
private val SmallestName = 9.dp
private val NameStep = 0.5.dp

/** 오른쪽에 판이 열려 있을 때 메뉴와 더보기 단추 사이. */
private val BesideTabs = 16.dp

/** 아이콘 아래에 이름 한 줄이 들어가는 높이. 기기의 글자가 커지면 함께 커진다. */
private val menuHeight: Dp @Composable get() = 48.dp + with(LocalDensity.current) { 16.sp.toDp() }

private val bottomMargin: Dp
    @Composable get() = maxOf(20.dp, WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 4.dp)

/** 메뉴가 아래에서부터 가리는 높이. 마지막 줄이 메뉴에 붙지 않게 조금 더 비운다. */
internal val menuSpace: Dp @Composable get() = bottomMargin + menuHeight + 12.dp

/**
 * 화면 위에 뜨는 유리 메뉴. 왼쪽 아래의 알약과 오른쪽 아래의 더보기 단추다.
 * 단추를 누르면 그 자리에서 판으로 펼쳐진다. 판 밖을 누르거나 뒤로 가면 닫힌다.
 */
@Composable
internal fun GlassMenu(
    backdrop: Backdrop,
    room: MenuRoom,
    selectedTab: Tab?,
    onTab: (Tab) -> Unit,
    selectedMore: MoreItem?,
    isMoreSelected: Boolean,
    moreOpen: Boolean,
    onMoreOpen: (Boolean) -> Unit,
    onMore: (MoreItem) -> Unit,
    counts: @Composable () -> Map<MoreItem, Int>,
) = AnimatedVisibility(visible = room != MenuRoom.None, enter = fadeIn(), exit = fadeOut()) {
    BoxWithConstraints(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)),
    ) {
        MenuGlasses(backdrop, room, selectedTab, onTab, selectedMore, isMoreSelected, moreOpen, onMoreOpen, onMore, counts)
    }
}

@Composable
private fun BoxWithConstraintsScope.MenuGlasses(
    backdrop: Backdrop,
    room: MenuRoom,
    selectedTab: Tab?,
    onTab: (Tab) -> Unit,
    selectedMore: MoreItem?,
    isMoreSelected: Boolean,
    moreOpen: Boolean,
    onMoreOpen: (Boolean) -> Unit,
    onMore: (MoreItem) -> Unit,
    counts: @Composable () -> Map<MoreItem, Int>,
) {
    val side = if (maxWidth < RoomyFrom) 8.dp else 20.dp
    val height = menuHeight
    val bottom = bottomMargin
    val tabs = min(maxWidth - side * 2 - RoundButton - 8.dp, TabWidth * Tab.entries.size + MenuPadding * 2)
    val afterMore = if (room == MenuRoom.BesidePanel) maxWidth - side - tabs - BesideTabs - RoundButton else side
    Glass(
        backdrop,
        radius = height / 2,
        modifier =
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = side, bottom = bottom)
                .size(tabs, height),
    ) {
        val nameStyle = nameStyle((tabs - MenuPadding * 2) / Tab.entries.size - NamePadding * 2)
        Row(Modifier.fillMaxSize().padding(MenuPadding).selectableGroup()) {
            Tab.entries.forEach { MenuTab(it, nameStyle, selected = it == selectedTab) { onTab(it) } }
        }
    }

    if (moreOpen) {
        BackHandler { onMoreOpen(false) }
        val close = stringResource(R.string.close_more)
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) { detectTapGestures { onMoreOpen(false) } }
                .semantics {
                    contentDescription = close
                    onClick {
                        onMoreOpen(false)
                        true
                    }
                },
        )
    }

    val moreEnd by animateDpAsState(afterMore)
    val radius by animateDpAsState(if (moreOpen) 34.dp else RoundButton / 2)
    val tallest = maxHeight - bottom - 8.dp
    Glass(
        backdrop,
        radius = radius,
        kind = if (moreOpen) GlassKind.Sheet else GlassKind.Pane,
        modifier =
            Modifier
                .align(Alignment.BottomEnd)
                .padding(start = side, end = moreEnd, bottom = bottom + if (moreOpen) 0.dp else (height - RoundButton) / 2),
    ) {
        AnimatedContent(
            targetState = moreOpen,
            contentAlignment = Alignment.BottomEnd,
            transitionSpec = {
                fadeIn(tween(durationMillis = 180, delayMillis = 70)) togetherWith fadeOut(tween(durationMillis = 90)) using
                    SizeTransform(clip = false)
            },
        ) { open ->
            if (open) {
                MoreList(
                    selectedMore,
                    counts(),
                    onSelect = { item ->
                        onMoreOpen(false)
                        onMore(item)
                    },
                    Modifier.heightIn(max = tallest),
                )
            } else {
                MoreButton(isMoreSelected) { onMoreOpen(true) }
            }
        }
    }
}

/** 가장 긴 이름도 [width] 에 들어가는 글자. 모든 자리가 같은 크기를 쓴다. 너무 작아야 들어가면 null 이다. */
@Composable
private fun nameStyle(width: Dp): TextStyle? {
    val names = Tab.entries.map { stringResource(it.label) }
    val largest = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(names, largest, measurer, density, width) {
        with(density) {
            generateSequence(largest.fontSize.toDp()) { it - NameStep }
                .takeWhile { it >= SmallestName }
                .map { largest.copy(fontSize = it.toSp()) }
                .firstOrNull { style -> names.all { measurer.measure(it, style, softWrap = false).size.width <= width.toPx() } }
        }
    }
}

/** [nameStyle] 이 null 이면 이름을 적지 않고 낭독기에만 알린다. */
@Composable
private fun RowScope.MenuTab(
    tab: Tab,
    nameStyle: TextStyle?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val color = if (selected) selectedColor else LocalContentColor.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically),
        modifier =
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(selectedPlate(selected))
                .selectable(selected, role = Role.Tab, onClick = onClick),
    ) {
        val name = stringResource(tab.label)
        Icon(
            painterResource(if (selected) tab.selectedIcon else tab.icon),
            contentDescription = if (nameStyle == null) name else null,
            tint = color,
        )
        if (nameStyle != null) Text(name, color = color, style = nameStyle, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun MoreButton(
    selected: Boolean,
    onClick: () -> Unit,
) {
    val name = stringResource(R.string.more)
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .size(RoundButton)
                .padding(MenuPadding)
                .clip(CircleShape)
                .background(selectedPlate(selected))
                .selectable(selected, role = Role.Tab, onClick = onClick)
                .semantics { contentDescription = name },
    ) {
        Icon(
            painterResource(R.drawable.ic_more),
            contentDescription = null,
            tint = if (selected) selectedColor else LocalContentColor.current,
        )
    }
}

@Composable
private fun MoreList(
    selected: MoreItem?,
    counts: Map<MoreItem, Int>,
    onSelect: (MoreItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = stringResource(R.string.more)
    Column(
        modifier
            .width(IntrinsicSize.Max)
            .widthIn(min = 236.dp, max = 320.dp)
            .semantics { paneTitle = title }
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
    ) {
        MoreItem.entries.forEach { item ->
            val color = if (item == selected) selectedColor else LocalContentColor.current
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .clip(CircleShape)
                        .background(selectedPlate(item == selected))
                        .clickable(role = Role.Button) { onSelect(item) }
                        .semantics { this.selected = item == selected }
                        .padding(horizontal = 18.dp, vertical = 8.dp),
            ) {
                Icon(painterResource(item.icon), contentDescription = null, tint = color)
                Text(stringResource(item.label), Modifier.weight(1f), color, style = MaterialTheme.typography.titleMedium)
                counts[item]?.let { photos ->
                    val count = pluralStringResource(R.plurals.photo_count, photos, photos)
                    Text(
                        text = localNumber(photos),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.semantics { contentDescription = count },
                    )
                }
            }
        }
    }
}

private val selectedColor: Color @Composable get() = LocalGlassStyle.current.onSelectedPlate

@Composable
private fun selectedPlate(selected: Boolean): Color = if (selected) LocalGlassStyle.current.selectedPlate else Color.Transparent
