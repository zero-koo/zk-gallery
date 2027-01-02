package com.zerokoo.gallery.feature.settings

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zerokoo.gallery.core.common.ScreenWidth
import com.zerokoo.gallery.core.common.longEnoughToTell
import com.zerokoo.gallery.data.model.AdFree
import com.zerokoo.gallery.data.model.AdFreeNotice
import com.zerokoo.gallery.data.model.CrashLog
import com.zerokoo.gallery.data.model.Densities
import com.zerokoo.gallery.data.model.Density
import com.zerokoo.gallery.data.model.ThemeChoice
import com.zerokoo.gallery.data.repository.AdFreeRepository
import com.zerokoo.gallery.data.repository.CrashLogRepository
import com.zerokoo.gallery.data.repository.GridSettingsRepository
import com.zerokoo.gallery.data.repository.IndexRepository
import com.zerokoo.gallery.data.repository.ThemeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import javax.inject.Inject

/** 「광고 없애기」를 파는 자리. [price] 는 구글 플레이가 답하기 전이나 살 수 없을 때 null 이다. */
data class RemoveAds(
    val adFree: AdFree,
    val price: String? = null,
)

/** [rebuildPercent] 는 색인을 다시 만드는 동안에만 있고, [removeAds] 는 광고를 켜지 않고 만든 앱에 없다. */
data class SettingsUiState(
    val theme: ThemeChoice,
    val densities: Densities,
    val crashLog: CrashLog,
    val rebuildPercent: Int? = null,
    val removeAds: RemoveAds?,
)

@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val themes: ThemeRepository,
        private val grid: GridSettingsRepository,
        private val crashLogs: CrashLogRepository,
        private val index: IndexRepository,
        private val adFree: AdFreeRepository,
    ) : ViewModel() {
        /** 아직 읽지 못했으면 null. */
        @OptIn(ExperimentalCoroutinesApi::class)
        val state: StateFlow<SettingsUiState?> =
            combine(
                themes.theme,
                grid.densities,
                crashLogs.log,
                longEnoughToTell(index.rebuildPercent),
                adFree.state.transformLatest { state ->
                    emit(RemoveAds(state).takeIf { state != AdFree.NoAds })
                    if (state.canBuy) adFree.price()?.let { emit(RemoveAds(state, it)) }
                },
            ) { theme, densities, crashLog, percent, removeAds -> SettingsUiState(theme, densities, crashLog, percent, removeAds) }.stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(),
                initialValue = null,
            )

        private val _rebuilt = Channel<Boolean>(Channel.CONFLATED)

        /** 색인을 다시 만드는 일이 끝날 때마다, 끝까지 만들었는지. */
        val rebuilt: Flow<Boolean> = _rebuilt.receiveAsFlow()

        private var rebuilding: Job? = null

        val adFreeNotices: Flow<AdFreeNotice> = adFree.notices

        /** 사기와 되찾기를 거듭 누르면 하나만 한다. */
        private val askingPlay = Mutex()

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

        /** 구글 플레이를 기다리는 동안 닫힌 액티비티를 붙잡지 않게 화면의 코루틴에서 부른다. */
        suspend fun buyAdFree(activity: Activity) = askPlayOnce { adFree.buy(activity) }

        fun restoreAdFree() {
            viewModelScope.launch { askPlayOnce { adFree.restore() } }
        }

        private suspend fun askPlayOnce(ask: suspend () -> Unit) {
            if (!askingPlay.tryLock()) return
            try {
                ask()
            } finally {
                askingPlay.unlock()
            }
        }
    }
