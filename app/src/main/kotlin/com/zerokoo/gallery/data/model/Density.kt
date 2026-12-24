package com.zerokoo.gallery.data.model

/** 격자의 한 줄에 놓이는 사진의 수로 고를 수 있는 것. */
enum class Density(val columns: Int) {
    Two(2),
    Three(3),
    Four(4),
    Six(6),
}
