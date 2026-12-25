package com.zerokoo.gallery.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zerokoo.gallery.data.mediastore.AndroidMediaStorePhotoSource
import com.zerokoo.gallery.support.MediaStoreTestHelper
import io.kotest.matchers.collections.shouldNotContain
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import java.io.BufferedReader
import java.io.InputStreamReader

@RunWith(AndroidJUnit4::class)
class ExternalProcessDeleteTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val source = AndroidMediaStorePhotoSource(instr.targetContext)

    @Test
    fun external_shell_delete_is_detected_by_queryRowsForSync() {
        runBlocking {
            val uri = MediaStoreTestHelper.insertTestJpeg(displayName = "zk_ext_delete_${System.nanoTime()}.jpg")
            val id = uri.lastPathSegment!!.toLong()

            // Genuinely cross-process delete via shell.
            val pfd =
                instr.uiAutomation.executeShellCommand(
                    "content delete --uri content://media/external/images/media/$id",
                )
            BufferedReader(InputStreamReader(java.io.FileInputStream(pfd.fileDescriptor))).use { it.readText() }
            pfd.close()

            // Give MediaStore a moment to settle.
            delay(500L)

            val rows = source.queryRowsForSync()!!
            rows.map { it.mediaStoreId } shouldNotContain id
        }
    }
}
