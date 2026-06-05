package com.zerokoo.gallery.data.crash

import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.junit.Test
import java.io.FileNotFoundException

class CrashRedactorTest {

    private val redactor = CrashRedactor()

    @Test fun `redacts content media URI in exception message`() {
        val ex = FileNotFoundException("No such file: content://media/external/images/media/12345")
        val redacted = redactor.redact(ex)
        redacted shouldNotContain "content://media/external/images/media/12345"
    }

    @Test fun `preserves exception class FQN`() {
        val ex = FileNotFoundException("anything")
        val redacted = redactor.redact(ex)
        redacted shouldContain "java.io.FileNotFoundException"
    }

    @Test fun `redacts absolute file paths`() {
        val ex = RuntimeException("/storage/emulated/0/DCIM/Camera/IMG_001.jpg permission denied")
        val redacted = redactor.redact(ex)
        redacted shouldNotContain "/storage/emulated/0"
        redacted shouldNotContain "IMG_001.jpg"
    }

    @Test fun `walks the cause chain`() {
        val root = FileNotFoundException("content://media/external/images/media/9999")
        val mid = RuntimeException("decoding failed", root)
        val outer = IllegalStateException("Coil load error", mid)
        val redacted = redactor.redact(outer)
        redacted shouldNotContain "content://media/external/images/media/9999"
    }

    @Test fun `preserves exception class hierarchy in output`() {
        val ex = RuntimeException("Could not read bucket Therapy Photos")
        val redacted = redactor.redact(ex)
        redacted shouldContain "java.lang.RuntimeException"
    }
}
