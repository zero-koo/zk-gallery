package com.zerokoo.gallery.core.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import kotlinx.coroutines.flow.Flow

/**
 * 전체 화면이 다 덮어 보이지 않는 화면이면 true. 돌아올 때 다시 만들지 않으려고 치우지 않고 둔 것이다.
 * 떠날 때 할 일과 돌아왔을 때 할 일은 화면이 생기고 사라지는 때가 아니라 이것을 보고 한다.
 */
val LocalIsCovered = compositionLocalOf { false }

/** 화면에 알릴 일을 받는다. 덮인 동안에는 알릴 곳이 없어, 돌아올 때까지 받지 않는다. */
@Composable
fun <T> CollectWhileUncovered(
    events: Flow<T>,
    onEvent: (T) -> Unit,
) {
    val isCovered = LocalIsCovered.current
    val now by rememberUpdatedState(onEvent)
    LaunchedEffect(events, isCovered) { if (!isCovered) events.collect { now(it) } }
}

/** 덮인 동안에는 덮일 때의 값에 머문다. 전체 화면이 시스템 바를 숨기고 보일 때마다 뒤의 격자를 다시 놓지 않게 한다. */
@Composable
fun WindowInsets.heldWhileCovered(): WindowInsets {
    if (!LocalIsCovered.current) return this
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    return remember(this, density, direction) {
        Snapshot.withoutReadObservation {
            WindowInsets(getLeft(density, direction), getTop(density), getRight(density, direction), getBottom(density))
        }
    }
}
