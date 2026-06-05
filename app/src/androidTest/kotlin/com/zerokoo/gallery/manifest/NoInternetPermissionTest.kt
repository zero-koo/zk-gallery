package com.zerokoo.gallery.manifest

import android.Manifest
import android.content.pm.PackageManager.GET_PERMISSIONS
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.kotest.matchers.collections.shouldNotContain
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NoInternetPermissionTest {

    @Test
    fun installed_package_does_not_request_INTERNET() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val info = context.packageManager.getPackageInfo(context.packageName, GET_PERMISSIONS)
        val declared = info.requestedPermissions?.toList().orEmpty()
        declared shouldNotContain Manifest.permission.INTERNET
    }
}
