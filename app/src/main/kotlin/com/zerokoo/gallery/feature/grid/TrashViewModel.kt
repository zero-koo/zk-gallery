package com.zerokoo.gallery.feature.grid

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zerokoo.gallery.core.common.ScreenWidth
import com.zerokoo.gallery.core.common.TimeProvider
import com.zerokoo.gallery.data.model.Density
import com.zerokoo.gallery.data.repository.GridSettingsRepository
import com.zerokoo.gallery.data.repository.TrashRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@HiltViewModel
class TrashViewModel
    @Inject
    constructor(
        saved: SavedStateHandle,
        trash: TrashRepository,
        private val settings: GridSettingsRepository,
        time: TimeProvider,
    ) : ViewModel() {
        /** 아직 읽지 못했으면 null. 기한은 앱이 떠 있지 않아도 지나므로, 보는 화면이 다시 나타날 때마다 다시 읽는다. */
        val state: StateFlow<GridUiState?> =
            combine(trash.photosFlow(), settings.densities) { (photos, expiresUtc), densities ->
                GridUiState(GridItems(photos), densities, expiresUtc = expiresUtc)
            }.flowOn(Dispatchers.Default)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), initialValue = null)

        private val toScreen = Channel<Int>(Channel.BUFFERED)

        /** 24시간 안에 지워질 사진의 수. 휴지통을 열 때 한 번만 알리고, 없으면 알리지 않는다. */
        val expiringSoon: Flow<Int> = toScreen.receiveAsFlow()

        init {
            if (saved.get<Boolean>(TOLD) != true) {
                viewModelScope.launch {
                    val expires =
                        state
                            .filterNotNull()
                            .first()
                            .expiresUtc.values
                    saved[TOLD] = true
                    val tomorrow = time.nowUtcMillis() + TimeUnit.DAYS.toMillis(1)
                    expires.count { it <= tomorrow }.let { if (it > 0) toScreen.send(it) }
                }
            }
        }

        fun choose(
            width: ScreenWidth,
            density: Density,
        ) {
            viewModelScope.launch { settings.setDensity(width, density) }
        }

        private companion object {
            const val TOLD = "toldExpiringSoon"
        }
    }
