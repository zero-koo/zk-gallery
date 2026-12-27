package com.zerokoo.gallery.core.ui

import android.annotation.SuppressLint
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.InternalAnimationApi
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.createDeferredAnimation
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import com.zerokoo.gallery.core.ui.glass.PassingPictures
import com.zerokoo.gallery.core.ui.glass.backdropSource
import com.zerokoo.gallery.core.ui.glass.rememberBackdrop

/** 격자와 전체 화면이 바뀌는 동안. [passing] 은 커지고 작아지는 사진을 그 위의 유리에 비춘다. [opacity] 는 [screen] 이 나타나고 사라지는 만큼이다. */
@OptIn(ExperimentalSharedTransitionApi::class)
class PhotoTransition internal constructor(
    internal val shared: SharedTransitionScope,
    internal val screen: AnimatedVisibilityScope,
    internal val passing: PassingPictures,
    internal val opacity: State<Float>,
)

/**
 * 투명도는 쓰는 곳마다 만들지 않고 여기서 하나만 만든다. 사진이 다 커지기 전에 뒤로 가면 Navigation 이 [screen] 의 상태를 되돌리다 만
 * 채로 남겨, 그 뒤에 만든 것은 0 에서 시작해 움직이지 않는다.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun SharedTransitionScope.photoTransition(
    screen: AnimatedVisibilityScope,
    passing: PassingPictures,
): PhotoTransition {
    val opacity =
        screen.transition.animateFloat({ spring(stiffness = Spring.StiffnessMediumLow) }, "abovePhoto") {
            if (it == EnterExitState.Visible) 1f else 0f
        }
    return PhotoTransition(this, screen, passing, opacity)
}

/** 없으면 사진이 이어지지 않고 화면만 바뀐다. */
val LocalPhotoTransition = compositionLocalOf<PhotoTransition?> { null }

/**
 * 격자의 칸과 전체 화면에서 같은 사진에 주면, 화면이 바뀔 때 한 사진이 커지고 작아지는 것으로 보인다.
 * [isOneImage] 는 그림 하나만 그리는 것이다. 겹쳐 그리는 것이 있으면 false 여야 옅어지는 동안 아래의 것이 비치지 않는다.
 *
 * `sharedBounds` 의 `fadeIn` 을 쓰지 않는다. 그러면 안드로이드가 사진의 크기에 꼭 맞는 층에 그리는데, 프레임마다 크기가 달라
 * 다시 쓰이지 못한 층이 GPU 에 90MB 넘게 쌓이고 10초쯤 남는다.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedPhoto(
    photoId: Long,
    isOneImage: Boolean = false,
): Modifier {
    // 덮인 화면의 칸은 짝을 푼다. 돌아올 때 새로 맺어야 큰 사진의 자리에서부터 작아진다.
    val transition = LocalPhotoTransition.current?.takeUnless { LocalIsCovered.current } ?: return this
    val content = transition.shared.rememberSharedContentState(photoId)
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
    val picture = rememberBackdrop()
    val passing = transition.passing
    DisposableEffect(passing, picture) {
        passing.pictures += picture
        onDispose { passing.pictures -= picture }
    }
    return shared.backdropSource(picture).fade(transition.screen.transition, hasMatch = { content.isMatchFound }, isOneImage)
}

/** 커지고 작아지는 사진이 오버레이에서 놓이는 높이는 0 이다. */
private const val ABOVE_PHOTO = 1f

/** 유리의 그림자가 유리 밖으로 번지는 만큼. 옅어지는 동안 잘리지 않게 한다. */
private val ShadowReach = 48.dp

/**
 * 화면이 바뀌는 동안 커지고 작아지는 사진의 위에 남는다. 사진은 모든 화면의 위에 그려지므로, 붙이지 않은 단추와 제목은
 * 사진에 덮였다가 움직임이 끝날 때 튀어나온다. 거기서는 화면과 함께 옅어지지 않아 같은 빠르기로 스스로 옅어진다.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.abovePhoto(): Modifier {
    val transition = LocalPhotoTransition.current?.takeUnless { LocalIsCovered.current } ?: return this
    val shared = transition.shared
    return with(shared) { renderInSharedTransitionScopeOverlay(ABOVE_PHOTO) { isTransitionActive } }
        .drawWithContent { drawFaded(if (shared.isTransitionActive) transition.opacity.value else 1f, ShadowReach.toPx()) }
}

/**
 * `sharedBounds` 의 `fadeIn`, `fadeOut` 과 같은 때에 같은 빠르기로 옅어진다. 다른 것은 층뿐이다.
 * 이어질 사진을 읽는 동안에는 짝이 없어 그대로 보이고, 짝이 나온 때부터 옅어진다.
 *
 * 라이브러리가 안에서만 쓰라고 막아 둔 `createDeferredAnimation` 을 쓴다. 공개된 `animateFloat` 로는 여닫는 도중의 그림이 달라지고
 * 뒤로 가기를 미리 볼 때 손가락과 어긋난다. Compose 를 올려 이것이 바뀌면 컴파일이나 `ScreenChangeScreenshotTest` 가 실패한다.
 */
@SuppressLint("RestrictedApi")
@OptIn(InternalAnimationApi::class)
@Composable
private fun Modifier.fade(
    transition: Transition<EnterExitState>,
    hasMatch: () -> Boolean,
    isOneImage: Boolean,
): Modifier {
    val fading = transition.createDeferredAnimation(Float.VectorConverter, "sharedPhoto")
    var opacity by remember(fading) { mutableStateOf<State<Float>?>(null) }
    val faded =
        layout { measurable, constraints ->
            if (!isLookingAhead) {
                opacity =
                    if (hasMatch()) {
                        fading.animate({ spring(stiffness = Spring.StiffnessMediumLow) }) { if (it == EnterExitState.Visible) 1f else 0f }
                    } else {
                        null
                    }
            }
            val placeable = measurable.measure(constraints)
            layout(placeable.width, placeable.height) { placeable.place(0, 0) }
        }
    return if (isOneImage) {
        faded.graphicsLayer {
            alpha = opacity?.value ?: 1f
            compositingStrategy = CompositingStrategy.ModulateAlpha
        }
    } else {
        faded.drawWithContent { drawFaded(opacity?.value ?: 1f) }
    }
}

/** 그리는 도중에 만드는 층은 크기를 넉넉한 단위로 올려 잡아, 크기가 조금씩 달라도 다시 쓰인다. */
private fun ContentDrawScope.drawFaded(
    alpha: Float,
    reach: Float = 0f,
) {
    if (alpha >= 1f) return drawContent()
    if (alpha <= 0f) return
    drawIntoCanvas { canvas ->
        canvas.saveLayer(size.toRect().inflate(reach), Paint().also { it.alpha = alpha })
        drawContent()
        canvas.restore()
    }
}
