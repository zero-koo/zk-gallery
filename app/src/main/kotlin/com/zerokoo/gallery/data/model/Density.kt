package com.zerokoo.gallery.data.model

import com.zerokoo.gallery.core.common.ScreenWidth

/** 격자의 한 줄에 놓이는 사진의 수로 고를 수 있는 것. */
enum class Density(val columns: Int) {
    Two(2),
    Three(3),
    Four(4),
    Six(6),
    Eight(8);

    companion object {
        /** 좁은 화면의 여덟 열은 칸이 누르기에 작고 휴지통의 날짜가 들어가지 않는다. */
        fun choices(width: ScreenWidth): List<Density> = when (width) {
            ScreenWidth.Narrow -> entries - Eight
            ScreenWidth.Wide -> entries
        }
    }
}

/** 너비마다 따로 고른 열 수. 처음 값은 접으나 펼치나 사진의 크기가 비슷하게 정했다. */
data class Densities(val narrow: Density = Density.Three, val wide: Density = Density.Six) {
    operator fun get(width: ScreenWidth): Density = when (width) {
        ScreenWidth.Narrow -> narrow
        ScreenWidth.Wide -> wide
    }

    fun with(width: ScreenWidth, density: Density): Densities = when (width) {
        ScreenWidth.Narrow -> copy(narrow = density)
        ScreenWidth.Wide -> copy(wide = density)
    }
}
