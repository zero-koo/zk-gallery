package com.zerokoo.gallery.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.ads.HAS_ADS
import com.zerokoo.gallery.core.ui.Group
import com.zerokoo.gallery.core.ui.GroupRow
import com.zerokoo.gallery.core.ui.GroupTitle

@Composable
fun AboutScreen(
    onOpen: (SettingsPage) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val version =
        remember(context) {
            context.packageManager
                .getPackageInfo(context.packageName, 0)
                .versionName
                .orEmpty()
        }
    AboutContent(version, onOpen, onBack)
}

@Composable
fun AboutContent(
    version: String,
    onOpen: (SettingsPage) -> Unit,
    onBack: () -> Unit,
) {
    ScrollingPage(stringResource(R.string.about), onBack) {
        Group(title = null, Modifier.padding(top = 8.dp)) {
            GroupRow(stringResource(R.string.app_name), stringResource(R.string.version, version))
            GroupRow(
                stringResource(R.string.privacy),
                stringResource(R.string.privacy_detail),
                Modifier.clickable(role = Role.Button) { onOpen(SettingsPage.Privacy) },
            )
            GroupRow(
                stringResource(R.string.open_source_licenses),
                stringResource(R.string.open_source_licenses_detail),
                Modifier.clickable(role = Role.Button) { onOpen(SettingsPage.Libraries) },
            )
        }
    }
}

private fun privacyParts(hasAds: Boolean) =
    listOfNotNull(
        R.string.privacy_kept to R.string.privacy_kept_detail,
        R.string.privacy_map to R.string.privacy_map_detail,
        (R.string.privacy_ads to R.string.privacy_ads_detail).takeIf { hasAds },
        (R.string.privacy_purchase to R.string.privacy_purchase_detail).takeIf { hasAds },
        R.string.privacy_permissions to
            if (hasAds) R.string.privacy_permissions_detail_with_ads else R.string.privacy_permissions_detail,
        R.string.privacy_sharing to R.string.privacy_sharing_detail,
        R.string.privacy_crash_log to R.string.privacy_crash_log_detail,
        R.string.privacy_capture to R.string.privacy_capture_detail,
        R.string.privacy_store to R.string.privacy_store_detail,
    )

/** 앱이 실제로 하는 일만 적는다. 하는 일을 바꾸면 글도 바꾼다. */
@Composable
fun PrivacyScreen(
    onBack: () -> Unit,
    hasAds: Boolean = HAS_ADS,
) {
    ScrollingPage(stringResource(R.string.privacy), onBack) {
        GroupTitle(stringResource(R.string.privacy_promise))
        BodyText(stringResource(if (hasAds) R.string.privacy_promise_detail_with_ads else R.string.privacy_promise_detail))
        privacyParts(hasAds).forEach { (title, detail) ->
            GroupTitle(stringResource(title))
            BodyText(stringResource(detail))
        }
    }
}
