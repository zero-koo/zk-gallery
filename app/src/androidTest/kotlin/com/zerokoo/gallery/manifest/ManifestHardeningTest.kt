package com.zerokoo.gallery.manifest

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager.GET_PERMISSIONS
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ManifestHardeningTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val packageInfo get() = context.packageManager.getPackageInfo(context.packageName, GET_PERMISSIONS)

    @Test
    fun manifest_declares_only_expected_permissions() {
        val declared = packageInfo.requestedPermissions?.toList().orEmpty()
        declared shouldContainAll
            listOf(
                "android.permission.READ_MEDIA_IMAGES",
                "android.permission.READ_MEDIA_VISUAL_USER_SELECTED",
                "android.permission.ACCESS_MEDIA_LOCATION",
            )
        // Critical: must NOT declare INTERNET, the device's location, or write-side.
        declared shouldNotContain "android.permission.INTERNET"
        declared shouldNotContain "android.permission.ACCESS_FINE_LOCATION"
        declared shouldNotContain "android.permission.ACCESS_COARSE_LOCATION"
        declared shouldNotContain "android.permission.WRITE_EXTERNAL_STORAGE"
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
