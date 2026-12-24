package com.zerokoo.gallery.data.crash

import android.content.Context
import android.os.Build
import androidx.core.content.edit
import com.zerokoo.gallery.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CrashHandler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val redactor: CrashRedactor,
) {

    private val logFile get() = File(context.noBackupFilesDir, "crash.log")

    /** 앱이 죽는 중에 바로 읽어야 해서 DataStore 가 아니라 SharedPreferences 에 둔다. */
    private val prefs by lazy { context.getSharedPreferences("crash_log", Context.MODE_PRIVATE) }

    /** 사용자가 켠 때만 기록한다. 끄면 남아 있던 기록도 지운다. 바꾸면 디스크에 다 쓸 때까지 기다리므로 메인 스레드에서 바꾸지 않는다. */
    var enabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, false)
        set(value) {
            prefs.edit(commit = true) { putBoolean(KEY_ENABLED, value) }
            if (!value) logFile.delete()
        }

    /** Installs this handler as the Thread default. Called from Application.onCreate. */
    fun install() {
        // 예전 판은 묻지 않고 사진의 이름까지 적었다.
        if (!enabled) logFile.delete()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                if (enabled) logFile.appendText("$HEADER\n${redactor.redact(throwable)}---\n")
            } catch (ignored: Throwable) {
                // Crash log is best-effort; never throw from a crash handler.
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    private companion object {
        const val KEY_ENABLED = "enabled"
        val HEADER = "app=${BuildConfig.VERSION_NAME} model=${Build.MODEL} api=${Build.VERSION.SDK_INT}"
    }
}
