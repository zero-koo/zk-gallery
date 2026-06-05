package com.zerokoo.gallery.data.crash

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CrashHandler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val redactor: CrashRedactor,
) {

    private val logFile: File by lazy {
        File(context.noBackupFilesDir, "crash.log").apply { parentFile?.mkdirs() }
    }

    /** Installs this handler as the Thread default. Called from Application.onCreate. */
    fun install() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                logFile.appendText(formatHeader(thread))
                logFile.appendText(redactor.redact(throwable))
                logFile.appendText("\n---\n")
            } catch (ignored: Throwable) {
                // Crash log is best-effort; never throw from a crash handler.
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    private fun formatHeader(thread: Thread): String {
        val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        return "[$ts] thread=${thread.name} api=${android.os.Build.VERSION.SDK_INT} model=${android.os.Build.MODEL}\n"
    }
}
