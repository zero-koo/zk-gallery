package com.zerokoo.gallery.feature.map

import android.Manifest.permission.ACCESS_MEDIA_LOCATION
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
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
import com.zerokoo.gallery.core.permission.placePermissions
import com.zerokoo.gallery.core.ui.Guide
import com.zerokoo.gallery.core.ui.openAppSettings

/**
 * 찍은 곳을 켠 동안만 [content] 를 둔다. 아니면 까닭을 보이고, 시작을 눌렀을 때만 권한을 묻고 켠다.
 * [onAnswer] 는 권한 창이 닫힐 때마다 부른다. 일부 허용이면 그 창에서 보이는 사진이 바뀔 수 있다.
 */
@Composable
fun PlaceGate(
    partialAccess: Boolean,
    onAnswer: () -> Unit,
    viewModel: PlaceAccessViewModel = hiltViewModel(),
    content: @Composable () -> Unit,
) {
    val access by viewModel.access.collectAsStateWithLifecycle()
    val activity = checkNotNull(LocalActivity.current)

    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose {}
    }

    val launcher =
        rememberLauncherForActivityResult(RequestMultiplePermissions()) { answer ->
            // 답하기 전에 요청이 끊기면 비어 있다. 거절이 아니다.
            answer[ACCESS_MEDIA_LOCATION]?.let { granted ->
                // 일부 허용이면 안드로이드가 사진을 더 고를지 늘 다시 묻는다.
                val canAskAgain = partialAccess || ActivityCompat.shouldShowRequestPermissionRationale(activity, ACCESS_MEDIA_LOCATION)
                viewModel.onAnswer(granted, canAskAgain)
            }
            onAnswer()
        }

    when (access) {
        null -> {}

        PlaceAccess.On -> {
            content()
        }

        PlaceAccess.Off -> {
            PlaceReasonScreen(canAsk = true, partialAccess) {
                launcher.launch(placePermissions(Build.VERSION.SDK_INT).toTypedArray())
            }
        }

        PlaceAccess.Refused -> {
            PlaceReasonScreen(canAsk = false, partialAccess, onAction = activity::openAppSettings)
        }
    }
}

/** 찍은 곳을 왜 읽고 어디에 두는지. */
@Composable
fun PlaceReasonScreen(
    canAsk: Boolean,
    partialAccess: Boolean,
    onAction: () -> Unit,
) {
    val promise = stringResource(R.string.place_promise)
    val detail =
        when {
            !canAsk -> stringResource(R.string.permission_settings_hint)
            partialAccess -> promise + "\n\n" + stringResource(R.string.place_partial_hint)
            else -> promise
        }
    Surface(color = MaterialTheme.colorScheme.surface) {
        Guide(
            message = stringResource(R.string.place_message),
            detail = detail,
            action = stringResource(if (canAsk) R.string.place_start else R.string.open_settings),
            onAction = onAction,
        )
    }
}
