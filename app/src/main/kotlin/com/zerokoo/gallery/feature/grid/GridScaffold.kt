package com.zerokoo.gallery.feature.grid

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.common.ScreenWidth
import com.zerokoo.gallery.core.ui.GlassTextButton
import com.zerokoo.gallery.core.ui.LocalMenuSpace
import com.zerokoo.gallery.core.ui.ScreenTitle
import com.zerokoo.gallery.core.ui.currentScreenWidth
import com.zerokoo.gallery.core.ui.glass.rememberBackdrop
import com.zerokoo.gallery.core.ui.rememberMonthNames
import com.zerokoo.gallery.core.ui.rememberMonthOnlyNames
import com.zerokoo.gallery.data.model.Density
import androidx.compose.ui.unit.Density as ScreenDensity

/** 보고 있는 달을 적는 곳. */
enum class MonthPlace {
    /** 달이 화면의 제목이다. */
    Title,

    /** 앨범의 이름 같은 제목 아래에 작게 적는다. */
    UnderTitle,

    /** 제목이 이미 날짜라 달도 날짜도 적지 않는다. */
    TitleIsDate,
}

/** 제목의 높이. 고르는 동안의 막대와 같아야 아래의 사진이 움직이지 않는다. */
private val TitleHeight = 64.dp

/** 제목과 달이 [TitleHeight] 안에 함께 들어가는 가장 큰 글자. */
private const val MAX_TWO_LINE_FONT_SCALE = 1.3f

/**
 * 격자가 있는 화면의 틀. 사진은 제목 뒤로 지나간다. [state] 가 null 이면 아직 읽는 중이다.
 * [title] 은 [month] 가 [MonthPlace.Title] 이면 보일 사진이 없을 때만 쓴다.
 * [onOpen] 이 null 이면 누를 때 열지 않고 고른다. [actions] 는 제목 옆의 단추다.
 * [notice] 는 사진이 있을 때 제목 아래에, [whenEmpty] 는 사진이 없을 때 격자 대신 놓인다.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GridScaffold(
    title: String,
    state: GridUiState?,
    onChooseDensity: (ScreenWidth, Density) -> Unit,
    viewedId: Long?,
    onOpen: ((photoId: Long) -> Unit)?,
    whenEmpty: @Composable () -> Unit,
    selection: GridSelection,
    onBack: (() -> Unit)? = null,
    snackbar: SnackbarHostState? = null,
    month: MonthPlace = MonthPlace.UnderTitle,
    actions: @Composable RowScope.() -> Unit = {},
    notice: @Composable (GridUiState) -> Unit = {},
) {
    val shown = remember(state, selection.gone) { state?.copy(items = state.items.without(selection.gone)) }
    val withPhotos = shown?.takeIf { it.items.photoCount > 0 }
    val grid = rememberLazyGridState()
    val backdrop = rememberBackdrop()
    val width = currentScreenWidth()
    val selecting = selection.isActive && withPhotos != null
    BackHandler(enabled = selecting, onBack = selection.onEnd)
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            Column {
                if (selecting) {
                    SelectionBar(selection)
                } else {
                    val seen = if (withPhotos != null && month != MonthPlace.TitleIsDate) seenMonth(withPhotos.items, grid) else null
                    TitleRow(
                        title = if (month == MonthPlace.Title) seen ?: title else title,
                        under = seen.takeIf { month == MonthPlace.UnderTitle },
                        onBack = onBack,
                    ) {
                        actions()
                        // 누르면 바로 고르는 격자에는 시작하는 단추가 필요 없다.
                        if (selection.onSelect != null && onOpen != null && withPhotos != null) {
                            GlassTextButton(
                                backdrop,
                                text = stringResource(R.string.select),
                                onClick = selection.onStart,
                                Modifier.padding(start = 8.dp, end = 12.dp),
                            )
                        }
                    }
                }
                if (withPhotos != null) {
                    // 글이 사진 위에 놓이지 않게 바탕을 깐다.
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .windowInsetsPadding(ScaffoldDefaults.contentWindowInsets.only(WindowInsetsSides.Horizontal)),
                    ) { notice(withPhotos) }
                }
            }
        },
        snackbarHost = { snackbar?.let { SnackbarHost(it) } },
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets.union(WindowInsets(bottom = LocalMenuSpace.current)),
    ) { padding ->
        when {
            shown == null -> {}

            withPhotos == null -> {
                Box(Modifier.padding(padding).consumeWindowInsets(padding)) { whenEmpty() }
            }

            else -> {
                PhotoGrid(
                    items = withPhotos.items,
                    density = withPhotos.densities[width],
                    choices = Density.choices(width),
                    onChooseDensity = { onChooseDensity(width, it) },
                    state = grid,
                    backdrop = backdrop,
                    contentPadding = padding,
                    favoriteIds = withPhotos.favoriteIds,
                    expiresUtc = withPhotos.expiresUtc,
                    viewedId = viewedId,
                    onOpen = onOpen,
                    showsDates = month != MonthPlace.TitleIsDate,
                    selection = selection,
                )
            }
        }
    }
}

/** 「12월」. 올해가 아니면 「2025년 12월」이다. */
@Composable
private fun seenMonth(
    items: GridItems,
    grid: LazyGridState,
): String {
    val month by remember(items, grid) { derivedStateOf { items.monthAt(grid) } }
    val isThisYear = month?.year == items.photos.today.year
    return month.name(if (isThisYear) rememberMonthOnlyNames() else rememberMonthNames())
}

/** 뒤의 사진이 비치는 제목 줄. 제목을 누른 것이 사진으로 새지 않는다. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TitleRow(
    title: String,
    under: String?,
    onBack: (() -> Unit)?,
    actions: @Composable RowScope.() -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {}
                .windowInsetsPadding(TopAppBarDefaults.windowInsets)
                .height(TitleHeight)
                .padding(horizontal = 4.dp),
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back)) }
        }
        Column(Modifier.weight(1f).padding(start = if (onBack == null) 12.dp else 0.dp)) {
            if (under == null) {
                ScreenTitle(title, isBig = onBack == null)
            } else {
                val density = LocalDensity.current
                val smaller = ScreenDensity(density.density, density.fontScale.coerceAtMost(MAX_TWO_LINE_FONT_SCALE))
                CompositionLocalProvider(LocalDensity provides smaller) {
                    ScreenTitle(title, isBig = onBack == null)
                    Text(under, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                }
            }
        }
        actions()
    }
}
