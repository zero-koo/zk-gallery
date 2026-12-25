package com.zerokoo.gallery.feature.viewer

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.navigation.toRoute
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.image.PhotoDecoder
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.core.ui.ActionBarHeight
import com.zerokoo.gallery.core.ui.GallerySnackbarHost
import com.zerokoo.gallery.core.ui.GlassButton
import com.zerokoo.gallery.core.ui.Guide
import com.zerokoo.gallery.core.ui.PillAction
import com.zerokoo.gallery.core.ui.PillBar
import com.zerokoo.gallery.core.ui.ScreenSnackbar
import com.zerokoo.gallery.core.ui.floatingBottomMargin
import com.zerokoo.gallery.core.ui.glass.backdropSource
import com.zerokoo.gallery.core.ui.glass.rememberBackdrop
import com.zerokoo.gallery.core.ui.rememberScreenSnackbar
import com.zerokoo.gallery.core.ui.shareIntent
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.serialization.Serializable
import javax.inject.Inject

/** [uri] 가 null 이면 열 수 없는 것을 받았다. */
@Serializable
data class BorrowedRoute(
    val uri: String?,
)

@HiltViewModel
class BorrowedPhotoViewModel
    @Inject
    constructor(
        saved: SavedStateHandle,
        val decoder: PhotoDecoder,
    ) : ViewModel() {
        val uri: Uri? = saved.toRoute<BorrowedRoute>().uri?.toUri()
    }

/** 다른 앱이 빌려준 사진 한 장. 이 기기의 사진 목록에 없어 옆 사진, 즐겨찾기, 앨범, 휴지통, 정보가 없다. */
@Composable
fun BorrowedPhotoScreen(
    onBack: () -> Unit,
    viewModel: BorrowedPhotoViewModel = hiltViewModel(),
) {
    var barsShown by rememberSaveable { mutableStateOf(true) }
    val context = LocalContext.current
    val snackbar = rememberScreenSnackbar()
    val notShared = stringResource(R.string.borrowed_not_shared)

    ViewerWindow(barsShown)
    BorrowedPhotoContent(
        uri = viewModel.uri,
        decoder = viewModel.decoder,
        barsShown = barsShown,
        onToggleBars = { barsShown = !barsShown },
        onShare = { uri ->
            try {
                context.startActivity(shareIntent(uri, mimeType = null))
            } catch (_: SecurityException) {
                // 빌린 때가 끝났거나, 다시 빌려주는 것을 그 앱이 막았다.
                snackbar.show(notShared)
            }
        },
        onBack = onBack,
        snackbar = snackbar,
    )
}

@Composable
fun BorrowedPhotoContent(
    uri: Uri?,
    decoder: PhotoDecoder,
    barsShown: Boolean,
    onToggleBars: () -> Unit,
    onShare: (Uri) -> Unit,
    onBack: () -> Unit,
    snackbar: ScreenSnackbar = rememberScreenSnackbar(),
) = Box(Modifier.fillMaxSize()) {
    var closing by remember { mutableStateOf(false) }
    val showBars = barsShown && !closing
    val backdrop = rememberBackdrop()

    Box(Modifier.fillMaxSize().backdropSource(backdrop).background(MaterialTheme.colorScheme.scrim)) {
        GalleryTheme(darkTheme = true) {
            Surface(color = Color.Transparent, contentColor = MaterialTheme.colorScheme.onSurface) {
                if (uri == null) {
                    Guide(message = stringResource(R.string.photo_not_openable), action = stringResource(R.string.back), onAction = onBack)
                } else {
                    PhotoPage(
                        uri = uri,
                        version = 0L,
                        description = stringResource(R.string.borrowed_photo),
                        isCurrent = true,
                        decoder = decoder,
                        tapLabel = stringResource(if (barsShown) R.string.hide_buttons else R.string.show_buttons),
                        onTap = onToggleBars,
                        onClosing = { closing = it },
                        onClose = onBack,
                    )
                }
            }
        }
    }
    ViewerBars(showBars) {
        GlassButton(
            backdrop,
            R.drawable.ic_back,
            stringResource(R.string.back),
            onClick = onBack,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        if (uri != null) {
            PillBar(
                backdrop,
                listOf(PillAction(R.drawable.ic_share, stringResource(R.string.share)) { onShare(uri) }),
                Modifier.align(Alignment.BottomCenter).padding(bottom = floatingBottomMargin),
            )
        }
    }
    val covered = floatingBottomMargin + if (showBars && uri != null) ActionBarHeight else 0.dp
    GallerySnackbarHost(snackbar.host, Modifier.align(Alignment.BottomCenter).padding(bottom = covered))
}
