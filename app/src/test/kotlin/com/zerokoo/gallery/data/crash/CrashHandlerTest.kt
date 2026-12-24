package com.zerokoo.gallery.data.crash

import android.content.Context
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.BuildConfig
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class CrashHandlerTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val log = File(context.noBackupFilesDir, "crash.log")
    private val before = Thread.getDefaultUncaughtExceptionHandler()
    private val passedOn = mutableListOf<Throwable>()

    @Before fun setUp() = Thread.setDefaultUncaughtExceptionHandler { _, e -> passedOn += e }
    @After fun restore() = Thread.setDefaultUncaughtExceptionHandler(before)

    @Test fun `켜지 않으면 기록하지 않고 오류는 그대로 넘긴다`() {
        appStarts()
        val crash = crash()
        log.exists() shouldBe false
        passedOn shouldBe listOf(crash)
    }

    private fun appStarts() = CrashHandler(context, CrashRedactor()).also { it.install() }

    private fun crash() = IllegalStateException("비밀 앨범").also {
        Thread.getDefaultUncaughtExceptionHandler()!!.uncaughtException(Thread("비밀 스레드"), it)
    }
}
