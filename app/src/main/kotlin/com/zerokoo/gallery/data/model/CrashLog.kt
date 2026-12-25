package com.zerokoo.gallery.data.model

/** 오류 기록을 켰는지와, 남아 있는 기록. 기록이 없으면 [text] 가 null 이다. */
data class CrashLog(
    val enabled: Boolean,
    val text: String?,
)
