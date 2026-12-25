package com.zerokoo.gallery.manifest

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager.GET_PERMISSIONS
import android.security.NetworkSecurityPolicy
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ManifestHardeningTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val packageInfo get() = context.packageManager.getPackageInfo(context.packageName, GET_PERMISSIONS)

    /** 허락한 권한의 목록은 `check*Permissions` 가 정확히 본다. 여기서는 설치된 앱에 없어야 할 것만 다시 본다. */
    @Test
    fun the_installed_app_cannot_know_where_the_device_is_or_write_files() {
        val declared = packageInfo.requestedPermissions?.toList().orEmpty()
        declared shouldContain "android.permission.ACCESS_MEDIA_LOCATION"
        declared shouldNotContain "android.permission.ACCESS_FINE_LOCATION"
        declared shouldNotContain "android.permission.ACCESS_COARSE_LOCATION"
        declared shouldNotContain "android.permission.WRITE_EXTERNAL_STORAGE"
    }

    /** 구글 지도의 주소를 열어 둔 뒤에도 평문은 어디에도 보내지 못한다. */
    @Test
    fun cleartext_is_blocked_even_for_the_map() {
        val policy = NetworkSecurityPolicy.getInstance()
        policy.isCleartextTrafficPermitted shouldBe false
        policy.isCleartextTrafficPermitted("maps.googleapis.com") shouldBe false
    }

    @Test
    fun application_flags_have_backup_disabled() {
        val info = context.applicationInfo
        val allowBackup = info.flags and ApplicationInfo.FLAG_ALLOW_BACKUP != 0
        allowBackup shouldBe false
    }

    @Test
    fun application_disallows_cleartext_traffic() {
        val info = context.applicationInfo
        // FLAG_USES_CLEARTEXT_TRAFFIC is set when cleartext IS permitted. We want it OFF.
        val cleartextOk = info.flags and ApplicationInfo.FLAG_USES_CLEARTEXT_TRAFFIC != 0
        cleartextOk shouldBe false
    }
}
