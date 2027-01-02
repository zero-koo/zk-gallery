package com.zerokoo.gallery.feature.settings

import androidx.activity.compose.LocalActivity
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.common.ScreenWidth
import com.zerokoo.gallery.core.ui.CancelButton
import com.zerokoo.gallery.core.ui.ChoiceChips
import com.zerokoo.gallery.core.ui.Group
import com.zerokoo.gallery.core.ui.GroupRow
import com.zerokoo.gallery.core.ui.Progress
import com.zerokoo.gallery.core.ui.currentScreenWidth
import com.zerokoo.gallery.core.ui.rememberScreenSnackbar
import com.zerokoo.gallery.data.model.AdFree
import com.zerokoo.gallery.data.model.AdFreeNotice
import com.zerokoo.gallery.data.model.Density
import com.zerokoo.gallery.data.model.ThemeChoice
import kotlinx.coroutines.launch

private val ThemeChoice.label: Int
    @StringRes get() =
        when (this) {
            ThemeChoice.Device -> R.string.theme_device
            ThemeChoice.Light -> R.string.theme_light
            ThemeChoice.Dark -> R.string.theme_dark
        }

private val AdFreeNotice.message: Int
    @StringRes get() =
        when (this) {
            AdFreeNotice.Owned -> R.string.ads_removed
            AdFreeNotice.Pending -> R.string.remove_ads_pending
            AdFreeNotice.NotFound -> R.string.purchase_not_found
            AdFreeNotice.NoAnswer -> R.string.store_no_answer
            AdFreeNotice.NotSold -> R.string.remove_ads_not_sold
        }

@Composable
fun SettingsScreen(
    onOpen: (SettingsPage) -> Unit,
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
    placeSwitch: @Composable () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberScreenSnackbar()
    val resources = LocalResources.current
    LaunchedEffect(viewModel) {
        viewModel.rebuilt.collect { done ->
            snackbar.show(resources.getString(if (done) R.string.index_rebuilt else R.string.index_not_rebuilt))
        }
    }
    LaunchedEffect(viewModel) { viewModel.adFreeNotices.collect { snackbar.show(resources.getString(it.message)) } }
    val activity = checkNotNull(LocalActivity.current)
    val scope = rememberCoroutineScope()
    SettingsContent(
        state = state,
        onChooseTheme = viewModel::choose,
        onChooseDensity = viewModel::choose,
        onRebuildIndex = viewModel::rebuildIndex,
        onSwitchCrashLog = viewModel::setCrashLogEnabled,
        onOpenCrashLog = { onOpen(SettingsPage.CrashLog) },
        onBuyAdFree = { scope.launch { viewModel.buyAdFree(activity) } },
        onRestoreAdFree = viewModel::restoreAdFree,
        onBack = onBack,
        snackbar = snackbar.host,
        placeSwitch = placeSwitch,
    )
}

/** [state] 가 null 이면 아직 읽는 중이다. */
@Composable
fun SettingsContent(
    state: SettingsUiState?,
    onChooseTheme: (ThemeChoice) -> Unit,
    onChooseDensity: (ScreenWidth, Density) -> Unit,
    onRebuildIndex: () -> Unit,
    onSwitchCrashLog: (Boolean) -> Unit,
    onOpenCrashLog: () -> Unit,
    onBuyAdFree: () -> Unit,
    onRestoreAdFree: () -> Unit,
    onBack: () -> Unit,
    snackbar: SnackbarHostState? = null,
    placeSwitch: @Composable () -> Unit,
) {
    ScrollingPage(stringResource(R.string.settings), onBack, snackbar) {
        if (state == null) return@ScrollingPage

        Group(stringResource(R.string.theme)) {
            ChoiceChips(ThemeChoice.entries, state.theme, onChooseTheme) { stringResource(it.label) }
        }
        Group(stringResource(R.string.grid_columns)) {
            val width = currentScreenWidth()
            ChoiceChips(Density.choices(width), state.densities[width], { onChooseDensity(width, it) }) {
                stringResource(R.string.columns, it.columns)
            }
            Text(
                text =
                    stringResource(
                        when (width) {
                            ScreenWidth.Narrow -> R.string.grid_columns_narrow
                            ScreenWidth.Wide -> R.string.grid_columns_wide
                        },
                    ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            )
        }
        Group(stringResource(R.string.photos)) {
            GroupRow(stringResource(R.string.hidden_folders), stringResource(R.string.hidden_folders_detail))
            RebuildIndex(state.rebuildPercent, onRebuildIndex)
        }
        Group(stringResource(R.string.map)) { placeSwitch() }
        if (state.removeAds != null) {
            Group(stringResource(R.string.ads)) { RemoveAdsRows(state.removeAds, onBuyAdFree, onRestoreAdFree) }
        }
        Group(stringResource(R.string.crash_log)) {
            CrashLogSwitch(state.crashLog.enabled, hasLog = state.crashLog.text != null, onSwitchCrashLog)
            if (state.crashLog.enabled) {
                GroupRow(
                    stringResource(R.string.show_crash_log),
                    stringResource(R.string.show_crash_log_detail),
                    Modifier.clickable(role = Role.Button, onClick = onOpenCrashLog),
                )
            }
        }
    }
}

@Composable
private fun RemoveAdsRows(
    removeAds: RemoveAds,
    onBuy: () -> Unit,
    onRestore: () -> Unit,
) {
    GroupRow(
        stringResource(R.string.remove_ads),
        stringResource(
            when (removeAds.adFree) {
                AdFree.Unchecked, AdFree.NotOwned -> R.string.remove_ads_detail
                AdFree.Pending -> R.string.remove_ads_pending
                AdFree.Owned, AdFree.NoAds -> R.string.remove_ads_owned
            },
        ),
        if (removeAds.adFree.canBuy) Modifier.clickable(role = Role.Button, onClick = onBuy) else Modifier,
        trailing = removeAds.price?.let { price -> { Text(price, style = MaterialTheme.typography.titleMedium) } },
    )
    if (removeAds.adFree != AdFree.Owned) {
        GroupRow(
            stringResource(R.string.restore_purchase),
            stringResource(R.string.restore_purchase_detail),
            Modifier.clickable(role = Role.Button, onClick = onRestore),
        )
    }
}

@Composable
private fun RebuildIndex(
    percent: Int?,
    onRebuild: () -> Unit,
) {
    GroupRow(
        stringResource(R.string.rebuild_index),
        stringResource(R.string.rebuild_index_detail),
        Modifier.clickable(enabled = percent == null, role = Role.Button, onClick = onRebuild),
    ) {
        if (percent != null) {
            Text(stringResource(R.string.indexing, percent), Modifier.padding(top = 8.dp))
            Progress(percent, Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun CrashLogSwitch(
    enabled: Boolean,
    hasLog: Boolean,
    onSwitch: (Boolean) -> Unit,
) {
    var asking by rememberSaveable { mutableStateOf(false) }
    GroupRow(
        stringResource(R.string.keep_crash_log),
        stringResource(R.string.keep_crash_log_detail),
        Modifier.toggleable(enabled, role = Role.Switch) { on -> if (!on && hasLog) asking = true else onSwitch(on) },
        trailing = { Switch(checked = enabled, onCheckedChange = null) },
    )
    if (asking) {
        val close = { asking = false }
        AlertDialog(
            onDismissRequest = close,
            title = { Text(stringResource(R.string.stop_crash_log_question), style = MaterialTheme.typography.titleLarge) },
            text = { Text(stringResource(R.string.stop_crash_log_detail)) },
            confirmButton = {
                TextButton({
                    close()
                    onSwitch(false)
                }) { Text(stringResource(R.string.turn_off)) }
            },
            dismissButton = { CancelButton(close) },
        )
    }
}
