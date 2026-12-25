package com.zerokoo.gallery.core.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier

/** 격자와 전체 화면이 바뀌는 동안. */
@OptIn(ExperimentalSharedTransitionApi::class)
class PhotoTransition(
    val shared: SharedTransitionScope,
    val screen: AnimatedVisibilityScope,
)

/** 없으면 사진이 이어지지 않고 화면만 바뀐다. */
val LocalPhotoTransition = compositionLocalOf<PhotoTransition?> { null }

/** 격자의 칸과 전체 화면에서 같은 사진에 주면, 화면이 바뀔 때 한 사진이 커지고 작아지는 것으로 보인다. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedPhoto(photoId: Long): Modifier {
    val transition = LocalPhotoTransition.current ?: return this
    return with(transition.shared) {
        sharedBounds(
            sharedContentState = rememberSharedContentState(photoId),
            animatedVisibilityScope = transition.screen,
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
        )
    }
}
