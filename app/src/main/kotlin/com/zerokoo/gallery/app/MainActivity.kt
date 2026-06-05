package com.zerokoo.gallery.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkManager
import com.zerokoo.gallery.data.indexer.PhotoIndexWorker
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Kick off the first-launch indexer. WorkManager dedupes via the unique name —
        // if a previous run is in-flight or queued, this is a no-op.
        WorkManager.getInstance(this).enqueueUniqueWork(
            PhotoIndexWorker.UNIQUE_NAME,
            ExistingWorkPolicy.KEEP,
            PhotoIndexWorker.request(),
        )

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Text("zk-gallery — Plan A foundation. UI lands in Plan B.")
                }
            }
        }
    }
}
