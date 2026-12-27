package com.zerokoo.gallery.tuning

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.zerokoo.gallery.app.PhotoAccessGate
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.core.ui.PhotoSheets
import com.zerokoo.gallery.core.ui.glass.GlassStyle
import com.zerokoo.gallery.core.ui.glass.GlassTier
import com.zerokoo.gallery.core.ui.glass.LocalGlassStyle
import com.zerokoo.gallery.core.ui.glass.LocalGlassTier
import com.zerokoo.gallery.data.indexer.MediaStoreContentObserver
import com.zerokoo.gallery.feature.grid.GridScreen
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * 기기의 사진 위에서 유리의 세기를 움직여 보는 화면.
 * [EXTRA_GLASS] 가 false 이면 유리 없이 격자만 보인다. 있을 때와 없을 때의 속도를 견줄 때 쓴다.
 */
@AndroidEntryPoint
class GlassTuningActivity : ComponentActivity() {
    @Inject lateinit var mediaStoreObserver: MediaStoreContentObserver

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val hasGlass = intent.getBooleanExtra(EXTRA_GLASS, true)

        setContent {
            val systemDark = isSystemInDarkTheme()
            var dark by rememberSaveable { mutableStateOf(systemDark) }
            var tier by rememberSaveable { mutableStateOf<GlassTier?>(null) }
            GalleryTheme(darkTheme = dark) {
                val initial = if (dark) GlassStyle.Dark else GlassStyle.Light
                var style by remember(initial) { mutableStateOf(initial) }
                CompositionLocalProvider(LocalGlassTier provides tier, LocalGlassStyle provides style) {
                    PhotoAccessGate(onAnswer = mediaStoreObserver::schedule) { partialAccess, onRequest ->
                        GlassSamples(hasGlass) {
                            // 앱에서는 내비게이션이 Hilt 의 ViewModel 을 만든다. 여기에는 없으므로 액티비티가 만든다.
                            CompositionLocalProvider(LocalViewModelStoreOwner provides this) {
                                GridScreen(
                                    partialAccess,
                                    onPickPhotos = onRequest,
                                    viewedId = null,
                                    onOpen = {},
                                    sheets = PhotoSheets({ _, _ -> }, { _, _ -> }),
                                )
                            }
                        }
                        GlassControls(
                            style = style,
                            tier = tier,
                            onStyle = { style = it },
                            onTier = { tier = it },
                            onReset = { style = initial },
                            onSwitchTheme = { dark = !dark },
                        )
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_GLASS = "glass"
    }
}
