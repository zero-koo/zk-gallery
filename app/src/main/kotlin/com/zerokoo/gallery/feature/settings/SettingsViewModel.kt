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
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 「광고 없애기」. [price] 는 구글 플레이가 답하기 전이나 이미 샀을 때 null 이다. */
data class RemoveAds(
    val adFree: AdFree,
    val price: String? = null,
)

/** [rebuildPercent] 는 색인을 다시 만드는 동안에만 있다. */
data class SettingsUiState(
    val theme: ThemeChoice,
    val densities: Densities,
    val crashLog: CrashLog,
    val rebuildPercent: Int? = null,
    val removeAds: RemoveAds = RemoveAds(AdFree.Unchecked),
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
                adFree.state.transformLatest { tellPrice(this, it) },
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

        private var buying: Job? = null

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

        fun buyAdFree(activity: Activity) {
            if (buying?.isActive == true) return
            buying = viewModelScope.launch { adFree.buy(activity) }
        }

        fun restoreAdFree() {
            if (buying?.isActive == true) return
            buying = viewModelScope.launch { adFree.restore() }
        }

        /** 산 사람에게는 가격을 묻지 않는다. */
        private suspend fun tellPrice(
            out: FlowCollector<RemoveAds>,
            adFree: AdFree,
        ) {
            out.emit(RemoveAds(adFree))
            if (adFree != AdFree.Owned) this.adFree.price()?.let { out.emit(RemoveAds(adFree, it)) }
        }
    }
