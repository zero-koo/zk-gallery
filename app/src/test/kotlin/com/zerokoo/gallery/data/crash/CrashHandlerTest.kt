package com.zerokoo.gallery.data.crash

import android.content.Context
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.BuildConfig
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.string.shouldStartWith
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

    @Test fun `켜면 허락한 것만 적고, 앱을 다시 켜도 켜져 있다`() {
        appStarts().enabled = true
        setUp() // 앞의 앱이 남긴 처리기를 뗀다.
        appStarts()
        val crash = crash()

        val header = "app=${BuildConfig.VERSION_NAME} model=${Build.MODEL} api=${Build.VERSION.SDK_INT}"
        log.readText().lines().first() shouldBe header
        log.readText().split(header).size shouldBe 2
        log.readText() shouldContain "java.lang.IllegalStateException"
        log.readText() shouldNotContain "비밀"
        passedOn.last() shouldBe crash
    }

    @Test fun `끄면 남아 있던 기록도 지운다`() {
        val handler = appStarts()
        handler.enabled = true
        crash()
        handler.enabled = false
        log.exists() shouldBe false
    }

    @Test fun `묻지 않고 남긴 예전 판의 기록은 앱을 켤 때 지운다`() {
        log.parentFile!!.mkdirs()
        log.writeText("msg: 비밀 앨범")
        appStarts()
        log.exists() shouldBe false
    }

    @Test fun `켤 때마다 죽어도 기록은 공유할 수 있는 크기로 남고, 가장 나중 것이 있다`() {
        appStarts().enabled = true
        log.writeText("app=0.0.1\n---\n".repeat(20_000))
        crash()
        (log.readText().length <= 100_000) shouldBe true
        log.readText() shouldStartWith "app="
        log.readText() shouldContain "java.lang.IllegalStateException"
    }

    private fun appStarts() = CrashHandler(context, CrashRedactor()).also { it.install() }

    private fun crash() =
        IllegalStateException("비밀 앨범").also {
            Thread.getDefaultUncaughtExceptionHandler()!!.uncaughtException(Thread("비밀 스레드"), it)
        }
}
