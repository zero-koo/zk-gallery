package com.zerokoo.gallery.core.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** 얼마나 했는지 보이는 막대. 파랑이 뜻하는 것이 아니라 글의 색을 쓴다. */
@Composable
fun Progress(
    percent: Int,
    modifier: Modifier = Modifier,
) {
    LinearProgressIndicator(
        progress = { percent / 100f },
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.onSurface,
        trackColor = MaterialTheme.colorScheme.outlineVariant,
        drawStopIndicator = {},
    )
}
