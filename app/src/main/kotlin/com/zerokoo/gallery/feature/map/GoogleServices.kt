package com.zerokoo.gallery.feature.map

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.net.toUri
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailabilityLight
import com.zerokoo.gallery.data.model.PlaceCluster
import java.util.Locale

/** 구글 지도를 만들 수 없는 까닭. */
enum class MapObstacle {
    /** 키 파일 없이 빌드했다. */
    NoKey,
    NoPlayServices,
}

/** 구글과 연결하지 않고 기기 안에서만 본다. */
fun Context.mapObstacle(): MapObstacle? {
    val metaData = packageManager.getApplicationInfo(packageName, PackageManager.GET_META_DATA).metaData
    return when {
        metaData?.getString("com.google.android.geo.API_KEY").isNullOrBlank() -> MapObstacle.NoKey
        !hasPlayServices() -> MapObstacle.NoPlayServices
        else -> null
    }
}

private fun Context.hasPlayServices() =
    GoogleApiAvailabilityLight.getInstance().isGooglePlayServicesAvailable(this) == ConnectionResult.SUCCESS

/** 핀 한 곳을 구글 지도 앱에서 연다. 앱이 없으면 거짓. 사용자가 단추를 눌렀을 때만 부른다. 좌표가 앱 밖으로 나가는 곳은 여기뿐이다. */
fun Context.openGoogleMaps(cluster: PlaceCluster): Boolean {
    val at = String.format(Locale.US, "%.6f,%.6f", cluster.latitude, cluster.longitude)
    val intent = Intent(Intent.ACTION_VIEW, "geo:$at?q=$at".toUri()).setPackage("com.google.android.apps.maps")
    return try {
        startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
