package com.zerokoo.gallery.app

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.zerokoo.gallery.data.repository.AdFreeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 앱이 앞으로 올 때마다 「광고 없애기」를 샀는지 다시 묻는다. 다른 기기에서 사거나 돌려받은 것을 이때 안다. */
class AdFreeCheck
    @Inject
    constructor(
        private val adFree: AdFreeRepository,
    ) : DefaultLifecycleObserver {
        override fun onStart(owner: LifecycleOwner) {
            owner.lifecycleScope.launch(Dispatchers.Default) { adFree.check() }
        }

        fun register() = ProcessLifecycleOwner.get().lifecycle.addObserver(this)
    }
