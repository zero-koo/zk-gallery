package com.zerokoo.gallery.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** 하나를 고르는 칩의 줄. 고른 것만 바탕을 채운다. */
@Composable
fun <T> ChoiceChips(
    choices: List<T>,
    chosen: T,
    onChoose: (T) -> Unit,
    modifier: Modifier = Modifier,
    label: @Composable (T) -> String,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp).selectableGroup(),
    ) {
        choices.forEach { choice ->
            FilterChip(
                selected = choice == chosen,
                onClick = { onChoose(choice) },
                label = { Text(label(choice), style = MaterialTheme.typography.labelLarge) },
                shape = CircleShape,
                border = null,
            )
        }
    }
}
