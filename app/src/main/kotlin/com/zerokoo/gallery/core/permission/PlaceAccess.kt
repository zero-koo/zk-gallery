package com.zerokoo.gallery.core.permission

import android.Manifest.permission.ACCESS_MEDIA_LOCATION

/** 앱이 사진의 찍은 곳을 읽어도 되는지. */
enum class PlaceAccess {
    /** 사용자가 켰고 권한도 있다. */
    On,

    /** 켜지 않았다. 시작을 누르면 권한을 묻는다. */
    Off,

    /** 권한을 거절했고 시스템이 더 묻지 않는다. 설정에서만 바꿀 수 있다. */
    Refused,
}

/**
 * 한 번에 요청할 권한. 일부 허용에서 찍은 곳의 권한만 요청하면 안드로이드가 창도 없이 거절한다.
 * 사진 권한과 함께 요청하면 사진을 더 고를지 묻고, 더 고르지 않아도 허락한다. 전체 허용이면 창이 뜨지 않는다.
 */
fun placePermissions(apiLevel: Int): List<String> = photoPermissions(apiLevel) + ACCESS_MEDIA_LOCATION

/**
 * 권한만으로는 켜지지 않는다. 안드로이드는 사진 권한이 있는 앱에 `ACCESS_MEDIA_LOCATION` 을 창 없이 주므로,
 * 사용자가 까닭을 보고 시작을 눌렀는지([isOn])를 따로 본다. [refused] 는 요청의 답을 받은 자리에서만 알 수 있다.
 */
fun placeAccess(
    isOn: Boolean,
    isPermitted: Boolean,
    refused: Boolean,
): PlaceAccess =
    when {
        isOn && isPermitted -> PlaceAccess.On
        refused && !isPermitted -> PlaceAccess.Refused
        else -> PlaceAccess.Off
    }
