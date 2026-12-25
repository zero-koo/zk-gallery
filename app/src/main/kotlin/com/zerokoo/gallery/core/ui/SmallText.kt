package com.zerokoo.gallery.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 격자나 달력의 칸에 적는 글. 칸은 글자 크기를 따라 커지지 않으므로, 넘치면 들어갈 때까지만 줄인다. */
@Composable
fun SmallText(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    FittingText(text, MaterialTheme.typography.labelMedium, modifier, color)
}

/** 한 줄에 들어갈 때까지 줄인다. */
@Composable
fun FittingText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
) = Text(
    text = text,
    color = color,
    style = style,
    textAlign = TextAlign.Center,
    maxLines = 1,
    autoSize = TextAutoSize.StepBased(minFontSize = with(LocalDensity.current) { 8.dp.toSp() }, maxFontSize = style.fontSize),
    modifier = modifier,
)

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

/** 이름을 이보다 작게 적지 않는다. */
private val SmallestName = 9.dp
private val NameStep = 0.5.dp

/** 아이콘 아래에 나란히 적는 [names] 가 모두 [width] 에 들어가는 글자. 모두 같은 크기를 쓴다. 너무 작아야 들어가면 null 이다. */
@Composable
fun sharedNameStyle(
    names: List<String>,
    width: Dp,
): TextStyle? {
    val largest = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(names, largest, measurer, density, width) {
        with(density) {
            generateSequence(largest.fontSize.toDp()) { it - NameStep }
                .takeWhile { it >= SmallestName }
                .map { largest.copy(fontSize = it.toSp()) }
                .firstOrNull { style -> names.all { measurer.measure(it, style, softWrap = false).size.width <= width.toPx() } }
        }
    }
}
