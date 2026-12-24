package com.zerokoo.gallery.feature.viewer

import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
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
import com.zerokoo.gallery.core.ui.Guide
import com.zerokoo.gallery.core.ui.photoDescription
import kotlinx.coroutines.flow.filterNotNull
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** [onShow] 는 보는 사진이 바뀔 때마다 부른다. 돌아갈 격자가 그 사진의 자리로 간다. */
@Composable
fun ViewerScreen(onShow: (photoId: Long) -> Unit, onBack: () -> Unit, viewModel: ViewerViewModel = hiltViewModel()) {
    val pages by viewModel.pages.collectAsStateWithLifecycle()
    var barsShown by rememberSaveable { mutableStateOf(true) }

    ViewerWindow(barsShown)
    GalleryTheme(darkTheme = true) {
        ViewerContent(
            pages = pages,
            decoder = viewModel.decoder,
            barsShown = barsShown,
            onToggleBars = { barsShown = !barsShown },
            onShow = { viewModel.onShow(it); onShow(it) },
            onBack = onBack,
        )
    }
}

/** 이 화면에 있는 동안만 화면 캡처를 막고, 시스템 막대를 어두운 바탕에 맞춘다. */
@Composable
private fun ViewerWindow(barsShown: Boolean) {
    val activity = LocalActivity.current as ComponentActivity
    DisposableEffect(activity) {
        val transparent = SystemBarStyle.dark(Color.Transparent.toArgb())
        activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        activity.enableEdgeToEdge(transparent, transparent)
        onDispose {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            activity.enableEdgeToEdge()
        }
    }
    DisposableEffect(activity, barsShown) {
        val bars = WindowInsetsControllerCompat(activity.window, activity.window.decorView)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (!barsShown) bars.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { bars.show(WindowInsetsCompat.Type.systemBars()) }
    }
}

/** [pages] 가 null 이면 아직 읽는 중이다. */
@Composable
fun ViewerContent(
    pages: ViewerPages?,
    decoder: PhotoDecoder,
    barsShown: Boolean,
    onToggleBars: () -> Unit,
    onShow: (photoId: Long) -> Unit,
    onBack: () -> Unit,
) {
    var closing by remember { mutableStateOf(false) }
    Surface(color = MaterialTheme.colorScheme.scrim, contentColor = MaterialTheme.colorScheme.onSurface) {
        Box(Modifier.fillMaxSize()) {
            if (pages != null) {
                ViewerPager(pages, decoder, barsShown, onToggleBars, onShow, onClosing = { closing = it }, onBack)
            }
            AnimatedVisibility(barsShown && !closing, Modifier.align(Alignment.TopCenter), enter = fadeIn(), exit = fadeOut()) {
                ViewerTopBar(onBack)
            }
        }
    }
}

@Composable
private fun ViewerPager(
    pages: ViewerPages,
    decoder: PhotoDecoder,
    barsShown: Boolean,
    onToggleBars: () -> Unit,
    onShow: (photoId: Long) -> Unit,
    onClosing: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val latest by rememberUpdatedState(pages)
    // Pager 가 스스로 남기는 것은 자리의 번호라, 앱이 되살아나는 사이에 사진이 바뀌면 다른 사진을 가리킨다.
    var seenId by rememberSaveable { mutableStateOf(pages.pages[pages.current].id) }
    val pager = remember {
        val place = pages.pages.indexOfFirst { it.id == seenId }
        PagerState(currentPage = if (place < 0) pages.current else place) { latest.pages.size }
    }
    KeepPage(pager, pages)
    LaunchedEffect(pager) {
        snapshotFlow { latest.pages.getOrNull(pager.currentPage)?.id }.filterNotNull().collect {
            seenId = it
            onShow(it)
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
        val photo = pages.pages[index].photo
        if (photo == null) {
            Guide(message = stringResource(R.string.photo_gone), action = stringResource(R.string.back), onAction = onBack)
        } else {
            PhotoPage(
                photo = photo,
                description = resources.photoDescription(photo.dateTakenUtc, pages.zone, dates),
                isCurrent = index == pager.settledPage,
                decoder = decoder,
                tapLabel = tapLabel,
                onTap = onToggleBars,
                onClosing = onClosing,
                onClose = onBack,
            )
        }
    }
}

/** 순서가 바뀌어도 보던 장에 남는다. Pager 도 같은 열쇠를 찾지만 가까운 곳만 본다. */
@Composable
private fun KeepPage(pager: PagerState, pages: ViewerPages) {
    val shown = remember { arrayOf(pages) }
    SideEffect {
        val old = shown[0]
        shown[0] = pages
        if (old === pages) return@SideEffect
        val seen = old.pages.getOrNull(pager.currentPage)?.id
        val place = pages.pages.indexOfFirst { it.id == seen }.takeIf { it >= 0 } ?: pages.current
        if (place != pager.currentPage) pager.requestScrollToPage(place)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ViewerTopBar(onBack: () -> Unit) {
    TopAppBar(
        title = {},
        navigationIcon = {
            IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back)) }
        },
        // 흰 사진 위에서도 단추의 대비가 4.5:1 을 넘는 만큼 깐다.
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f), navigationIconContentColor = Color.White),
    )
}
