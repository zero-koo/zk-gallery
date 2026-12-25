package com.zerokoo.gallery.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zerokoo.gallery.core.common.ScreenWidth
import com.zerokoo.gallery.core.common.longEnoughToTell
import com.zerokoo.gallery.data.model.CrashLog
import com.zerokoo.gallery.data.model.Densities
import com.zerokoo.gallery.data.model.Density
import com.zerokoo.gallery.data.model.ThemeChoice
import com.zerokoo.gallery.data.repository.CrashLogRepository
import com.zerokoo.gallery.data.repository.GridSettingsRepository
import com.zerokoo.gallery.data.repository.IndexRepository
import com.zerokoo.gallery.data.repository.ThemeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** [rebuildPercent] 는 색인을 다시 만드는 동안에만 있다. */
data class SettingsUiState(
    val theme: ThemeChoice,
    val densities: Densities,
    val crashLog: CrashLog,
    val rebuildPercent: Int? = null,
)

@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val themes: ThemeRepository,
        private val grid: GridSettingsRepository,
        private val crashLogs: CrashLogRepository,
        private val index: IndexRepository,
    ) : ViewModel() {
        /** 아직 읽지 못했으면 null. */
        val state: StateFlow<SettingsUiState?> =
            combine(themes.theme, grid.densities, crashLogs.log, longEnoughToTell(index.rebuildPercent), ::SettingsUiState)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), initialValue = null)

        private val _rebuilt = Channel<Boolean>(Channel.CONFLATED)

        /** 색인을 다시 만드는 일이 끝날 때마다, 끝까지 만들었는지. */
        val rebuilt: Flow<Boolean> = _rebuilt.receiveAsFlow()

        private var rebuilding: Job? = null

        fun choose(theme: ThemeChoice) {
            viewModelScope.launch { themes.choose(theme) }
        }

        fun choose(
            width: ScreenWidth,
            density: Density,
        ) {
            viewModelScope.launch { grid.setDensity(width, density) }
        }

        fun setCrashLogEnabled(enabled: Boolean) {
            viewModelScope.launch { crashLogs.setEnabled(enabled) }
        }

        fun rebuildIndex() {
            if (rebuilding?.isActive == true) return
            rebuilding = viewModelScope.launch { _rebuilt.send(index.rebuild()) }
        }
    }
