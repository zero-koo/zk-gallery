package com.zerokoo.gallery.app

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.core.ui.AlbumPicker
import com.zerokoo.gallery.data.indexer.MediaStoreContentObserver
import com.zerokoo.gallery.data.model.ThemeChoice
import com.zerokoo.gallery.data.repository.ThemeRepository
import com.zerokoo.gallery.feature.albums.AddToAlbumSheet
import com.zerokoo.gallery.feature.albums.AlbumsScreen
import com.zerokoo.gallery.feature.calendar.CalendarScreen
import com.zerokoo.gallery.feature.grid.AlbumScreen
import com.zerokoo.gallery.feature.grid.CoverScreen
import com.zerokoo.gallery.feature.grid.DayScreen
import com.zerokoo.gallery.feature.grid.FavoritesScreen
import com.zerokoo.gallery.feature.grid.GridScreen
import com.zerokoo.gallery.feature.grid.PlaceScreen
import com.zerokoo.gallery.feature.grid.TrashScreen
import com.zerokoo.gallery.feature.map.MapScreen
import com.zerokoo.gallery.feature.map.PlaceSwitch
import com.zerokoo.gallery.feature.settings.SettingsPages
import com.zerokoo.gallery.feature.viewer.ViewerScreen
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var mediaStoreObserver: MediaStoreContentObserver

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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            GalleryTheme {
                PhotoAccessGate(onAnswer = mediaStoreObserver::schedule) { partialAccess, onRequest ->
                    val pickAlbum: AlbumPicker = { photoIds, onClose -> AddToAlbumSheet(photoIds, onClose) }
                    GalleryApp(
                        photos = { viewedId, onOpen -> GridScreen(partialAccess, onPickPhotos = onRequest, viewedId, onOpen, pickAlbum) },
                        calendar = { onOpenDay -> CalendarScreen(onOpenDay) },
                        day = { viewedId, onOpen, onBack -> DayScreen(viewedId, onOpen, onBack, pickAlbum) },
                        map = { viewedId, links -> MapScreen(partialAccess, onAnswer = mediaStoreObserver::schedule, viewedId, links) },
                        place = { viewedId, onOpen, onBack -> PlaceScreen(viewedId, onOpen, onBack, pickAlbum) },
                        favorites = { viewedId, onOpen, onBack -> FavoritesScreen(viewedId, onOpen, onBack, pickAlbum) },
                        trash = { onBack -> TrashScreen(onBack) },
                        albums = { onOpenAlbum -> AlbumsScreen(onOpenAlbum) },
                        album = { viewedId, onOpen, links -> AlbumScreen(viewedId, onOpen, links, pickAlbum) },
                        cover = { onBack -> CoverScreen(onBack) },
                        settings = { page, onOpen, onBack ->
                            SettingsPages(page, onOpen, onBack) { PlaceSwitch(partialAccess, onAnswer = mediaStoreObserver::schedule) }
                        },
                        viewer = { onShow, onBack -> ViewerScreen(onShow, onBack, pickAlbum) },
                        moreCounts = { hiltViewModel<MoreViewModel>().counts.collectAsStateWithLifecycle().value },
                    )
                }
            }
        }
    }

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface ThemeEntryPoint {
        fun themes(): ThemeRepository
    }
}
