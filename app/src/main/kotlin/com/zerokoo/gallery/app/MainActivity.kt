package com.zerokoo.gallery.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.data.indexer.MediaStoreContentObserver
import com.zerokoo.gallery.feature.grid.GridScreen
import com.zerokoo.gallery.feature.viewer.ViewerScreen
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var mediaStoreObserver: MediaStoreContentObserver

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            GalleryTheme {
                PhotoAccessGate(onAnswer = mediaStoreObserver::schedule) { partialAccess, onRequest ->
                    GalleryApp(
                        photos = { viewedId, onOpen -> GridScreen(partialAccess, onPickPhotos = onRequest, viewedId, onOpen) },
                        viewer = { onShow, onBack -> ViewerScreen(onShow, onBack) },
                    )
                }
            }
        }
    }
}
