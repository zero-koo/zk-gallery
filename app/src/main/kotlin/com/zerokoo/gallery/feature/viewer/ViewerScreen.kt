package com.zerokoo.gallery.feature.viewer

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.image.PhotoDecoder
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.core.ui.AlbumPicker
import com.zerokoo.gallery.core.ui.Guide
import com.zerokoo.gallery.core.ui.MoreMenu
import com.zerokoo.gallery.core.ui.RemoveFromAlbumDialog
import com.zerokoo.gallery.core.ui.photoDescription
import com.zerokoo.gallery.core.ui.shareIntent
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.model.Photo
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** [onShow] 는 보는 사진이 바뀔 때마다 부른다. 돌아갈 격자가 그 사진의 자리로 간다. */
@Composable
fun ViewerScreen(
    onShow: (photoId: Long) -> Unit,
    onBack: () -> Unit,
    pickAlbum: AlbumPicker,
    viewModel: ViewerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var barsShown by rememberSaveable { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val notTrashed = stringResource(R.string.not_trashed)
    val askToTrash =
        rememberLauncherForActivityResult(StartIntentSenderForResult()) { answer ->
            val allowed = answer.resultCode == Activity.RESULT_OK
            viewModel.onTrashAnswer(allowed)
            if (!allowed) scope.launch { snackbar.showSnackbar(notTrashed) }
        }

    ViewerWindow(barsShown)
    GalleryTheme(darkTheme = true) {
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
            pickAlbum = pickAlbum,
            snackbar = snackbar,
        )
    }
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
 * 이 화면에 있는 동안만 화면 캡처를 막고, 시스템 막대를 어두운 바탕에 맞춘다.
 * enableEdgeToEdge 를 다시 부르면 안 된다. 창의 맨 앞에 뷰를 끼워 넣어, 접고 펴서 이 화면이 바로 다시 만들어질 때 앱의 뷰가 창에 두 번 붙고 액티비티가 샌다.
 */
@Composable
private fun ViewerWindow(barsShown: Boolean) {
    val window = checkNotNull(LocalActivity.current).window
    val bars = remember(window) { WindowInsetsControllerCompat(window, window.decorView) }
    DisposableEffect(window) {
        val (darkStatusIcons, darkNavigationIcons) = bars.isAppearanceLightStatusBars to bars.isAppearanceLightNavigationBars
        val contrast = window.isNavigationBarContrastEnforced
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        bars.isAppearanceLightStatusBars = false
        bars.isAppearanceLightNavigationBars = false
        window.isNavigationBarContrastEnforced = false
        onDispose {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            bars.isAppearanceLightStatusBars = darkStatusIcons
            bars.isAppearanceLightNavigationBars = darkNavigationIcons
            window.isNavigationBarContrastEnforced = contrast
        }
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
    pickAlbum: AlbumPicker,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    var closing by remember { mutableStateOf(false) }
    // 보고 있는 사진. 없어진 사진이면 null 이고, 그때는 뒤로 가기만 있다.
    var seen by remember { mutableStateOf<GridPhoto?>(null) }
    var infoId by rememberSaveable { mutableStateOf<Long?>(null) }
    var addingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var removingId by rememberSaveable { mutableStateOf<Long?>(null) }
    val scope = rememberCoroutineScope()
    val showBars = barsShown && !closing

    Surface(color = MaterialTheme.colorScheme.scrim, contentColor = MaterialTheme.colorScheme.onSurface) {
        Box(Modifier.fillMaxSize()) {
            if (state != null && state.pages.pages.isNotEmpty()) {
                ViewerPager(pages = state.pages, decoder, barsShown, actions, onSee = { seen = it }, onClosing = { closing = it })
            }
            AnimatedVisibility(showBars, Modifier.align(Alignment.TopCenter), enter = fadeIn(), exit = fadeOut()) {
                ViewerTopBar(
                    photo = seen,
                    onBack = actions.onBack,
                    onShare = actions.onShare,
                    onInfo = { infoId = it },
                    onRemoveFromAlbum = actions.onRemoveFromAlbum?.let { { id -> removingId = id } },
                )
            }
            Column(Modifier.align(Alignment.BottomCenter)) {
                SnackbarHost(snackbar)
                AnimatedVisibility(showBars && seen != null, enter = fadeIn(), exit = fadeOut()) {
                    seen?.let { photo ->
                        val id = photo.mediaStoreId
                        ViewerBottomBar(
                            isFavorite = state != null && id in state.favoriteIds,
                            onSetFavorite = { actions.onSetFavorite(id, it) },
                            onAddToAlbum = { addingId = id },
                            onTrash = { actions.onTrash(id) },
                        )
                    }
                }
            }
        }
    }
    if (state != null && state.pages.pages.isEmpty()) LaunchedEffect(Unit) { actions.onBack() }
    addingId?.let { id ->
        pickAlbum(setOf(id)) { added ->
            addingId = null
            if (added != null) scope.launch { snackbar.showSnackbar(added) }
        }
    }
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

@Composable
private fun ViewerPager(
    pages: ViewerPages,
    decoder: PhotoDecoder,
    barsShown: Boolean,
    actions: ViewerActions,
    onSee: (GridPhoto?) -> Unit,
    onClosing: (Boolean) -> Unit,
) {
    val latest by rememberUpdatedState(pages)
    val latestOnSee by rememberUpdatedState(onSee)
    // Pager 가 스스로 남기는 것은 자리의 번호라, 앱이 되살아나는 사이에 사진이 바뀌면 다른 사진을 가리킨다.
    var seenId by rememberSaveable { mutableStateOf(pages.pages[pages.current].id) }
    val pager =
        remember {
            val place = pages.pages.indexOfFirst { it.id == seenId }
            PagerState(currentPage = if (place < 0) pages.current else place) { latest.pages.size }
        }
    val settledId = keepPage(pager, pages)
    LaunchedEffect(pager) {
        snapshotFlow { latest.pages.getOrNull(pager.currentPage) }.filterNotNull().collect { page ->
            seenId = page.id
            latestOnSee(page.photo)
            actions.onShow(page.id)
        }
    }

    val locale = LocalConfiguration.current.locales[0]
    val dates = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale) }
    val resources = LocalResources.current
    val tapLabel = stringResource(if (barsShown) R.string.hide_buttons else R.string.show_buttons)

    HorizontalPager(
        state = pager,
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
                photo = photo,
                description = resources.photoDescription(photo.dateTakenUtc, pages.zone, dates),
                isCurrent = id == settledId,
                decoder = decoder,
                tapLabel = tapLabel,
                onTap = actions.onToggleBars,
                onClosing = onClosing,
                onClose = actions.onBack,
            )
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

/** 흰 사진 위에서도 단추의 대비가 4.5:1 을 넘는 만큼 깐다. */
private val barColor @Composable get() = MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ViewerTopBar(
    photo: GridPhoto?,
    onBack: () -> Unit,
    onShare: (Long) -> Unit,
    onInfo: (Long) -> Unit,
    onRemoveFromAlbum: ((Long) -> Unit)?,
) {
    TopAppBar(
        title = {},
        navigationIcon = { BarButton(R.drawable.ic_back, R.string.back, onBack) },
        actions = {
            if (photo != null) {
                BarButton(R.drawable.ic_share, R.string.share) { onShare(photo.mediaStoreId) }
                BarButton(R.drawable.ic_about, R.string.info) { onInfo(photo.mediaStoreId) }
                if (onRemoveFromAlbum != null) {
                    MoreMenu(R.string.more_actions) { close ->
                        DropdownMenuItem(
                            { Text(stringResource(R.string.remove_from_album)) },
                            onClick = {
                                close()
                                onRemoveFromAlbum(photo.mediaStoreId)
                            },
                        )
                    }
                }
            }
        },
        colors =
            TopAppBarDefaults.topAppBarColors(
                containerColor = barColor,
                navigationIconContentColor = Color.White,
                actionIconContentColor = Color.White,
            ),
    )
}

@Composable
private fun ViewerBottomBar(
    isFavorite: Boolean,
    onSetFavorite: (Boolean) -> Unit,
    onAddToAlbum: () -> Unit,
    onTrash: () -> Unit,
) {
    BottomAppBar(containerColor = barColor, contentColor = Color.White, tonalElevation = 0.dp) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            IconToggleButton(
                checked = isFavorite,
                onCheckedChange = onSetFavorite,
                colors =
                    IconButtonDefaults.iconToggleButtonColors(
                        contentColor = Color.White,
                        checkedContentColor = MaterialTheme.colorScheme.tertiaryFixedDim,
                    ),
            ) {
                Icon(
                    painterResource(if (isFavorite) R.drawable.ic_favorites_selected else R.drawable.ic_favorites),
                    stringResource(R.string.favorites),
                )
            }
            BarButton(R.drawable.ic_add_to_album, R.string.add_to_album, onAddToAlbum)
            BarButton(R.drawable.ic_trash, R.string.move_to_trash, onTrash)
        }
    }
}

@Composable
private fun BarButton(
    @DrawableRes icon: Int,
    @StringRes label: Int,
    onClick: () -> Unit,
) = IconButton(onClick) { Icon(painterResource(icon), stringResource(label)) }
