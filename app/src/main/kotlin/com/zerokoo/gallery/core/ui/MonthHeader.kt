package com.zerokoo.gallery.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** 격자와 달력에서 한 달 위에 붙는 제목. */
@Composable
fun MonthHeader(
    name: String,
    background: Color,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    Text(
        text = name,
        style = MaterialTheme.typography.titleMedium,
        color = color,
        modifier =
            modifier
                .fillMaxWidth()
                .background(background)
                // 사진과 날짜마다 날짜를 읽으므로 머리글에는 멈추지 않는다.
                .semantics { hideFromAccessibility() }
                .padding(horizontal = 16.dp, vertical = 12.dp),
    )
}
