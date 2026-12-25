package com.zerokoo.gallery.core.ui

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 아래에 뜨는 메뉴와 단추가 화면의 아래에서 떨어지는 거리. 전체 화면에서 시스템 막대를 숨겨도 그대로라 사라지는 단추가 움직이지 않는다. */
@OptIn(ExperimentalLayoutApi::class)
val floatingBottomMargin: Dp
    @Composable get() = maxOf(20.dp, WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding() + 4.dp)

/** 아이콘 아래에 이름 한 줄이 들어가는 유리의 높이. 기기의 글자가 커지면 함께 커진다. 메뉴와 아래의 단추가 같아야 알림과 목록의 끝이 어느 쪽에도 가리지 않는다. */
val namedIconHeight: Dp @Composable get() = 48.dp + with(LocalDensity.current) { 16.sp.toDp() }
