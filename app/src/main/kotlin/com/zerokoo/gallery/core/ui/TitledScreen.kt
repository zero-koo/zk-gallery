package com.zerokoo.gallery.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.ui.glass.Backdrop
import com.zerokoo.gallery.core.ui.glass.backdropSource
import com.zerokoo.gallery.core.ui.glass.rememberBackdrop

/** 제목의 높이. 고르는 동안의 단추도 이 안에 놓여, 고르기를 시작해도 아래의 사진이 움직이지 않는다. */
private val TitleHeight = 64.dp

/** 제목의 바탕색을 위에 놓인 광고의 자리에 알린다. 둘 사이에 금이 보이지 않게 함께 칠한다. */
val LocalOnBarColor = staticCompositionLocalOf<(Color) -> Unit> { {} }

/** 제목과 달이 [TitleHeight] 안에 함께 들어가는 가장 큰 글자. */
private const val MAX_TWO_LINE_FONT_SCALE = 1.3f

/**
 * 제목 아래로 목록이 지나가는 화면의 틀. [onBack] 이 없으면 메뉴의 첫 화면이라 뒤로 가기가 없고 제목이 크다.
 * [actions] 는 제목 옆의 단추다. 유리 단추는 받은 것 위에 뜬다.
 * [content] 는 제목 뒤의 색과, 목록의 끝이 비워야 할 시스템 막대와 메뉴의 자리를 받는다.
 * [scrolled] 는 목록에서 읽는다. [titles] 가 있으면 [title] 대신 놓인다.
 */
@Suppress("ModifierMissing") // 창을 가득 채우는 틀이다.
@Composable
fun TitledScreen(
    title: String,
    scrolled: Boolean,
    onBack: (() -> Unit)? = null,
    snackbar: SnackbarHostState? = null,
    actions: @Composable RowScope.(Backdrop) -> Unit = {},
    titles: (@Composable () -> Unit)? = null,
    content: @Composable (barColor: Color, listPadding: PaddingValues) -> Unit,
) {
    val barColor = MaterialTheme.colorScheme.run { if (scrolled) surfaceContainer else surface }
    val onBarColor = LocalOnBarColor.current
    SideEffect { onBarColor(barColor) }
    Scaffold(
        topBar = {
            val backdrop = rememberBackdrop()
            Box {
                Box(Modifier.matchParentSize().backdropSource(backdrop).background(barColor))
                TitleBar(title, backdrop, onBack = onBack, titles = titles, actions = { actions(backdrop) })
            }
        },
        snackbarHost = { snackbar?.let { GallerySnackbarHost(it) } },
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets.union(WindowInsets(bottom = LocalMenuSpace.current)),
    ) { padding ->
        val direction = LocalLayoutDirection.current
        val aboveBottom =
            PaddingValues(
                start = padding.calculateStartPadding(direction),
                top = padding.calculateTopPadding(),
                end = padding.calculateEndPadding(direction),
            )
        Column(Modifier.padding(aboveBottom).consumeWindowInsets(aboveBottom)) {
            content(barColor, PaddingValues(bottom = padding.calculateBottomPadding()))
        }
    }
}

/** 제목의 자리. 누른 것이 뒤로 새지 않는다. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TitleRow(
    modifier: Modifier = Modifier,
    side: Dp = 16.dp,
    content: @Composable RowScope.() -> Unit,
) = Row(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
    modifier =
        modifier
            .fillMaxWidth()
            .pointerInput(Unit) {}
            .windowInsetsPadding(TopAppBarDefaults.windowInsets)
            .height(TitleHeight)
            .padding(horizontal = side),
    content = content,
)

/** 제목과 그 양옆의 단추. 유리 단추는 [backdrop] 위에 뜬다. [under] 는 제목 아래에 작게 적는다. [titles] 가 있으면 제목 대신 놓인다. */
@Composable
fun TitleBar(
    title: String,
    backdrop: Backdrop,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    under: String? = null,
    titles: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) = TitleRow(modifier) {
    val isBig = onBack == null
    if (onBack != null) GlassButton(backdrop, R.drawable.ic_back, stringResource(R.string.back), onClick = onBack)
    Column(Modifier.weight(1f).padding(start = if (isBig) 0.dp else 4.dp)) {
        if (titles != null) {
            titles()
        } else if (under == null) {
            ScreenTitle(title, isBig)
        } else {
            val density = LocalDensity.current
            val smaller = Density(density.density, density.fontScale.coerceAtMost(MAX_TWO_LINE_FONT_SCALE))
            CompositionLocalProvider(LocalDensity provides smaller) {
                ScreenTitle(title, isBig)
                Text(under, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
            }
        }
    }
    actions()
}

/** 메뉴에서 바로 가는 화면의 제목은 크다([isBig]). 옆의 것에 밀리면 줄어들고, 그래도 모자라면 끝을 줄인다. */
@Composable
private fun ScreenTitle(
    title: String,
    isBig: Boolean,
) {
    val style = if (isBig) bigTitleStyle() else MaterialTheme.typography.titleLarge
    Text(
        text = title,
        style = style,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = if (isBig) 18.sp else 16.sp, maxFontSize = style.fontSize),
        modifier = Modifier.semantics { heading() },
    )
}

/** 한 화면을 둘로 나눠 볼 때 제목의 자리에 나란히 두는 이름. 고른 것이 화면의 제목이다. 모두 들어갈 때까지 함께 줄인다. */
@Composable
fun <T> TitleChoices(
    choices: List<T>,
    chosen: T,
    onChoose: (T) -> Unit,
    modifier: Modifier = Modifier,
    label: @Composable (T) -> String,
) = BoxWithConstraints(modifier) {
    val largest = bigTitleStyle()
    val measurer = rememberTextMeasurer()
    val names = choices.map { label(it) }
    val room = constraints.maxWidth - with(LocalDensity.current) { ChoiceGap.roundToPx() } * (choices.size - 1)
    val (style, widths) =
        remember(names, largest, measurer, room) {
            (largest.fontSize.value.toInt() downTo SMALLEST_CHOICE)
                .asSequence()
                .map { largest.copy(fontSize = it.sp) }
                .map { style -> style to names.map { measurer.measure(it, style, maxLines = 1).size.width } }
                .run { firstOrNull { (_, widths) -> widths.sum() <= room } ?: last() }
        }
    Row(Modifier.selectableGroup(), Arrangement.spacedBy(ChoiceGap)) {
        choices.forEachIndexed { index, choice ->
            val isChosen = choice == chosen
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier =
                    Modifier
                        // 자리를 똑같이 나누면 합쳐서는 들어가는 이름도 긴 쪽이 잘린다.
                        .weight(widths[index].toFloat(), fill = false)
                        .height(ChoiceHeight)
                        .selectable(isChosen, interactionSource = null, indication = null, role = Role.Tab) { onChoose(choice) },
            ) {
                Text(
                    text = names[index],
                    style = if (isChosen) style else style.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.run { if (isChosen) onSurface else onSurfaceVariant },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (isChosen) Modifier.semantics { heading() } else Modifier,
                )
            }
        }
    }
}

private val ChoiceGap = 16.dp
private val ChoiceHeight = 48.dp
private const val SMALLEST_CHOICE = 14

/** 아랍어처럼 이어 쓰는 글자는 자간을 좁히면 넓이를 모자라게 재어 끝 글자가 잘린다. */
@Composable
private fun bigTitleStyle(): TextStyle =
    MaterialTheme.typography.headlineLarge.run {
        if (LocalLayoutDirection.current == LayoutDirection.Rtl) copy(letterSpacing = 0.sp) else this
    }
