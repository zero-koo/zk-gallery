package com.zerokoo.gallery.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView

/**
 * 다른 앱이 이 창을 덮고 있는 동안 누르는 것을 듣지 않는다. 가려진 채로 되돌릴 수 없는 단추를 누르게 하지 못한다.
 * 대화 상자는 창이 따로라서 대화 상자의 내용 안에서 불러야 한다.
 */
@Composable
fun IgnoreCoveredTouches() {
    val view = LocalView.current
    SideEffect { view.rootView.filterTouchesWhenObscured = true }
}
