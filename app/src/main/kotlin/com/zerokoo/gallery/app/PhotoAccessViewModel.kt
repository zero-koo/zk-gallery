package com.zerokoo.gallery.app

import android.app.Application
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import com.zerokoo.gallery.core.permission.PhotoAccess
import com.zerokoo.gallery.core.permission.photoAccess
import com.zerokoo.gallery.core.permission.photoPermissions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 지금의 권한과, 권한이 있는 동안만 사는 화면들의 ViewModel. */
class PhotoAccessViewModel(app: Application) : AndroidViewModel(app), ViewModelStoreOwner {

    override val viewModelStore = ViewModelStore()

    private val _access = MutableStateFlow(read(refused = false))
    val access: StateFlow<PhotoAccess> = _access.asStateFlow()

    /** 안드로이드는 설정에서 권한이 바뀐 것을 알려 주지 않는다. */
    fun refresh() {
        _access.value = read(refused = _access.value == PhotoAccess.Refused)
    }

    fun onAnswer(canAskAgain: Boolean) {
        _access.value = read(refused = !canAskAgain)
    }

    /** 화면이 읽어 둔 사진을 메모리에서 비운다. ViewModel 밖에 사진을 두는 것(#5 의 썸네일 캐시)도 여기서 비운다. */
    fun forgetPhotos() = viewModelStore.clear()

    override fun onCleared() = forgetPhotos()

    private fun read(refused: Boolean): PhotoAccess {
        val granted = photoPermissions(Build.VERSION.SDK_INT)
            .filter { ContextCompat.checkSelfPermission(getApplication(), it) == PERMISSION_GRANTED }
        return photoAccess(Build.VERSION.SDK_INT, granted.toSet(), refused)
    }
}
