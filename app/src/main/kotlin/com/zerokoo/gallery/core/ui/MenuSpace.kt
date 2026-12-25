package com.zerokoo.gallery.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner

/** 화면 위에 뜬 메뉴가 아래에서부터 가리는 높이. 목록의 끝과 알림은 이만큼 비켜선다. 메뉴가 없는 곳에서는 0 이다. */
val LocalMenuSpace = compositionLocalOf { 0.dp }

/** 화면이 메뉴에게 내주는 자리. */
enum class MenuRoom {
    /** 화면의 아래 전부. */
    Full,

    /** 오른쪽에 판이 열려 있다. 더보기 단추가 메뉴 옆으로 붙는다. */
    BesidePanel,

    /** 아래에 판이 있거나 사진을 고르는 중이다. 메뉴를 보이지 않는다. */
    None,
}

/** 보이는 화면이 메뉴에게 내줄 자리를 알리는 곳. 화면마다 따로 받는다. */
val LocalOnMenuRoom = staticCompositionLocalOf<(screen: LifecycleOwner, MenuRoom) -> Unit> { { _, _ -> } }

/** 부른 것이 있는 동안 메뉴에게 [room] 만 내준다. 사라지면 돌려준다. */
@Composable
fun GiveMenuRoom(room: MenuRoom) {
    val onRoom = LocalOnMenuRoom.current
    val screen = LocalLifecycleOwner.current
    DisposableEffect(onRoom, screen, room) {
        onRoom(screen, room)
        onDispose { onRoom(screen, MenuRoom.Full) }
    }
}
