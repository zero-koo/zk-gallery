package com.zerokoo.gallery.app

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.zerokoo.gallery.data.model.ThemeChoice
import com.zerokoo.gallery.data.repository.ThemeRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** 앱에서 고른 테마로 켜지는 액티비티. */
abstract class ThemedActivity : ComponentActivity() {
    @Suppress("LateinitUsage") // 시스템이 생성자 뒤에 부르는 attachBaseContext 에서 채운다.
    private lateinit var themes: ThemeRepository

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        // Hilt 는 onCreate 에서 채우지만 설정은 그 전에 덮어써야 한다.
        themes = EntryPointAccessors.fromApplication<ThemeEntryPoint>(newBase.applicationContext).themes()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) overrideNightMode()
    }

    /** API 31 부터는 시스템이 한다([ThemeRepository.restore]). */
    private fun overrideNightMode() {
        val chosen = themes.theme.value
        val night =
            when (chosen) {
                ThemeChoice.Device -> Configuration.UI_MODE_NIGHT_UNDEFINED
                ThemeChoice.Light -> Configuration.UI_MODE_NIGHT_NO
                ThemeChoice.Dark -> Configuration.UI_MODE_NIGHT_YES
            }
        // 글자 크기의 처음 값은 1 이다. 0 이어야 기기의 것을 그대로 쓴다.
        applyOverrideConfiguration(
            Configuration().apply {
                uiMode = night
                fontScale = 0f
            },
        )
        lifecycleScope.launch {
            themes.theme.first { it != chosen }
            recreate()
        }
    }

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface ThemeEntryPoint {
        fun themes(): ThemeRepository
    }
}
