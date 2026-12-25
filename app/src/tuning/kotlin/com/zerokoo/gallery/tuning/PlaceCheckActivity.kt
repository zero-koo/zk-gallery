package com.zerokoo.gallery.tuning

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zerokoo.gallery.R
import com.zerokoo.gallery.app.PhotoAccessGate
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.data.indexer.MediaStoreContentObserver
import com.zerokoo.gallery.data.model.MapArea
import com.zerokoo.gallery.data.repository.PlaceRepository
import com.zerokoo.gallery.feature.map.PlaceGate
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 지도 화면이 생기기 전에 찍은 곳을 켜고 끄고 몇 장을 읽었는지 보는 화면. 속도를 잴 때도 쓴다. 이름으로만 연다. */
@AndroidEntryPoint
class PlaceCheckActivity : ComponentActivity() {
    @Inject lateinit var places: PlaceRepository

    @Inject lateinit var mediaStoreObserver: MediaStoreContentObserver

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            GalleryTheme {
                PhotoAccessGate(onAnswer = mediaStoreObserver::schedule) { partialAccess, _ ->
                    PlaceGate(partialAccess, onAnswer = mediaStoreObserver::schedule, viewModel = hiltViewModel(this)) { Places() }
                }
            }
        }
    }

    @Composable
    private fun Places() {
        val photos by remember { places.photosIn(WORLD) }.collectAsStateWithLifecycle(emptyList())
        val percent by places.percent.collectAsStateWithLifecycle(null)
        val scope = rememberCoroutineScope()
        Column(Modifier.safeDrawingPadding()) {
            Text(stringResource(R.string.place_check_count, photos.size))
            percent?.let { Text(stringResource(R.string.place_check_reading, it)) }
            Button(onClick = { scope.launch { places.turnOff() } }) { Text(stringResource(R.string.turn_off)) }
        }
    }

    private companion object {
        val WORLD = MapArea(south = -90.0, west = -180.0, north = 90.0, east = 180.0)
    }
}
