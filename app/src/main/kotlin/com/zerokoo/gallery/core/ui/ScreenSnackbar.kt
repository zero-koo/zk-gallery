package com.zerokoo.gallery.core.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.launch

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

    internal fun clear() = scope.coroutineContext.cancelChildren()
}

private class SnackbarViewModel : ViewModel() {
    val snackbar = ScreenSnackbar(viewModelScope)
}

@Composable
fun rememberScreenSnackbar(): ScreenSnackbar {
    val snackbar = viewModel { SnackbarViewModel() }.snackbar
    val activity = LocalActivity.current
    DisposableEffect(snackbar, activity) {
        onDispose { if (activity?.isChangingConfigurations != true) snackbar.clear() }
    }
    return snackbar
}
