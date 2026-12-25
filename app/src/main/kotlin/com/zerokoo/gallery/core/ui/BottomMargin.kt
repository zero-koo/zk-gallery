package com.zerokoo.gallery.core.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 메뉴와 전체 화면의 단추가 화면의 아래에서 떨어지는 거리. */
val floatingBottomMargin: Dp
    @Composable get() = maxOf(20.dp, WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 4.dp)
