package com.zerokoo.gallery.data.crash

import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.junit.Test
import java.io.FileNotFoundException
import java.io.IOException

class CrashRedactorTest {
    private val redactor = CrashRedactor()

    private val privateTexts =
        listOf(
            "/storage/emulated/0/DCIM/엄마 생신 사진/가족 모임.jpg",
            "content://media/external/file/77?name=비밀",
            "제주도 여행.heic",
            "우리 아기 앨범",
            "Therapy Photos",
            "GPSLatitude=37/1,33/1",
        )

    @Test fun `메시지에 든 이름과 경로는 어떤 모양이어도 남지 않는다`() {
        for (text in privateTexts) {
            val report = redactor.redact(IllegalStateException("Could not read $text (denied)"))
            withClue(report) { text.split(' ', '/').filter { it.length > 1 }.forEach { report shouldNotContain it } }
        }
    }

    @Test fun `원인으로 이어진 오류의 메시지도 남지 않는다`() {
        for (text in privateTexts) {
            val report = redactor.redact(RuntimeException("밖", IOException("가운데 $text", FileNotFoundException(text))))
            withClue(report) { (text.split(' ', '/') + "가운데").filter { it.length > 1 }.forEach { report shouldNotContain it } }
            report shouldContain "java.lang.RuntimeException"
            report shouldContain "java.io.IOException"
            report shouldContain "java.io.FileNotFoundException"
        }
    }

    @Test fun `사진의 숫자 id 는 남긴다`() {
        val report = redactor.redact(FileNotFoundException("content://media/external/images/media/12345 엄마 생신.jpg"))
        report.lines()[1] shouldBe "  photo: 12345"
        report shouldNotContain "content://"
        report shouldNotContain "생신"
    }

    @Test fun `앱과 안드로이드의 스택만 남긴다`() {
        val report =
            redactor.redact(
                RuntimeException().apply {
                    stackTrace =
                        arrayOf(
                            StackTraceElement("com.zerokoo.gallery.data.indexer.PhotoIndexer", "populateIndex", "PhotoIndexer.kt", 42),
                            StackTraceElement("com.vendor.secret.Hook", "vendorMethod", "Hook.java", 7),
                            StackTraceElement("android.app.ActivityThread", "main", "ActivityThread.java", 9),
                        )
                },
            )
        report shouldContain "com.zerokoo.gallery.data.indexer.PhotoIndexer.populateIndex(PhotoIndexer.kt:42)"
        report shouldContain "android.app.ActivityThread.main(ActivityThread.java:9)"
        report shouldNotContain "vendor"
        report shouldNotContain "Hook"
    }

    @Test fun `앱의 스택은 라이브러리 깊숙한 곳에서 죽어도 남는다`() {
        val report =
            redactor.redact(
                RuntimeException().apply {
                    stackTrace = Array(40) { StackTraceElement("coil3.Loader", "step$it", "Loader.kt", it) } +
                        StackTraceElement("com.zerokoo.gallery.app.MainActivity", "onCreate", "MainActivity.kt", 1)
                },
            )
        report shouldContain "com.zerokoo.gallery.app.MainActivity.onCreate"
    }

    @Test(timeout = 5_000L)
    fun `서로를 원인으로 가리키는 오류에서도 끝난다`() {
        val a = RuntimeException()
        val b = IOException(a)
        a.initCause(b)
        redactor.redact(a) shouldContain "java.io.IOException"
    }
}
