package com.zerokoo.gallery.feature.map

import android.Manifest.permission.ACCESS_MEDIA_LOCATION
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.core.app.ActivityCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.permission.PlaceAccess
import com.zerokoo.gallery.core.ui.Guide
import com.zerokoo.gallery.core.ui.openAppSettings

/** 찍은 곳을 켠 동안만 [content] 를 둔다. 아니면 까닭을 보이고, 시작을 눌렀을 때만 권한을 묻고 켠다. */
@Composable
fun PlaceGate(viewModel: PlaceAccessViewModel = hiltViewModel(), content: @Composable () -> Unit) {
    val access by viewModel.access.collectAsStateWithLifecycle()
    val activity = checkNotNull(LocalActivity.current)

    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose {}
    }

    val launcher = rememberLauncherForActivityResult(RequestPermission()) { granted ->
        viewModel.onAnswer(granted, canAskAgain = ActivityCompat.shouldShowRequestPermissionRationale(activity, ACCESS_MEDIA_LOCATION))
    }

    when (access) {
        null -> {}
        PlaceAccess.On -> content()
        PlaceAccess.Off -> PlaceReasonScreen(canAsk = true, onAction = { launcher.launch(ACCESS_MEDIA_LOCATION) })
        PlaceAccess.Refused -> PlaceReasonScreen(canAsk = false, onAction = activity::openAppSettings)
    }
}

/** 찍은 곳을 왜 읽고 어디에 두는지. */
@Composable
fun PlaceReasonScreen(canAsk: Boolean, onAction: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Guide(
            message = stringResource(R.string.place_message),
            detail = stringResource(if (canAsk) R.string.place_promise else R.string.permission_settings_hint),
            action = stringResource(if (canAsk) R.string.place_start else R.string.open_settings),
            onAction = onAction,
        )
    }
}
