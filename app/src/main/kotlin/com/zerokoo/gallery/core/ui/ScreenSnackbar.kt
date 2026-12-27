package com.zerokoo.gallery.core.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

/** 화면 하나의 알림. 접고 펴거나 언어를 바꿔 화면이 다시 만들어져도 남고, 다른 화면으로 가면 사라진다. */
class ScreenSnackbar(
    private val scope: CoroutineScope,
) {
    val host = SnackbarHostState()

    /** 떠 있는 알림이 있으면 그 뒤에 뜬다. */
    fun show(
        text: String,
        duration: SnackbarDuration = SnackbarDuration.Short,
    ) {
        scope.launch { host.showSnackbar(text, duration = duration) }
    }

    private var leaving: Job? = null

    internal fun onScreenShown() {
        leaving?.cancel()
    }

    /** 다른 화면으로 가는 사이에 접으면 [isRecreating] 이어도 이 화면은 돌아오지 않는다. 기다려 보고 지운다. */
    internal fun onScreenGone(isRecreating: Boolean) {
        leaving =
            scope.launch {
                if (isRecreating) delay(5.seconds)
                scope.coroutineContext.cancelChildren()
            }
    }
}

/** 화면의 상태를 내놓는 것이 아니라, 다시 만들어지는 화면보다 [ScreenSnackbar] 를 오래 두는 자리다. */
private class SnackbarViewModel : ViewModel() {
    val snackbar = ScreenSnackbar(viewModelScope)
}

@Composable
fun rememberScreenSnackbar(): ScreenSnackbar {
    val snackbar = viewModel { SnackbarViewModel() }.snackbar
    val activity = LocalActivity.current
    val isCovered = LocalIsCovered.current
    DisposableEffect(snackbar, activity, isCovered) {
        if (!isCovered) snackbar.onScreenShown()
        onDispose { if (!isCovered) snackbar.onScreenGone(isRecreating = activity?.isChangingConfigurations == true) }
    }
    return snackbar
}

/** 앱의 모서리로 둥근 알림. */
@Composable
fun GallerySnackbarHost(
    state: SnackbarHostState,
    modifier: Modifier = Modifier,
) = SnackbarHost(state, modifier.abovePhoto()) { Snackbar(it, shape = MaterialTheme.shapes.large) }
