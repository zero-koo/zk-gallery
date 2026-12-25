package com.zerokoo.gallery.feature.map

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.zerokoo.gallery.data.model.MapArea
import com.zerokoo.gallery.data.model.PlaceClusters
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.tan

/**
 * 구글 지도 대신 두는 가짜. 길만 그린 바탕에 앱의 핀을 진짜 지도와 같은 셈으로 놓는다.
 * [zoom] 을 바꾸면 지도를 키운 것과 같다. [loads] 가 거짓이면 지도를 받지 못한 것이다.
 */
@Composable
fun FakeMap(
    drawing: MapDrawing,
    modifier: Modifier,
    zoom: Float,
    loads: Boolean = true,
) {
    val context = LocalContext.current
    val pictures = remember { PinPictures(context, drawing.label) }
    val dark = isSystemInDarkTheme()
    LaunchedEffect(zoom) { drawing.onMove(Viewport(MapArea(-90.0, -180.0, 90.0, 180.0), PlaceClusters.levelOf(zoom))) }
    LaunchedEffect(loads) { drawing.onDrawn(loads) }
    BoxWithConstraints(
        modifier
            .background(if (dark) Color(0xFF1B222C) else Color(0xFFF1F3F6))
            .drawBehind {
                val road = if (dark) Color(0xFF3A4350) else Color.White
                val step = 60.dp.toPx()
                for (i in -20..40) drawLine(road, Offset(i * step, 0f), Offset(i * step + size.height * 0.3f, size.height), 5.dp.toPx())
                for (i in 0..30) drawLine(road, Offset(0f, i * step), Offset(size.width, (i - 2) * step), 5.dp.toPx())
            }.pointerInput(Unit) { detectTapGestures { drawing.onPickNothing() } },
    ) {
        val pins = drawing.pins ?: return@BoxWithConstraints
        val world = 256.0 * 2.0.pow(zoom.toDouble())
        val middle = mercator((drawing.start.south + drawing.start.north) / 2, (drawing.start.west + drawing.start.east) / 2)
        val density = LocalDensity.current.density
        val centerX = (constraints.maxWidth - drawing.covered.calculateRightPadding(LayoutDirection.Ltr).value * density) / 2
        pins.shown.sortedBy { it.count }.forEach { cluster ->
            val look = PinLook(cluster, cluster.cover.mediaStoreId == drawing.selectedPhotoId)
            key(look) {
                val picture = produceState<PinPicture?>(null, look) { value = pictures.whole(look) }.value ?: return@key
                val (x, y) = mercator(cluster.latitude, cluster.longitude)
                val at =
                    IntOffset(
                        (centerX + (x - middle.first) * world * density - picture.bitmap.width / 2).roundToInt(),
                        (constraints.maxHeight * 0.42 + (y - middle.second) * world * density - picture.bitmap.height * picture.tip)
                            .roundToInt(),
                    )
                Image(
                    picture.bitmap.asImageBitmap(),
                    contentDescription = drawing.describe(cluster),
                    modifier = Modifier.offset { at }.clickable { drawing.onPick(cluster) },
                )
            }
        }
        // 구글의 로고가 놓이는 자리다. 메뉴와 판에 가리면 안 된다.
        Box(Modifier.align(Alignment.BottomStart).padding(drawing.covered).padding(6.dp)) {
            Text("logo", color = if (dark) Color.White else Color.Black)
        }
    }
}

private fun mercator(
    latitude: Double,
    longitude: Double,
): Pair<Double, Double> {
    val angle = latitude * PI / 180
    return (longitude + 180) / 360 to (1 - ln(tan(angle) + 1 / cos(angle)) / PI) / 2
}
