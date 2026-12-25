// 버전은 인자로 받아 견준다. 린트는 SDK_INT 만 알아본다.
@file:Suppress("InlinedApi")

package com.zerokoo.gallery.core.permission

import android.Manifest.permission.READ_EXTERNAL_STORAGE
import android.Manifest.permission.READ_MEDIA_IMAGES
import android.Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
import android.os.Build.VERSION_CODES.TIRAMISU
import android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE

/** 앱이 볼 수 있는 사진의 범위. 상태마다 보이는 화면은 docs/specs/v1.md 의 권한 표에 있다. */
enum class PhotoAccess {
    /** 전체 허용. */
    Full,

    /** 일부 허용. */
    Partial,

    /** 허용 안 함. 앱에서 물을 수 있다. */
    Denied,

    /** 두 번 거절. 시스템이 더 묻지 않으므로 설정에서만 바꿀 수 있다. */
    Refused,
}

/** 기기의 모든 사진을 보는 권한. */
fun fullAccessPermission(apiLevel: Int): String = if (apiLevel >= TIRAMISU) READ_MEDIA_IMAGES else READ_EXTERNAL_STORAGE

/** 한 번에 요청할 권한. 함께 요청해야 시스템이 사진을 고르는 화면을 연다. See docs/adr/0006. */
fun photoPermissions(apiLevel: Int): List<String> =
    buildList {
        add(fullAccessPermission(apiLevel))
        if (apiLevel >= UPSIDE_DOWN_CAKE) add(READ_MEDIA_VISUAL_USER_SELECTED)
    }

/** [refused] 는 요청의 답을 받은 자리에서만 알 수 있다. 권한이 있으면 보지 않는다. */
fun photoAccess(
    apiLevel: Int,
    granted: Set<String>,
    refused: Boolean,
): PhotoAccess =
    when {
        fullAccessPermission(apiLevel) in granted -> PhotoAccess.Full
        apiLevel >= UPSIDE_DOWN_CAKE && READ_MEDIA_VISUAL_USER_SELECTED in granted -> PhotoAccess.Partial
        refused -> PhotoAccess.Refused
        else -> PhotoAccess.Denied
    }
