package com.zerokoo.gallery.app

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.savedstate.compose.LocalSavedStateRegistryOwner
import com.zerokoo.gallery.core.ui.LocalIsCovered

/**
 * Navigation 은 다른 화면이 다 덮은 화면을 치운다. 돌아올 때 격자와 메뉴를 처음부터 만드느라 닫는 움직임이 멈춘다(zk-gallery#80).
 * 그래서 Navigation 에는 자리만 두고, 그 자리의 화면은 [KeptUnder] 로 밖에 둔다.
 */
internal class KeptSlot {
    var held by mutableStateOf<Held?>(null)
        private set
    var isCovered by mutableStateOf(false)
        private set

    class Held(
        val scope: AnimatedVisibilityScope,
        val entry: NavBackStackEntry,
    )

    /** Navigation 의 자리에 둔다. 아무것도 그리지 않고, 자리가 움직이는 때와 주인만 알린다. */
    @Composable
    fun Hold(
        scope: AnimatedVisibilityScope,
        entry: NavBackStackEntry,
    ) {
        remember(scope, entry) {
            isCovered = false
            Held(scope, entry).also { held = it }
        }
        DisposableEffect(Unit) { onDispose { isCovered = true } }
    }
}

/** [slot] 의 화면. NavHost 보다 뒤에 불러야 [slot] 가 돌아온 바로 그 프레임에 함께 움직인다. 그리는 것은 NavHost 의 뒤다. 덮인 동안에는 그리지도 읽히지도 않고, 키보드의 초점은 [instead] 로 간다. */
@Composable
internal fun KeptUnder(
    slot: KeptSlot,
    navController: NavHostController,
    instead: FocusRequester,
    content: @Composable (AnimatedVisibilityScope) -> Unit,
) {
    val held = slot.held ?: return
    val isCovered = slot.isCovered
    CompositionLocalProvider(
        LocalLifecycleOwner provides held.entry,
        LocalViewModelStoreOwner provides held.entry,
        LocalSavedStateRegistryOwner provides held.entry,
        LocalIsCovered provides isCovered,
    ) {
        Box(
            Modifier
                .zIndex(-1f)
                .drawWithContent { if (!isCovered) drawContent() }
                .then(if (isCovered) Modifier.clearAndSetSemantics {} else Modifier)
                .notFocusedWhile(isCovered, instead)
                .onlySeen(navController.hasLeft(held.entry)),
            propagateMinConstraints = true,
        ) {
            content(held.scope)
        }
    }
}

/** 덮이면 안에 있던 초점을 버리고, 새로 들어오는 것은 [instead] 로 돌린다. 거기에 받을 것이 없으면 막는다. */
@Composable
private fun Modifier.notFocusedWhile(
    isCovered: Boolean,
    instead: FocusRequester,
): Modifier {
    val focus = LocalFocusManager.current
    var hasFocus by remember { mutableStateOf(false) }
    LaunchedEffect(isCovered) { if (isCovered && hasFocus) focus.clearFocus() }
    return onFocusChanged { hasFocus = it.hasFocus }
        .focusProperties { onEnter = { if (isCovered && !instead.requestFocus()) cancelFocusChange() } }
        .focusGroup()
}

/** 덮인 동안에는 덮이기 전의 값에 머문다. */
@Composable
internal fun <T> heldWhileCovered(value: T): T {
    var held by remember { mutableStateOf(value) }
    if (!LocalIsCovered.current) held = value
    return held
}
