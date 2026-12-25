package com.zerokoo.gallery.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import com.zerokoo.gallery.core.common.ScreenWidth

/** Material 의 중간 너비. */
private val WideFrom = 600.dp

@Composable
fun currentScreenWidth(): ScreenWidth =
    if (LocalWindowInfo.current.containerDpSize.width < WideFrom) ScreenWidth.Narrow else ScreenWidth.Wide
