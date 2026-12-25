package com.zerokoo.gallery.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.zerokoo.gallery.core.ui.Progress
import com.zerokoo.gallery.core.ui.currentScreenWidth
import com.zerokoo.gallery.data.model.Density
import com.zerokoo.gallery.data.model.ThemeChoice

private val ThemeChoice.label: Int
    @StringRes get() =
        when (this) {
            ThemeChoice.Device -> R.string.theme_device
            ThemeChoice.Light -> R.string.theme_light
            ThemeChoice.Dark -> R.string.theme_dark
        }

@Composable
fun SettingsScreen(
    onOpen: (SettingsPage) -> Unit,
    onBack: () -> Unit,
    placeSwitch: @Composable () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    LaunchedEffect(viewModel) {
        viewModel.rebuilt.collect { done ->
            snackbar.showSnackbar(resources.getString(if (done) R.string.index_rebuilt else R.string.index_not_rebuilt))
        }
    }
    SettingsContent(
        state = state,
        onChooseTheme = viewModel::choose,
        onChooseDensity = viewModel::choose,
        onRebuildIndex = viewModel::rebuildIndex,
        onSetCrashLogEnabled = viewModel::setCrashLogEnabled,
        onOpenCrashLog = { onOpen(SettingsPage.CrashLog) },
        onBack = onBack,
        placeSwitch = placeSwitch,
        snackbar = snackbar,
    )
}

/** [state] 가 null 이면 아직 읽는 중이다. */
@Composable
fun SettingsContent(
    state: SettingsUiState?,
    onChooseTheme: (ThemeChoice) -> Unit,
    onChooseDensity: (ScreenWidth, Density) -> Unit,
    onRebuildIndex: () -> Unit,
    onSetCrashLogEnabled: (Boolean) -> Unit,
    onOpenCrashLog: () -> Unit,
    onBack: () -> Unit,
    placeSwitch: @Composable () -> Unit,
    snackbar: SnackbarHostState? = null,
) {
    ScrollingPage(stringResource(R.string.settings), onBack, snackbar) {
        if (state == null) return@ScrollingPage

        GroupTitle(stringResource(R.string.theme))
        ChoiceChips(ThemeChoice.entries, state.theme, onChooseTheme) { stringResource(it.label) }

        GroupTitle(stringResource(R.string.grid_columns))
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
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        GroupTitle(stringResource(R.string.photos))
        ListItem(
            headlineContent = { Text(stringResource(R.string.hidden_folders)) },
            supportingContent = { Text(stringResource(R.string.hidden_folders_detail)) },
        )
        RebuildIndex(state.rebuildPercent, onRebuildIndex)

        GroupTitle(stringResource(R.string.map))
        placeSwitch()

        GroupTitle(stringResource(R.string.crash_log))
        CrashLogSwitch(state.crashLog.enabled, hasLog = state.crashLog.text != null, onSetCrashLogEnabled)
        if (state.crashLog.enabled) {
            ListItem(
                headlineContent = { Text(stringResource(R.string.show_crash_log)) },
                supportingContent = { Text(stringResource(R.string.show_crash_log_detail)) },
                modifier = Modifier.clickable(role = Role.Button, onClick = onOpenCrashLog),
            )
        }
    }
}

@Composable
private fun RebuildIndex(
    percent: Int?,
    onRebuild: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(stringResource(R.string.rebuild_index)) },
        supportingContent = {
            Column {
                Text(stringResource(R.string.rebuild_index_detail))
                if (percent != null) {
                    Text(stringResource(R.string.indexing, percent), Modifier.padding(top = 8.dp))
                    Progress(percent, Modifier.padding(top = 4.dp))
                }
            }
        },
        modifier = Modifier.clickable(enabled = percent == null, role = Role.Button, onClick = onRebuild),
    )
}

@Composable
private fun CrashLogSwitch(
    enabled: Boolean,
    hasLog: Boolean,
    onSetEnabled: (Boolean) -> Unit,
) {
    var asking by rememberSaveable { mutableStateOf(false) }
    ListItem(
        headlineContent = { Text(stringResource(R.string.keep_crash_log)) },
        supportingContent = { Text(stringResource(R.string.keep_crash_log_detail)) },
        trailingContent = { Switch(checked = enabled, onCheckedChange = null) },
        modifier = Modifier.toggleable(enabled, role = Role.Switch) { on -> if (!on && hasLog) asking = true else onSetEnabled(on) },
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
                    onSetEnabled(false)
                }) { Text(stringResource(R.string.turn_off)) }
            },
            dismissButton = { CancelButton(close) },
        )
    }
}
