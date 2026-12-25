package com.zerokoo.gallery.core.ui

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.dp

/** 화면 위에 뜬 메뉴가 아래에서부터 가리는 높이. 목록의 끝과 알림은 이만큼 비켜선다. 메뉴가 없는 곳에서는 0 이다. */
val LocalMenuSpace = compositionLocalOf { 0.dp }

/** 화면이 메뉴에게 내주는 자리. */
enum class MenuRoom {
    /** 화면의 아래 전부. */
    Full,

    /** 오른쪽에 판이 열려 있다. 더보기 단추가 메뉴 옆으로 붙는다. */
    BesidePanel,

    /** 아래에 판이 열려 있다. 메뉴를 보이지 않는다. */
    None,
}
