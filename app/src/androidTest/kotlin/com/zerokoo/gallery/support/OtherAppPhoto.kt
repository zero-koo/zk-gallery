package com.zerokoo.gallery.support

import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.test.platform.app.InstrumentationRegistry

/** 셸이 만든 사진. 이 앱의 것이 아니어서 권한이 있어야 보이고, 다른 앱처럼 바꾸고 지울 수 있다. */
class OtherAppPhoto private constructor(
    private val path: String,
    val id: Long,
) {
    private val uri = "$IMAGES/$id"

    fun setTrashed(trashed: Boolean) = setFlag("is_trashed", trashed)

    fun setPending(pending: Boolean) = setFlag("is_pending", pending)

    private fun setFlag(
        column: String,
        on: Boolean,
    ) {
        shell("content update --uri $uri --bind $column:i:${if (on) 1 else 0}")
    }

    fun delete() {
        shell("content delete --uri $uri")
        shell("rm -f $path")
    }

    companion object {
        const val IMAGES = "content://media/external/images/media"

        fun create(directory: String = "/storage/emulated/0/Pictures/zk-gallery-tests"): OtherAppPhoto {
            val name = "zk_other_${System.nanoTime()}.png"
            shell("mkdir -p $directory")
            shell("screencap -p $directory/$name")
            return scanned(directory, name)
        }

        /** [own] 과 내용이 같은 사진. */
        fun copyOf(own: Uri): OtherAppPhoto {
            val directory = "/storage/emulated/0/Pictures/zk-gallery-tests"
            val path =
                MediaStoreTestHelper.resolver
                    .query(own, arrayOf(MediaStore.Images.Media.DATA), null, null, null)!!
                    .use { c ->
                        c.moveToFirst()
                        c.getString(0)
                    }
            val name = "zk_other_${System.nanoTime()}.jpg"
            shell("cp $path $directory/$name")
            return scanned(directory, name)
        }

        private fun scanned(
            directory: String,
            name: String,
        ): OtherAppPhoto {
            // API 30 은 스캔하기 전까지 쓰는 중인 사진으로 둔다. /sdcard 로 시작하는 경로는 스캔하지 않는다.
            shell("content call --uri content://media --method scan_file --arg $directory/$name")
            val rows = shell("content query --uri $IMAGES --projection _id:_display_name")
            val id = Regex("""_id=(\d+), _display_name=${Regex.escape(name)}""").find(rows)?.groupValues?.get(1)
            return OtherAppPhoto("$directory/$name", checkNotNull(id) { "셸이 만든 사진이 MediaStore 에 없다: $rows" }.toLong())
        }

        fun shell(command: String): String {
            val output = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
            return ParcelFileDescriptor.AutoCloseInputStream(output).use { it.reader().readText() }
        }
    }
}
