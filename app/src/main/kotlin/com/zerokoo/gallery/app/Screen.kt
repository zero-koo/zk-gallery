package com.zerokoo.gallery.app

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState

/** 이 앱의 화면은 모두 이것으로 둔다. 화면이 바뀌는 동안 두 화면이 함께 있어도 누름은 새 화면만 받는다. */
internal inline fun <reified T : Any> NavGraphBuilder.screen(
    navController: NavHostController,
    noinline content: @Composable AnimatedVisibilityScope.(NavBackStackEntry) -> Unit,
) = composable<T> { entry ->
    Box(Modifier.touchedOnlyWhileCurrent(navController, entry), propagateMinConstraints = true) { content(entry) }
}

/**
 * 뒤로 가는 동안에는 떠나는 화면이 새 화면의 위에 있다. Compose 는 위의 화면이 받지 않은 누름만 아래로 보내므로 떠나는 화면을 빈 모양으로 자른다.
 * 잘리면 보이지도 않으니, 그림은 자르기 전에 담아 그 밖에 그린다. 뒤로 가기를 미리 보는 동안에는 아직 떠나지 않은 것이다.
 */
@Composable
internal fun Modifier.touchedOnlyWhileCurrent(
    navController: NavHostController,
    entry: NavBackStackEntry,
): Modifier {
    val current by navController.currentBackStackEntryAsState()
    val hasLeft = current != null && current?.id != entry.id
    val picture = rememberGraphicsLayer()
    return drawWithContent {
        drawContent()
        if (hasLeft) drawLayer(picture)
    }.graphicsLayer {
        clip = hasLeft
        shape = Nowhere
    }.drawWithContent {
        if (hasLeft) picture.record { this@drawWithContent.drawContent() } else drawContent()
    }.pointerInput(navController, entry) {
        // 떠나기 전에 댄 손가락은 뗄 때까지 이 화면의 것이다.
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (navController.currentBackStackEntry?.id != entry.id) event.changes.forEach { it.consume() }
            }
        }
    }
}

private object Nowhere : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ) = Outline.Rectangle(Rect.Zero)
}
