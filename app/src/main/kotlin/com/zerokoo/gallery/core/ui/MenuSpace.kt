package com.zerokoo.gallery.core.ui

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.dp

/** 화면 위에 뜬 메뉴가 아래에서부터 가리는 높이. 목록의 끝과 알림은 이만큼 비켜선다. 메뉴가 없는 곳에서는 0 이다. */
val LocalMenuSpace = compositionLocalOf { 0.dp }
