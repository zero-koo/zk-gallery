package com.zerokoo.gallery.feature.map

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.ui.GallerySnackbarHost
import com.zerokoo.gallery.core.ui.GiveMenuRoom
import com.zerokoo.gallery.core.ui.GlassButton
import com.zerokoo.gallery.core.ui.Guide
import com.zerokoo.gallery.core.ui.LocalIsCovered
import com.zerokoo.gallery.core.ui.LocalMenuSpace
import com.zerokoo.gallery.core.ui.MenuRoom
import com.zerokoo.gallery.core.ui.abovePhoto
import com.zerokoo.gallery.core.ui.glass.Backdrop
import com.zerokoo.gallery.core.ui.glass.Glass
import com.zerokoo.gallery.core.ui.glass.GlassKind
import com.zerokoo.gallery.core.ui.glass.backdropSource
import com.zerokoo.gallery.core.ui.glass.rememberMapBackdrop
import com.zerokoo.gallery.core.ui.rememberScreenSnackbar
import com.zerokoo.gallery.data.model.PlaceCluster
import com.zerokoo.gallery.data.model.PlaceKey

/** 이보다 넓은 창에서는 판을 오른쪽에 두어도 메뉴와 더보기 단추가 그 옆에 들어간다. */
private val SidePanelFrom = 760.dp
private val LabelMinHeight = 48.dp
private val Edge = 16.dp
private val ShadeBelowBar = 16.dp

/** 지도에서 다른 화면을 여는 길. */
class MapLinks(
    val onOpenPhoto: (photoId: Long, PlaceKey) -> Unit,
    val onOpenPlace: (PlaceKey) -> Unit,
)

/** 사진을 찍은 곳에 놓은 지도. 지도를 그릴 수 있고, 찍은 곳을 켰고, 보일 사진이 있을 때만 구글 지도를 만든다. */
@Composable
fun MapScreen(
    partialAccess: Boolean,
    onAnswer: () -> Unit,
    viewedId: Long?,
    links: MapLinks,
) {
    val context = LocalContext.current
    when (remember(context) { context.mapObstacle() }) {
        MapObstacle.NoKey -> {
            Guide(stringResource(R.string.map_without_key), detail = stringResource(R.string.map_without_key_detail))
        }

        MapObstacle.NoPlayServices -> {
            Guide(stringResource(R.string.map_without_play_services), detail = stringResource(R.string.map_without_play_services_detail))
        }

        null -> {
            PlaceGate(partialAccess, onAnswer) { PlacesOnMap(viewedId, links) }
        }
    }
}

@Composable
private fun PlacesOnMap(
    viewedId: Long?,
    links: MapLinks,
    viewModel: MapViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = rememberScreenSnackbar()
    val notFound = stringResource(R.string.no_google_maps)
    MapContent(
        state = state ?: return,
        viewedId = viewedId,
        links = links,
        onMove = viewModel::onMove,
        onSelect = viewModel::select,
        onUnselect = viewModel::unselect,
        onOpenGoogleMaps = { if (!context.openGoogleMaps(it)) snackbar.show(notFound) },
        snackbar = snackbar.host,
        canvas = { drawing, modifier -> GoogleMapCanvas(drawing, modifier) },
    )
}

@Composable
fun MapContent(
    state: MapUiState,
    viewedId: Long?,
    links: MapLinks,
    onMove: (Viewport) -> Unit,
    onSelect: (PlaceCluster) -> Unit,
    onUnselect: () -> Unit,
    onOpenGoogleMaps: (PlaceCluster) -> Unit,
    snackbar: SnackbarHostState,
    canvas: MapCanvas,
) {
    if (state.everywhere == null) {
        return if (state.percent == null) {
            Guide(stringResource(R.string.no_places), detail = stringResource(R.string.no_places_detail))
        } else {
            Guide(stringResource(R.string.reading_places, state.percent))
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        val beside = maxWidth >= SidePanelFrom
        val selected = state.selected
        val room =
            when {
                selected == null -> MenuRoom.Full
                beside -> MenuRoom.BesidePanel
                else -> MenuRoom.None
            }
        // 사진이 모두 없어지거나 찍은 곳을 꺼서 판이 사라질 때도 메뉴를 돌려준다.
        GiveMenuRoom(room)
        BackHandler(enabled = selected != null, onBack = onUnselect)

        var bottomPanel by remember { mutableIntStateOf(0) }
        // 돌아오면 지도를 새로 만드니 다시 기다려 본다.
        var drawn by remember(LocalIsCovered.current) { mutableStateOf(true) }
        val safe = WindowInsets.safeDrawing.asPaddingValues()
        val top = safe.calculateTopPadding() + 8.dp
        val covered =
            PaddingValues(
                top = top + LabelMinHeight,
                bottom =
                    if (room == MenuRoom.None && bottomPanel > 0) {
                        with(LocalDensity.current) { bottomPanel.toDp() }
                    } else {
                        LocalMenuSpace.current
                    },
                end = if (room == MenuRoom.BesidePanel) SidePanelWidth else 0.dp,
            )
        val locale = LocalConfiguration.current.locales[0]
        val resources = LocalResources.current
        val backdrop = rememberMapBackdrop()
        Box(Modifier.fillMaxSize().backdropSource(backdrop).background(MaterialTheme.colorScheme.surface)) {
            canvas(
                MapDrawing(
                    pins = state.pins,
                    selected = selected?.cluster,
                    start = state.everywhere,
                    covered = covered,
                    words =
                        PinWords(
                            label = { count -> String.format(locale, "%,d", count) },
                            describe = { resources.getQuantityString(R.plurals.cluster, it.count, it.count) },
                        ),
                    events = MapEvents(onMove, onPick = onSelect, onPickNothing = onUnselect, onDrawn = { drawn = it }),
                ),
                Modifier.fillMaxSize(),
            )

            StatusBarShade(Modifier.align(Alignment.TopCenter))
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier =
                Modifier
                    .abovePhoto()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                    .padding(start = Edge, top = top, end = Edge + if (room == MenuRoom.BesidePanel) SidePanelWidth else 0.dp),
        ) {
            if (room == MenuRoom.None) {
                GlassButton(backdrop, R.drawable.ic_back, stringResource(R.string.back), onClick = onUnselect)
            } else {
                MapLabel(backdrop, state.photoCount, state.percent)
            }
            if (!drawn) NotLoaded(backdrop)
        }

        AnimatedContent(
            targetState = selected,
            contentKey = { it != null },
            contentAlignment = if (beside) Alignment.TopEnd else Alignment.BottomCenter,
            transitionSpec = {
                val enter = if (beside) slideInHorizontally { it / 4 } else slideInVertically { it / 4 }
                val exit = if (beside) slideOutHorizontally { it / 4 } else slideOutVertically { it / 4 }
                fadeIn() + enter togetherWith fadeOut() + exit using SizeTransform(clip = false)
            },
            modifier = Modifier.align(if (beside) Alignment.TopEnd else Alignment.BottomCenter),
        ) { shown ->
            if (shown == null) return@AnimatedContent
            val actions =
                PanelActions(
                    onOpenPhoto = { links.onOpenPhoto(it, shown.key) },
                    onShowAll = { links.onOpenPlace(shown.key) },
                    onOpenGoogleMaps = { onOpenGoogleMaps(shown.cluster) },
                )
            if (beside) {
                SidePanel(shown, viewedId, actions)
            } else {
                val below = maxOf(12.dp, WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
                Box(Modifier.onSizeChanged { bottomPanel = it.height }.padding(start = 12.dp, end = 12.dp, bottom = below)) {
                    BottomPanel(backdrop, shown, viewedId, actions, Modifier.heightIn(max = this@BoxWithConstraints.maxHeight * 0.7f))
                }
            }
        }
        GallerySnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = covered.calculateBottomPadding()))
    }
}

/** 시스템 막대의 시각과 아이콘이 지도의 글자와 섞이지 않게 그 자리에 바탕을 깔고, 그 아래로 옅어지게 한다. */
@Composable
private fun StatusBarShade(modifier: Modifier = Modifier) {
    val surface = MaterialTheme.colorScheme.surface
    val bar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    if (bar == 0.dp) return
    val height = bar + ShadeBelowBar
    Spacer(
        modifier
            .fillMaxWidth()
            .height(height)
            .background(
                Brush.verticalGradient(
                    0f to surface.copy(alpha = 0.9f),
                    bar / height to surface.copy(alpha = 0.8f),
                    1f to surface.copy(alpha = 0f),
                ),
            ),
    )
}

@Composable
private fun MapLabel(
    backdrop: Backdrop,
    photoCount: Int,
    percent: Int?,
) = Glass(backdrop, radius = LabelMinHeight / 2) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.heightIn(min = LabelMinHeight).padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Text(
            text = stringResource(R.string.map),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.align(Alignment.CenterVertically).semantics { heading() },
        )
        Text(
            text =
                if (percent == null) {
                    pluralStringResource(R.plurals.map_photos, photoCount, photoCount)
                } else {
                    stringResource(R.string.reading_places, percent)
                },
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.align(Alignment.CenterVertically),
        )
    }
}

@Composable
private fun NotLoaded(backdrop: Backdrop) =
    Glass(backdrop, radius = 24.dp, kind = GlassKind.Sheet) {
        Text(
            text = stringResource(R.string.map_not_loaded),
            style = MaterialTheme.typography.bodyMedium,
            modifier =
                Modifier
                    .widthIn(max = 360.dp)
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
