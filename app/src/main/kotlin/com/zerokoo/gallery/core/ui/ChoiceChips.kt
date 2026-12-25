package com.zerokoo.gallery.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.zerokoo.gallery.R

/** 하나를 고르는 칩의 줄. */
@Composable
fun <T> ChoiceChips(choices: List<T>, chosen: T, onChoose: (T) -> Unit, modifier: Modifier = Modifier, label: @Composable (T) -> String) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp).selectableGroup(),
    ) {
        choices.forEach {
            FilterChip(
                selected = it == chosen,
                onClick = { onChoose(it) },
                label = { Text(label(it)) },
                leadingIcon = if (it != chosen) null else {
                    { Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) }
                },
            )
        }
    }
}
