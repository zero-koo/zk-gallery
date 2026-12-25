package com.zerokoo.gallery.data.repository

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import androidx.core.content.edit
import com.zerokoo.gallery.data.model.ThemeChoice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

/**
 * API 31 부터는 시스템이 앱의 테마를 따로 기억해, 앱이 뜨기 전에 보이는 시작 화면까지 그 색으로 그린다.
 * API 30 에는 그 기능이 없어 액티비티가 [theme] 으로 자기 설정을 덮어쓴다(docs/adr/0019).
 */
class ThemeRepositoryImpl(
    private val context: Context,
) : ThemeRepository {
    /** 잇달아 고르면 고른 차례대로 바꾼다. 섞이면 저장한 테마와 보이는 테마가 달라진다. */
    private val inOrder = Dispatchers.IO.limitedParallelism(1)

    private val prefs by lazy { context.getSharedPreferences("theme", Context.MODE_PRIVATE) }

    private val _theme by lazy {
        val saved = prefs.getString(KEY, null)
        MutableStateFlow(ThemeChoice.entries.firstOrNull { it.name == saved } ?: ThemeChoice.Device)
    }
    override val theme: StateFlow<ThemeChoice> get() = _theme

    override suspend fun choose(theme: ThemeChoice) =
        withContext(inOrder) {
            prefs.edit(commit = true) { putString(KEY, theme.name) }
            _theme.value = theme
            applyToSystem()
        }

    override fun applyToSystem() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        context.getSystemService(UiModeManager::class.java).setApplicationNightMode(
            when (theme.value) {
                ThemeChoice.Device -> UiModeManager.MODE_NIGHT_AUTO
                ThemeChoice.Light -> UiModeManager.MODE_NIGHT_NO
                ThemeChoice.Dark -> UiModeManager.MODE_NIGHT_YES
            },
        )
    }

    private companion object {
        const val KEY = "theme"
    }
}
