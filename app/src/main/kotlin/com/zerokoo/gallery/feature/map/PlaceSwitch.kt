package com.zerokoo.gallery.feature.map

import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.permission.PlaceAccess
import com.zerokoo.gallery.core.ui.CancelButton

/** 설정에서 찍은 곳 읽기를 켜고 끄는 줄. 켤 때는 지도에서처럼 까닭을 먼저 보이고, 끄면 읽어 둔 곳을 바로 지운다. */
@Composable
fun PlaceSwitch(
    partialAccess: Boolean,
    onAnswer: () -> Unit,
    viewModel: PlaceAccessViewModel = hiltViewModel(),
) {
    val access by viewModel.access.collectAsStateWithLifecycle()
    val start = rememberPlaceStart(viewModel, partialAccess, onAnswer)
    var asking by rememberSaveable { mutableStateOf(false) }
    val isOn = access == PlaceAccess.On
    ListItem(
        headlineContent = { Text(stringResource(R.string.read_places)) },
        supportingContent = { Text(stringResource(R.string.read_places_detail)) },
        trailingContent = { Switch(checked = isOn, onCheckedChange = null) },
        modifier =
            Modifier.toggleable(isOn, enabled = access != null, role = Role.Switch) { on ->
                if (on) asking = true else viewModel.turnOff()
            },
    )
    if (asking) {
        val close = { asking = false }
        val canAsk = access != PlaceAccess.Refused
        AlertDialog(
            onDismissRequest = close,
            title = { Text(stringResource(R.string.read_places), style = MaterialTheme.typography.titleLarge) },
            text = { Text(placeReason(canAsk, partialAccess)) },
            confirmButton = {
                TextButton({
                    close()
                    start()
                }) { Text(stringResource(if (canAsk) R.string.place_start else R.string.open_settings)) }
            },
            dismissButton = { CancelButton(close) },
        )
    }
}
