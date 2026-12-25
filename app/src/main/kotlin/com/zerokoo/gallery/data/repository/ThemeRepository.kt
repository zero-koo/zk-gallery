package com.zerokoo.gallery.data.repository

import com.zerokoo.gallery.data.model.ThemeChoice
import kotlinx.coroutines.flow.StateFlow

interface ThemeRepository {
    /** 첫 화면을 그리기 전에 알아야 하므로 처음 볼 때 디스크에서 바로 읽는다. */
    val theme: StateFlow<ThemeChoice>

    suspend fun choose(theme: ThemeChoice)

    /** 앱을 켤 때 고른 테마를 시스템에 알린다. */
    fun applyToSystem()
}
