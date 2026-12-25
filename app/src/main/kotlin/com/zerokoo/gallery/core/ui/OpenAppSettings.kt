package com.zerokoo.gallery.core.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/** 안드로이드 설정에서 이 앱의 쪽을 연다. 두 번 거절한 권한은 거기서만 바꿀 수 있다. */
fun Context.openAppSettings() =
    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
