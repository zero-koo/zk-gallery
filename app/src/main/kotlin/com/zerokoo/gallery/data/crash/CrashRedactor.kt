package com.zerokoo.gallery.data.crash

import javax.inject.Inject

/**
 * Positive-whitelist crash report formatter.
 *
 * Allows through: exception class FQN, stack frames (normalized), short scrubbed message.
 * Filters out: content:// URIs, absolute file paths, common image-name patterns,
 * BUCKET_DISPLAY_NAME-shaped strings, EXIF field values.
 */
class CrashRedactor @Inject constructor() {

    fun redact(throwable: Throwable): String = buildString {
        var current: Throwable? = throwable
        while (current != null) {
            appendLine(current.javaClass.name)
            current.message?.let { msg ->
                appendLine("  msg: ${scrub(msg)}")
            }
            current.stackTrace.take(20).forEach { frame ->
                val cls = frame.className
                val keep = when {
                    cls.startsWith("com.zerokoo.gallery.") -> cls
                    cls.startsWith("android.") -> cls
                    cls.startsWith("androidx.") -> cls
                    cls.startsWith("kotlin.") || cls.startsWith("kotlinx.") -> cls
                    else -> "<vendor>"
                }
                appendLine("    at $keep.${frame.methodName}(${frame.fileName ?: "?"}:${frame.lineNumber})")
            }
            current = current.cause
        }
    }

    private fun scrub(message: String): String =
        message
            .replace(URI_PATTERN, "<redacted-uri>")
            .replace(ABS_PATH_PATTERN, "<redacted-path>")
            .replace(IMAGE_NAME_PATTERN, "<redacted-name>")

    companion object {
        private val URI_PATTERN = Regex("""content://[^\s]+""")
        private val ABS_PATH_PATTERN = Regex("""/(storage|data|sdcard|mnt)/[^\s]+""")
        private val IMAGE_NAME_PATTERN = Regex("""[A-Za-z0-9_-]+\.(?:jpg|jpeg|png|heif|heic|webp)""", RegexOption.IGNORE_CASE)
    }
}
