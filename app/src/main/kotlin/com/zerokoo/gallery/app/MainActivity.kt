package com.zerokoo.gallery.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zerokoo.gallery.core.ads.GoogleAdCanvas
import com.zerokoo.gallery.core.ads.HAS_ADS
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.data.indexer.MediaStoreContentObserver
import com.zerokoo.gallery.data.repository.AdFreeRepository
import com.zerokoo.gallery.feature.albums.AlbumsScreen
import com.zerokoo.gallery.feature.calendar.CalendarScreen
import com.zerokoo.gallery.feature.grid.AlbumScreen
import com.zerokoo.gallery.feature.grid.CoverScreen
import com.zerokoo.gallery.feature.grid.DayScreen
import com.zerokoo.gallery.feature.grid.FavoritesScreen
import com.zerokoo.gallery.feature.grid.GridScreen
import com.zerokoo.gallery.feature.grid.PlaceScreen
import com.zerokoo.gallery.feature.grid.TagScreen
import com.zerokoo.gallery.feature.grid.TrashScreen
import com.zerokoo.gallery.feature.map.MapScreen
import com.zerokoo.gallery.feature.map.PlaceSwitch
import com.zerokoo.gallery.feature.settings.SettingsPages
import com.zerokoo.gallery.feature.viewer.ViewerScreen
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ThemedActivity() {
    @Inject lateinit var mediaStoreObserver: MediaStoreContentObserver

    @Inject lateinit var adFree: AdFreeRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        // Navigation 은 인텐트의 덤을 읽어 화면을 고른다. 다른 앱이 넣은 것이 닿지 않게, 런처가 켠 것으로 바꾼다. See docs/adr/0028.
        intent = Intent.makeMainActivity(componentName)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            GalleryTheme {
                PhotoAccessGate(onAnswer = mediaStoreObserver::schedule) { partialAccess, onRequest ->
                    GalleryApp(
                        photos = { viewedId, onOpen -> GridScreen(partialAccess, onPickPhotos = onRequest, viewedId, onOpen, photoSheets) },
                        calendar = { onOpenDay -> CalendarScreen(onOpenDay) },
                        day = { viewedId, onOpen, onBack -> DayScreen(viewedId, onOpen, onBack, photoSheets) },
                        map = { viewedId, links -> MapScreen(partialAccess, onAnswer = mediaStoreObserver::schedule, viewedId, links) },
                        place = { viewedId, onOpen, onBack -> PlaceScreen(viewedId, onOpen, onBack, photoSheets) },
                        favorites = { viewedId, onOpen, onBack -> FavoritesScreen(viewedId, onOpen, onBack, photoSheets) },
                        trash = { onBack -> TrashScreen(onBack) },
                        albums = { onOpenAlbum, onOpenTag -> AlbumsScreen(onOpenAlbum, onOpenTag) },
                        album = { viewedId, onOpen, links -> AlbumScreen(viewedId, onOpen, links, photoSheets) },
                        tag = { viewedId, onOpen, onBack -> TagScreen(viewedId, onOpen, onBack, photoSheets) },
                        cover = { onBack -> CoverScreen(onBack) },
                        settings = { page, onOpen, onBack ->
                            SettingsPages(page, onOpen, onBack) { PlaceSwitch(partialAccess, onAnswer = mediaStoreObserver::schedule) }
                        },
                        viewer = { onShow, onBack -> ViewerScreen(onShow, onBack, photoSheets) },
                        moreCounts = { hiltViewModel<MoreViewModel>().counts.collectAsStateWithLifecycle().value },
                        adFree = adFree.state.collectAsStateWithLifecycle().value,
                        ad = { slot, shown, modifier -> if (HAS_ADS) GoogleAdCanvas(slot, shown, modifier) },
                    )
                }
            }
        }
    }
}
