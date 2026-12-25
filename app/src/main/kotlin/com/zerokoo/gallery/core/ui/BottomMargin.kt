package com.zerokoo.gallery.core.ui

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 메뉴와 전체 화면의 단추가 화면의 아래에서 떨어지는 거리. 전체 화면에서 시스템 막대를 숨겨도 그대로라 사라지는 단추가 움직이지 않는다. */
@OptIn(ExperimentalLayoutApi::class)
val floatingBottomMargin: Dp
    @Composable get() = maxOf(20.dp, WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding() + 4.dp)
