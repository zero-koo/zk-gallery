package com.zerokoo.gallery.app

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import com.zerokoo.gallery.core.ui.LocalPhotoTransition

/**
 * [GalleryApp] 의 화면. 화면이 바뀌는 동안 두 화면이 함께 있어도 누름은 새 화면만 받는다.
 * 뒤로 가기를 미리 보는 동안에는 아직 떠난 것이 아니다. 그래서 움직임이 아니라 [navController] 의 지금 화면을 본다.
 */
internal inline fun <reified T : Any> NavGraphBuilder.screen(
    navController: NavHostController,
    noinline content: @Composable AnimatedVisibilityScope.(NavBackStackEntry) -> Unit,
) = composable<T> { entry ->
    val hasLeft = navController.hasLeft(entry)
    val transition = LocalPhotoTransition.current
    CompositionLocalProvider(LocalPhotoTransition provides if (hasLeft) transition?.left() else transition) {
        Box(Modifier.onlySeen(hasLeft), propagateMinConstraints = true) { content(entry) }
    }
}

/** [entry] 가 이제 지금 화면이 아니다. 아직 움직이며 보일 수 있다. */
@Composable
internal fun NavHostController.hasLeft(entry: NavBackStackEntry): Boolean {
    val current by currentBackStackEntryAsState()
    return current != null && current?.id != entry.id
}

/**
 * [onlySeen] 이면 보이기만 하고, 누름은 뒤에 있는 것이 받는다. 뒤로 갈 때는 떠나는 화면이 새 화면의 위에 있다.
 * Compose 는 겹친 것 가운데 맨 위의 하나만 누름을 받게 하므로 빈 모양으로 잘라 닿지 않게 하고, 그림은 담아서 자른 것의 밖에 그린다.
 */
@Composable
internal fun Modifier.onlySeen(onlySeen: Boolean): Modifier {
    val picture = rememberGraphicsLayer()
    return drawWithContent {
        drawContent()
        if (onlySeen) drawLayer(picture)
    }.graphicsLayer {
        clip = onlySeen
        shape = Nowhere
    }.drawWithContent {
        if (onlySeen) picture.record { this@drawWithContent.drawContent() } else drawContent()
    }.pointerInput(onlySeen) {
        // 미리 대고 있던 손가락은 자른 뒤에도 여기로 온다. 뗄 때 단추가 눌리지 않게 없앤다.
        if (onlySeen) awaitPointerEventScope { while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() } }
    }
}

private object Nowhere : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ) = Outline.Rectangle(Rect.Zero)
}
