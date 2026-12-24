package com.zerokoo.gallery.core.ui

import android.content.Intent
import android.net.Uri
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SharePhotoTest {

    private val permissions = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
        Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or Intent.FLAG_GRANT_PREFIX_URI_PERMISSION

    @Test
    fun `the receiving app may only read the photo and not keep it`() {
        val shared = photo(7L)
        val chooser = shareIntent(shared)
        val sent = chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)!!

        for (intent in listOf(chooser, sent)) {
            intent.flags and permissions shouldBe Intent.FLAG_GRANT_READ_URI_PERMISSION
            intent.clipData!!.run { itemCount to getItemAt(0).uri } shouldBe (1 to shared.contentUri)
        }
        sent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java) shouldBe shared.contentUri
        sent.type shouldBe "image/jpeg"
    }
}
