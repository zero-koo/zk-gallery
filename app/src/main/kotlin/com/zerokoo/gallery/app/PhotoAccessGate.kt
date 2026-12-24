package com.zerokoo.gallery.app

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.app.ActivityCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zerokoo.gallery.core.permission.PhotoAccess
import com.zerokoo.gallery.core.permission.fullAccessPermission
import com.zerokoo.gallery.core.permission.photoPermissions
import com.zerokoo.gallery.feature.permission.PermissionScreen

/**
 * 볼 수 있는 사진이 있을 때만 [content] 를 둔다. 권한이 모두 꺼지면 [content] 의 ViewModel 까지 버린다.
 * [onAnswer] 는 권한 창이 닫힐 때마다 부른다. 고른 사진만 바뀌면 권한은 그대로라 상태로는 알 수 없다.
 */
@Composable
fun PhotoAccessGate(
    onAnswer: () -> Unit,
    content: @Composable (partialAccess: Boolean, onRequest: () -> Unit) -> Unit,
) {
    val viewModel = viewModel<PhotoAccessViewModel>()
    val access by viewModel.access.collectAsStateWithLifecycle()
    val activity = checkNotNull(LocalActivity.current)

    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose {}
    }

    val launcher = rememberLauncherForActivityResult(RequestMultiplePermissions()) { answer ->
        // 답하기 전에 요청이 끊기면 비어 있다. 거절이 아니다.
        if (answer.isNotEmpty()) {
            viewModel.onAnswer(
                canAskAgain = ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    fullAccessPermission(Build.VERSION.SDK_INT),
                ),
            )
        }
        onAnswer()
    }
    val request = { launcher.launch(photoPermissions(Build.VERSION.SDK_INT).toTypedArray()) }

    when (access) {
        PhotoAccess.Full, PhotoAccess.Partial ->
            CompositionLocalProvider(LocalViewModelStoreOwner provides viewModel) { content(access == PhotoAccess.Partial, request) }

        PhotoAccess.Denied, PhotoAccess.Refused -> {
            LaunchedEffect(viewModel) { viewModel.forgetPhotos() }
            PermissionScreen(
                canAsk = access == PhotoAccess.Denied,
                onAllow = request,
                onOpenSettings = {
                    activity.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", activity.packageName, null),
                        ),
                    )
                },
            )
        }
    }
}
