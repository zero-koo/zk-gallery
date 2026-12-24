package com.zerokoo.gallery.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkManager
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.data.indexer.MediaStoreContentObserver
import com.zerokoo.gallery.data.indexer.PhotoIndexWorker
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var mediaStoreObserver: MediaStoreContentObserver

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Kick off the first-launch indexer. WorkManager dedupes via the unique name —
        // if a previous run is in-flight or queued, this is a no-op.
        WorkManager.getInstance(this).enqueueUniqueWork(
            PhotoIndexWorker.UNIQUE_NAME,
            ExistingWorkPolicy.KEEP,
            PhotoIndexWorker.request(),
        )

        setContent {
            GalleryTheme {
                PhotoAccessGate(onAnswer = mediaStoreObserver::schedule) { partialAccess, onRequest ->
                    GalleryApp(partialAccess, onPickPhotos = onRequest)
                }
            }
        }
    }
}
