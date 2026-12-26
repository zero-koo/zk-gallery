package com.zerokoo.gallery.core.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer

/** 격자와 전체 화면이 바뀌는 동안. */
@OptIn(ExperimentalSharedTransitionApi::class)
class PhotoTransition(
    val shared: SharedTransitionScope,
    val screen: AnimatedVisibilityScope,
)

/** 없으면 사진이 이어지지 않고 화면만 바뀐다. */
val LocalPhotoTransition = compositionLocalOf<PhotoTransition?> { null }

/**
 * 격자의 칸과 전체 화면에서 같은 사진에 주면, 화면이 바뀔 때 한 사진이 커지고 작아지는 것으로 보인다.
 * [isOneImage] 는 그림 하나만 그리는 것이다. 겹쳐 그리는 것이 있으면 false 여야 옅어지는 동안 아래의 것이 비치지 않는다.
 *
 * `sharedBounds` 의 `fadeIn` 을 쓰지 않는다. 그러면 안드로이드가 사진의 크기에 꼭 맞는 층에 그리는데, 프레임마다 크기가 달라
 * 다시 쓰이지 못한 층이 GPU 에 100MB 넘게 쌓이고 10초쯤 남는다.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedPhoto(
    photoId: Long,
    isOneImage: Boolean = false,
): Modifier {
    val transition = LocalPhotoTransition.current ?: return this
    val content = transition.shared.rememberSharedContentState(photoId)
    // 이어질 사진을 읽는 동안에는 짝이 없다. 그동안 칸은 그대로 보이고, 짝이 나온 때부터 옅어진다.
    val fading by transition.screen.transition.animateFloat({ spring(stiffness = Spring.StiffnessMediumLow) }) { state ->
        when (state) {
            EnterExitState.PreEnter -> 0f
            EnterExitState.Visible -> 1f
            EnterExitState.PostExit -> if (content.isMatchFound) 0f else 1f
        }
    }
    val opacity = { if (content.isMatchFound) fading else 1f }
    val shared =
        with(transition.shared) {
            sharedBounds(
                sharedContentState = content,
                animatedVisibilityScope = transition.screen,
                enter = EnterTransition.None,
                exit = ExitTransition.None,
                resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
            )
        }
    return if (isOneImage) {
        shared.graphicsLayer {
            alpha = opacity()
            compositingStrategy = CompositingStrategy.ModulateAlpha
        }
    } else {
        shared.fadedTogether(opacity)
    }
}

/** 그리는 도중에 만드는 층은 크기를 넉넉한 단위로 올려 잡아, 크기가 조금씩 달라도 다시 쓰인다. */
private fun Modifier.fadedTogether(opacity: () -> Float): Modifier =
    drawWithContent {
        val alpha = opacity()
        if (alpha >= 1f) return@drawWithContent drawContent()
        if (alpha <= 0f) return@drawWithContent
        drawIntoCanvas { canvas ->
            canvas.saveLayer(size.toRect(), Paint().also { it.alpha = alpha })
            drawContent()
            canvas.restore()
        }
    }
