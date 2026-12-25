package com.zerokoo.gallery.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 격자나 달력의 칸에 적는 글. 칸은 글자 크기를 따라 커지지 않으므로, 넘치면 들어갈 때까지만 줄인다. */
@Composable
fun SmallText(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val style = MaterialTheme.typography.labelMedium
    Text(
        text = text,
        color = color,
        style = style,
        textAlign = TextAlign.Center,
        maxLines = 1,
        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = style.fontSize),
        modifier = modifier,
    )
}

/** 사진의 밝기를 알 수 없으므로 글 뒤에만 어두운 바탕을 깐다. */
@Composable
fun SmallTextOnPhoto(
    text: String,
    modifier: Modifier = Modifier,
) = SmallText(
    text = text,
    color = Color.White,
    modifier = modifier.background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f)).padding(horizontal = 4.dp),
)
