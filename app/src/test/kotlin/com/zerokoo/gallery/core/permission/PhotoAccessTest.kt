package com.zerokoo.gallery.core.permission

import android.Manifest.permission.READ_EXTERNAL_STORAGE
import android.Manifest.permission.READ_MEDIA_IMAGES
import android.Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
import com.zerokoo.gallery.core.permission.PhotoAccess.Denied
import com.zerokoo.gallery.core.permission.PhotoAccess.Full
import com.zerokoo.gallery.core.permission.PhotoAccess.Partial
import com.zerokoo.gallery.core.permission.PhotoAccess.Refused
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.Test

/** docs/specs/v1.md 의 권한 표. */
class PhotoAccessTest {
    private fun check(
        apis: Iterable<Int>,
        granted: Set<String>,
        refused: Boolean,
        expected: PhotoAccess,
    ) = apis.forEach { api ->
        withClue("API $api, $granted, refused=$refused") { photoAccess(api, granted, refused) shouldBe expected }
    }

    @Test
    fun `storage permission is full access up to android 12`() {
        check(30..32, setOf(READ_EXTERNAL_STORAGE), refused = false, Full)
        check(33..36, setOf(READ_EXTERNAL_STORAGE), refused = false, Denied)
    }

    @Test
    fun `images permission is full access from android 13`() {
        check(33..36, setOf(READ_MEDIA_IMAGES), refused = false, Full)
        check(34..36, setOf(READ_MEDIA_IMAGES, READ_MEDIA_VISUAL_USER_SELECTED), refused = false, Full)
    }

    @Test
    fun `picked photos alone are partial access from android 14`() {
        check(34..36, setOf(READ_MEDIA_VISUAL_USER_SELECTED), refused = false, Partial)
        check(30..33, setOf(READ_MEDIA_VISUAL_USER_SELECTED), refused = false, Denied)
    }

    @Test
    fun `without permission the last answer decides between asking and settings`() {
        check(30..36, emptySet(), refused = false, Denied)
        check(30..36, emptySet(), refused = true, Refused)
    }

    @Test
    fun `access given in settings wins over an earlier refusal`() {
        check(30..32, setOf(READ_EXTERNAL_STORAGE), refused = true, Full)
        check(33..36, setOf(READ_MEDIA_IMAGES), refused = true, Full)
        check(34..36, setOf(READ_MEDIA_VISUAL_USER_SELECTED), refused = true, Partial)
    }

    @Test
    fun `asks only for the permissions the android version has`() {
        (30..32).forEach { photoPermissions(it) shouldContainExactly listOf(READ_EXTERNAL_STORAGE) }
        photoPermissions(33) shouldContainExactly listOf(READ_MEDIA_IMAGES)
        (34..36).forEach {
            photoPermissions(it) shouldContainExactly listOf(READ_MEDIA_IMAGES, READ_MEDIA_VISUAL_USER_SELECTED)
        }
    }
}
