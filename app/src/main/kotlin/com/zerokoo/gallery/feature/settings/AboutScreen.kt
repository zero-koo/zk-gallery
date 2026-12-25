package com.zerokoo.gallery.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.zerokoo.gallery.R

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
        ListItem(
            headlineContent = { Text(stringResource(R.string.app_name)) },
            supportingContent = { Text(stringResource(R.string.version, version)) },
        )
        ListItem(
            headlineContent = { Text(stringResource(R.string.privacy)) },
            supportingContent = { Text(stringResource(R.string.privacy_detail)) },
            modifier = Modifier.clickable(role = Role.Button) { onOpen(SettingsPage.Privacy) },
        )
        ListItem(
            headlineContent = { Text(stringResource(R.string.open_source_licenses)) },
            supportingContent = { Text(stringResource(R.string.open_source_licenses_detail)) },
            modifier = Modifier.clickable(role = Role.Button) { onOpen(SettingsPage.Libraries) },
        )
    }
}

private val PrivacyParts =
    listOf(
        R.string.privacy_kept to R.string.privacy_kept_detail,
        R.string.privacy_map to R.string.privacy_map_detail,
        R.string.privacy_permissions to R.string.privacy_permissions_detail,
        R.string.privacy_sharing to R.string.privacy_sharing_detail,
        R.string.privacy_crash_log to R.string.privacy_crash_log_detail,
        R.string.privacy_capture to R.string.privacy_capture_detail,
        R.string.privacy_store to R.string.privacy_store_detail,
    )

/** 앱이 실제로 하는 일만 적는다. 하는 일을 바꾸면 글도 바꾼다. */
@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    ScrollingPage(stringResource(R.string.privacy), onBack) {
        GroupTitle(stringResource(R.string.privacy_promise))
        BodyText(stringResource(R.string.privacy_promise_detail))
        PrivacyParts.forEach { (title, detail) ->
            GroupTitle(stringResource(title))
            BodyText(stringResource(detail))
        }
    }
}
