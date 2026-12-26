package com.zerokoo.gallery.support

import androidx.activity.BackEventCompat

/** 왼쪽 끝에서 [progress] 만큼 끌고 온 뒤로 가기 손짓. */
fun backGesture(progress: Float) = BackEventCompat(touchX = 0f, touchY = 900f, progress = progress, swipeEdge = BackEventCompat.EDGE_LEFT)
