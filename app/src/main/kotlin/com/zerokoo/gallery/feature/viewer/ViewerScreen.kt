package com.zerokoo.gallery.feature.viewer

import android.app.Activity
import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.tappableElementIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.image.PhotoDecoder
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.core.ui.ActionBarHeight
import com.zerokoo.gallery.core.ui.GallerySnackbarHost
import com.zerokoo.gallery.core.ui.Guide
import com.zerokoo.gallery.core.ui.PhotoActionBar
import com.zerokoo.gallery.core.ui.PhotoSheets
import com.zerokoo.gallery.core.ui.RemoveFromAlbumDialog
import com.zerokoo.gallery.core.ui.ScreenSnackbar
import com.zerokoo.gallery.core.ui.abovePhoto
import com.zerokoo.gallery.core.ui.floatingBottomMargin
import com.zerokoo.gallery.core.ui.glass.backdropSource
import com.zerokoo.gallery.core.ui.glass.rememberBackdrop
import com.zerokoo.gallery.core.ui.photoDescription
import com.zerokoo.gallery.core.ui.rememberDateNames
import com.zerokoo.gallery.core.ui.rememberScreenSnackbar
import com.zerokoo.gallery.core.ui.shareIntent
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.model.Photo
import com.zerokoo.gallery.data.model.contentUri
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

/** [onShow] 는 보는 사진이 바뀔 때마다 부른다. 돌아갈 격자가 그 사진의 자리로 간다. */
@Composable
fun ViewerScreen(
    onShow: (photoId: Long) -> Unit,
    onBack: () -> Unit,
    sheets: PhotoSheets,
    viewModel: ViewerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var barsShown by rememberSaveable { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val snackbar = rememberScreenSnackbar()
    val notTrashed = stringResource(R.string.not_trashed)
    val askToTrash =
        rememberLauncherForActivityResult(StartIntentSenderForResult()) { answer ->
            val allowed = answer.resultCode == Activity.RESULT_OK
            viewModel.onTrashAnswer(allowed)
            if (!allowed) snackbar.show(notTrashed)
        }

    ViewerWindow(barsShown)
    ViewerContent(
        state = state,
        decoder = viewModel.decoder,
        barsShown = barsShown,
        actions =
            ViewerActions(
                onToggleBars = { barsShown = !barsShown },
                onShow = { photoId ->
                    viewModel.onShow(photoId)
                    onShow(photoId)
                },
                onBack = onBack,
                onShare = { id ->
                    scope.launch { viewModel.details(id)?.let { context.startActivity(shareIntent(it.contentUri, it.mimeType)) } }
                },
                onSetFavorite = viewModel::setFavorite,
                onTrash = { id ->
                    scope.launch { viewModel.askToTrash(id)?.let { askToTrash.launch(IntentSenderRequest.Builder(it).build()) } }
                },
                details = viewModel::details,
                onRemoveFromAlbum = viewModel.onRemoveFromAlbum,
            ),
        sheets = sheets,
        snackbar = snackbar,
    )
}

/** 전체 화면에서 할 수 있는 것. 받는 번호는 보고 있는 사진의 id 다. */
@Suppress("LongParameterList") // 콜백을 인자 하나로 넘기려고 묶은 것이다.
class ViewerActions(
    val onToggleBars: () -> Unit,
    val onShow: (photoId: Long) -> Unit,
    val onBack: () -> Unit,
    val onShare: (photoId: Long) -> Unit,
    val onSetFavorite: (photoId: Long, isFavorite: Boolean) -> Unit,
    val onTrash: (photoId: Long) -> Unit,
    val details: suspend (photoId: Long) -> Photo?,
    /** 내 앨범에서 열었을 때만 있다. */
    val onRemoveFromAlbum: ((photoId: Long) -> Unit)? = null,
)

/**
 * 창 하나를 쓰는 전체 화면들. 닫히는 동안 다른 사진을 열면 둘이 함께 있고, 먼저 연 것이 나중에 치워진다.
 * 그때 창을 되돌리면 새로 연 사진이 캡처되므로, 마지막 것이 나갈 때 되돌린다.
 */
private class ViewersInWindow(
    private val window: Window,
    private val bars: WindowInsetsControllerCompat,
) {
    private var count = 0
    private val darkStatusIcons = bars.isAppearanceLightStatusBars
    private val darkNavigationIcons = bars.isAppearanceLightNavigationBars
    private val contrast = window.isNavigationBarContrastEnforced

    fun enter() {
        if (count++ > 0) return
        window.decorView.setTag(R.id.viewers_in_window, this)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        bars.isAppearanceLightStatusBars = false
        bars.isAppearanceLightNavigationBars = false
        window.isNavigationBarContrastEnforced = false
    }

    fun leave() {
        if (--count > 0) return
        window.decorView.setTag(R.id.viewers_in_window, null)
        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        bars.isAppearanceLightStatusBars = darkStatusIcons
        bars.isAppearanceLightNavigationBars = darkNavigationIcons
        window.isNavigationBarContrastEnforced = contrast
    }
}

/**
 * 이 화면에 있는 동안만 화면 캡처를 막고, 시스템 막대의 글을 희게 한다. 사진이 막대 뒤까지 온다.
 * enableEdgeToEdge 를 다시 부르면 안 된다. 창의 맨 앞에 뷰를 끼워 넣어, 접고 펴서 이 화면이 바로 다시 만들어질 때 앱의 뷰가 창에 두 번 붙고 액티비티가 샌다.
 */
@Composable
internal fun ViewerWindow(barsShown: Boolean) {
    val window = checkNotNull(LocalActivity.current).window
    val bars = remember(window) { WindowInsetsControllerCompat(window, window.decorView) }
    DisposableEffect(window) {
        val viewers = window.decorView.getTag(R.id.viewers_in_window) as? ViewersInWindow ?: ViewersInWindow(window, bars)
        viewers.enter()
        onDispose(viewers::leave)
    }
    DisposableEffect(bars, barsShown) {
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (!barsShown) bars.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { bars.show(WindowInsetsCompat.Type.systemBars()) }
    }
}

/** [state] 가 null 이면 아직 읽는 중이다. */
@Composable
fun ViewerContent(
    state: ViewerUiState?,
    decoder: PhotoDecoder,
    barsShown: Boolean,
    actions: ViewerActions,
    sheets: PhotoSheets,
    snackbar: ScreenSnackbar = rememberScreenSnackbar(),
) {
    var closing by remember { mutableStateOf(false) }
    // 보고 있는 사진. 없어진 사진이면 null 이고, 그때는 뒤로 가기만 있다.
    var seen by remember { mutableStateOf<GridPhoto?>(null) }
    var infoId by rememberSaveable { mutableStateOf<Long?>(null) }
    var addingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var taggingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var removingId by rememberSaveable { mutableStateOf<Long?>(null) }
    // 띠와 아래 단추가 가리는 높이. 알림은 그 위에 뜬다.
    var buttonsHeight by remember { mutableIntStateOf(0) }
    val showBars = barsShown && !closing

    val backdrop = rememberBackdrop()
    val pages = state?.pages?.takeIf { it.pages.isNotEmpty() }
    val pager = pages?.let { rememberViewerPager(it, onSee = { photo -> seen = photo }, actions.onShow) }

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().backdropSource(backdrop).background(MaterialTheme.colorScheme.scrim)) {
            if (pages != null && pager != null) ViewerPager(pages, pager, decoder, barsShown, actions, onClosing = { closing = it })
        }
        ViewerBars(showBars) {
            ViewerTopBar(
                backdrop = backdrop,
                photo = seen,
                zone = state?.pages?.zone ?: ZoneId.systemDefault(),
                today = state?.today ?: LocalDate.MIN,
                onBack = actions.onBack,
                onInfo = { infoId = it },
                onRemoveFromAlbum = actions.onRemoveFromAlbum?.let { { id -> removingId = id } },
                modifier = Modifier.padding(top = 4.dp),
            )
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .onSizeChanged { buttonsHeight = it.height }
                    .padding(bottom = floatingBottomMargin),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (pages != null && pager != null && pages.pages.size > 1) {
                    val describe = photoNames(pages.zone)
                    Filmstrip(pages.pages, pager.state, backdrop, describe, Modifier.testTag("filmstrip").padding(horizontal = 12.dp))
                }
                // 없어진 사진에서도 자리를 남긴다. 띠를 끌어 옆 사진으로 가는 도중에 띠가 움직이지 않는다.
                Box(Modifier.heightIn(min = ActionBarHeight)) {
                    seen?.let { photo ->
                        val id = photo.mediaStoreId
                        PhotoActionBar(
                            backdrop = backdrop,
                            isFavorite = state != null && id in state.favoriteIds,
                            onShare = { actions.onShare(id) },
                            onSetFavorite = { actions.onSetFavorite(id, it) },
                            onAddToAlbum = { addingId = id },
                            onEditTags = { taggingId = id },
                            onTrash = { actions.onTrash(id) },
                        )
                    }
                }
            }
        }
        val covered = if (showBars) with(LocalDensity.current) { buttonsHeight.toDp() } else floatingBottomMargin
        GallerySnackbarHost(snackbar.host, Modifier.align(Alignment.BottomCenter).padding(bottom = covered))
    }
    if (state != null && state.pages.pages.isEmpty()) LaunchedEffect(Unit) { actions.onBack() }
    addingId?.let { id ->
        sheets.pickAlbum(setOf(id)) { added ->
            addingId = null
            if (added != null) snackbar.show(added)
        }
    }
    taggingId?.let { id -> sheets.editTags(setOf(id)) { taggingId = null } }
    val removing = removingId
    if (removing != null && actions.onRemoveFromAlbum != null) {
        RemoveFromAlbumDialog(count = 1, onConfirm = { actions.onRemoveFromAlbum(removing) }, onDismiss = { removingId = null })
    }
    val id = infoId
    if (state != null && id != null) {
        val info by produceState<Photo?>(null, id) {
            value = actions.details(id)
            if (value == null) infoId = null
        }
        info?.let { PhotoInfoSheet(it, state.pages.zone, onDismiss = { infoId = null }) }
    }
}

/** 넘겨 보는 자리. [settledId] 는 멈춰 있는 장의 id 다. */
private class ViewerPager(
    val state: PagerState,
    val settledId: Long?,
)

@Composable
private fun rememberViewerPager(
    pages: ViewerPages,
    onSee: (GridPhoto?) -> Unit,
    onShow: (photoId: Long) -> Unit,
): ViewerPager {
    val latest by rememberUpdatedState(pages)
    val latestOnSee by rememberUpdatedState(onSee)
    val latestOnShow by rememberUpdatedState(onShow)
    // Pager 가 스스로 남기는 것은 자리의 번호라, 앱이 되살아나는 사이에 사진이 바뀌면 다른 사진을 가리킨다.
    var seenId by rememberSaveable { mutableStateOf(pages.pages[pages.current].id) }
    val pager =
        remember {
            val place = pages.pages.indexOfFirst { it.id == seenId }
            PagerState(currentPage = if (place < 0) pages.current else place) { latest.pages.size }
        }
    val settledId = keepPage(pager, pages)
    SettleBetweenPhotos(pager)
    LaunchedEffect(pager) {
        snapshotFlow { latest.pages.getOrNull(pager.currentPage) }.filterNotNull().collect { page ->
            seenId = page.id
            latestOnSee(page.photo)
            latestOnShow(page.id)
        }
    }
    return ViewerPager(pager, settledId)
}

/** 낭독기가 사진마다 읽는 글. */
@Composable
private fun photoNames(zone: ZoneId): (GridPhoto?) -> String {
    val dates = rememberDateNames()
    val resources = LocalResources.current
    return { photo -> photo?.let { resources.photoDescription(it.dateTakenUtc, zone, dates) } ?: resources.getString(R.string.photo_gone) }
}

/** 사진의 바탕은 늘 검정이라 그 위의 안내도 어두운 테마로 쓴다. */
@Composable
private fun ViewerPager(
    pages: ViewerPages,
    pager: ViewerPager,
    decoder: PhotoDecoder,
    barsShown: Boolean,
    actions: ViewerActions,
    onClosing: (Boolean) -> Unit,
) = GalleryTheme(darkTheme = true) {
    val describe = photoNames(pages.zone)
    val tapLabel = stringResource(if (barsShown) R.string.hide_buttons else R.string.show_buttons)
    Surface(color = Color.Transparent, contentColor = MaterialTheme.colorScheme.onSurface) {
        HorizontalPager(
            state = pager.state,
            key = { pages.pages[it].id },
            beyondViewportPageCount = 1,
            pageSpacing = 16.dp,
            modifier = Modifier.fillMaxSize(),
        ) { index ->
            val (id, photo) = pages.pages[index]
            if (photo == null) {
                Guide(message = stringResource(R.string.photo_gone), action = stringResource(R.string.back), onAction = actions.onBack)
            } else {
                PhotoPage(
                    uri = photo.contentUri,
                    version = photo.dateModifiedUtc,
                    description = describe(photo),
                    isCurrent = id == pager.settledId,
                    decoder = decoder,
                    tapLabel = tapLabel,
                    onTap = actions.onToggleBars,
                    onClosing = onClosing,
                    onClose = actions.onBack,
                    gridId = id,
                )
            }
        }
    }
}

/**
 * 순서가 바뀌어도 보던 장에 남는다. Pager 도 같은 열쇠를 찾지만 가까운 곳만 본다.
 * 멈춰 있는 장의 id 를 준다. 목록이 막 바뀌었을 때 Pager 의 번호는 아직 앞 목록의 것이라, 새 목록에서 찾으면 보던 사진이 잠깐 옆 장이 되어 확대가 풀린다.
 */
@Composable
private fun keepPage(
    pager: PagerState,
    pages: ViewerPages,
): Long? {
    val shown = remember { arrayOf(pages) }
    val settledId =
        remember(pager.settledPage, pages) {
            val id = shown[0].pages.getOrNull(pager.settledPage)?.id
            if (shown[0] === pages || pages.pages.any { it.id == id }) id else pages.pages.getOrNull(pages.current)?.id
        }
    SideEffect {
        val old = shown[0]
        shown[0] = pages
        if (old === pages) return@SideEffect
        val seen = old.pages.getOrNull(pager.currentPage)?.id
        val place = pages.pages.indexOfFirst { it.id == seen }.takeIf { it >= 0 } ?: pages.current
        if (place != pager.currentPage) pager.requestScrollToPage(place)
    }
    return settledId
}

/** 사진 위에 뜨는 단추들의 자리. 화면만큼 커야 나타나고 사라지는 동안 유리의 그림자가 잘리지 않는다. */
@Composable
internal fun ViewerBars(
    isShown: Boolean,
    bars: @Composable BoxScope.() -> Unit,
) = AnimatedVisibility(isShown, Modifier.fillMaxSize().abovePhoto(), enter = fadeIn(), exit = fadeOut()) {
    Box(Modifier.fillMaxSize().systemBarShades().windowInsetsPadding(viewerInsets), content = bars)
}

/** 단추를 숨기면 시스템 막대도 숨는다. 그 자리를 그대로 두어야 사라지는 동안 단추가 움직이지 않는다. */
@OptIn(ExperimentalLayoutApi::class)
private val viewerInsets
    @Composable get() =
        WindowInsets.systemBarsIgnoringVisibility
            .union(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)

/** 흰 사진 위에서도 시각과 배터리, 화면 아래의 시스템 단추의 대비가 4.5:1 을 넘게 그 자리를 어둡게 하고, 그 밖으로 옅어지게 한다. 손짓으로 다니는 기기의 아래에는 깔지 않는다. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Modifier.systemBarShades(): Modifier {
    val shade = MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f)
    val top = WindowInsets.statusBarsIgnoringVisibility
    val bottom = WindowInsets.tappableElementIgnoringVisibility
    return drawBehind {
        fun fading(
            from: Float,
            to: Float,
        ) = Brush.verticalGradient(0f to shade, 1 / SHADE_REACH to shade, 1f to Color.Transparent, startY = from, endY = to)

        val fromTop = top.getTop(this) * SHADE_REACH
        val fromBottom = bottom.getBottom(this) * SHADE_REACH
        if (fromTop > 0) drawRect(fading(0f, fromTop), size = Size(size.width, fromTop))
        if (fromBottom > 0) drawRect(fading(size.height, size.height - fromBottom), topLeft = Offset(0f, size.height - fromBottom))
    }
}

/** 막대 밖으로 옅어지며 이어지는 곳까지가 막대 높이의 몇 배인가. */
private const val SHADE_REACH = 1.75f
