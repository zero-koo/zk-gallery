package com.zerokoo.gallery.data.repository

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import com.zerokoo.gallery.data.crash.CrashHandler
import com.zerokoo.gallery.data.crash.CrashRedactor
import com.zerokoo.gallery.data.model.CrashLog
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class CrashLogRepositoryImplTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val file = File(context.noBackupFilesDir, "crash.log").apply { parentFile!!.mkdirs() }

    private fun appStarts() = CrashLogRepositoryImpl(CrashHandler(context, CrashRedactor()))

    @Test fun `처음에는 꺼져 있고, 켠 것은 다음에 켜도 남는다`() =
        runTest {
            appStarts().log.first() shouldBe CrashLog(enabled = false, text = null)
            appStarts().setEnabled(true)
            appStarts().log.first() shouldBe CrashLog(enabled = true, text = null)
        }

    @Test fun `끄면 남아 있던 기록이 지워지고 보던 화면도 바뀐다`() =
        runTest {
            appStarts().setEnabled(true)
            file.writeText("기록")
            val crashLogs = appStarts()
            crashLogs.log.test {
                awaitItem() shouldBe CrashLog(enabled = true, text = "기록")
                crashLogs.setEnabled(false)
                awaitItem() shouldBe CrashLog(enabled = false, text = null)
            }
            file.exists() shouldBe false
        }
}
