package com.zerokoo.gallery.app

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import java.util.Collections
import java.util.WeakHashMap

/**
 * 닫힌 액티비티가 새는지 본다. StrictMode 는 액티비티를 닫는 도중에 센다. 그때는 새지 않은 것도 시스템이 아직 붙잡고 있다.
 * - 닫은 뒤의 정리(`ActivityThread.CLEAN_UP_CONTEXT`)는 메인 스레드의 줄에서 기다린다. 줄이 비면 끝나 있다.
 * - `InputMethodManager` 는 다음 창이 초점을 받을 때까지 앞의 창을 붙잡는다.
 *
 * 그래서 StrictMode 가 의심한 뒤 둘이 모두 끝났을 때 다시 본다. 그때도 남은 것은 하나라도 앱이 붙잡은 것이다.
 */
class ClosedActivities(
    application: Application,
    private val onLeak: (List<String>) -> Unit,
) {
    private val activities = Collections.newSetFromMap(WeakHashMap<Activity, Boolean>())

    init {
        application.registerActivityLifecycleCallbacks(
            object : Application.ActivityLifecycleCallbacks {
                override fun onActivityCreated(
                    activity: Activity,
                    savedInstanceState: Bundle?,
                ) {
                    activities += activity
                }

                override fun onActivityStarted(activity: Activity) = Unit

                override fun onActivityResumed(activity: Activity) = Unit

                override fun onActivityPaused(activity: Activity) = Unit

                override fun onActivityStopped(activity: Activity) = Unit

                override fun onActivitySaveInstanceState(
                    activity: Activity,
                    outState: Bundle,
                ) = Unit

                override fun onActivityDestroyed(activity: Activity) = Unit
            },
        )
    }

    /** 메인 스레드에서 부른다. */
    fun checkWhenSettled() {
        Looper.myQueue().addIdleHandler {
            val settled = activities.any { !it.isDestroyed && it.hasWindowFocus() }
            if (settled) reportLeaks()
            !settled
        }
    }

    private fun reportLeaks() {
        collectGarbage()
        val leaked = activities.filter { it.isDestroyed }.map { it.toString() }
        // 줄이 비었을 때 부르는 곳에서 던진 예외는 시스템이 삼킨다.
        if (leaked.isNotEmpty()) Handler(Looper.getMainLooper()).post { onLeak(leaked) }
    }

    @Suppress("ExplicitGarbageCollectionCall") // 아직 치우지 않은 것과 새는 것을 가른다. StrictMode 도 이렇게 센다.
    private fun collectGarbage() {
        System.gc()
        System.runFinalization()
        System.gc()
    }
}
