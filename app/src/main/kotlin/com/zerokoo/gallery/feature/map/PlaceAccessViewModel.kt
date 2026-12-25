package com.zerokoo.gallery.feature.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zerokoo.gallery.core.permission.PlaceAccess
import com.zerokoo.gallery.core.permission.placeAccess
import com.zerokoo.gallery.data.repository.PlaceRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlaceAccessViewModel
    @Inject
    constructor(
        private val places: PlaceRepository,
    ) : ViewModel() {
        private val permitted = MutableStateFlow(places.isPermitted())
        private val refused = MutableStateFlow(false)

        /** 켰는지 아직 읽지 못했으면 null. */
        val access: StateFlow<PlaceAccess?> =
            combine(places.isOn, permitted, refused, ::placeAccess)
                .stateIn(viewModelScope, SharingStarted.Eagerly, null)

        fun refresh() {
            permitted.value = places.isPermitted()
        }

        /** 권한을 물은 답. 허락했으면 켠다. */
        fun onAnswer(
            granted: Boolean,
            canAskAgain: Boolean,
        ) {
            refresh()
            refused.value = !granted && !canAskAgain
            if (granted) viewModelScope.launch { places.turnOn() }
        }

        fun turnOff() {
            viewModelScope.launch { places.turnOff() }
        }
    }
