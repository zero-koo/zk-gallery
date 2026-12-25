package com.zerokoo.gallery.core.ui

import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SharePhotoTest {
    private val permissions =
        Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
            Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or Intent.FLAG_GRANT_PREFIX_URI_PERMISSION

    @Test
    fun `the receiving app may only read the photo and not keep it`() {
        val photo = "content://media/external/images/media/7".toUri()
        val chooser = shareIntent(photo, "image/heic")
        val sent = chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)!!

        for (intent in listOf(chooser, sent)) {
            intent.flags and permissions shouldBe Intent.FLAG_GRANT_READ_URI_PERMISSION
            intent.clipData!!.run { itemCount to getItemAt(0).uri } shouldBe (1 to photo)
        }
        sent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java) shouldBe photo
        sent.type shouldBe "image/heic"
    }

    @Test
    fun `many photos are sent together with the same permission`() {
        val photos = (1..3).map { "content://media/external/images/media/$it".toUri() }
        val chooser = shareIntent(photos)
        val sent = chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)!!

        for (intent in listOf(chooser, sent)) {
            intent.flags and permissions shouldBe Intent.FLAG_GRANT_READ_URI_PERMISSION
            intent.clipData!!.run { (0 until itemCount).map { getItemAt(it).uri } } shouldBe photos
        }
        sent.action shouldBe Intent.ACTION_SEND_MULTIPLE
        sent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java) shouldBe photos
    }
}
