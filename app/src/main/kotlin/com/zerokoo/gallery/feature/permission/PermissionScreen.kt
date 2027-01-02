package com.zerokoo.gallery.feature.permission

import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.ads.HAS_ADS
import com.zerokoo.gallery.core.ui.Guide
import com.zerokoo.gallery.core.ui.showTagsToOtherApps

/** 볼 수 있는 사진이 허락되지 않았을 때 메뉴와 격자 대신 나오는 화면. */
@Composable
fun PermissionScreen(
    canAsk: Boolean,
    onAllow: () -> Unit,
    onOpenSettings: () -> Unit,
    hasAds: Boolean = HAS_ADS,
) {
    val promise = if (hasAds) R.string.permission_promise_with_ads else R.string.permission_promise
    Surface(Modifier.showTagsToOtherApps(), color = MaterialTheme.colorScheme.surface) {
        Guide(
            message = stringResource(R.string.permission_message),
            detail = stringResource(if (canAsk) promise else R.string.permission_settings_hint),
            action = stringResource(if (canAsk) R.string.permission_allow else R.string.open_settings),
            onAction = if (canAsk) onAllow else onOpenSettings,
            modifier = Modifier.safeDrawingPadding(),
        )
    }
}
