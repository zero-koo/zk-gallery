package com.zerokoo.gallery.app

import android.app.Activity
import android.os.Handler
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class ClosedActivitiesTest {
    private val reported = mutableListOf<String>()
    private val closed = ClosedActivities(ApplicationProvider.getApplicationContext()) { reported += it }
    private val mainLooper = shadowOf(Looper.getMainLooper())
    private val held = mutableListOf<Activity>()

    private fun open() = Robolectric.buildActivity(Activity::class.java).setup().windowFocusChanged(true)

    private fun openAndClose(): Activity = open().apply { close() }.get()

    @Test fun an_activity_the_main_thread_has_yet_to_let_go_is_not_a_leak() {
        held += openAndClose()
        open()
        closed.checkWhenSettled()
        Handler(Looper.getMainLooper()).post { held.clear() }

        mainLooper.idle()

        reported.shouldBeEmpty()
    }

    @Test fun even_one_activity_held_after_the_cleanup_is_a_leak() {
        held += openAndClose()
        openAndClose()
        closed.checkWhenSettled()
        open()

        mainLooper.idle()

        reported shouldContainExactly held.map { it.toString() }
    }

    @Test fun leaks_are_judged_only_after_another_window_takes_the_focus() {
        held += openAndClose()
        closed.checkWhenSettled()
        mainLooper.idle()
        reported.shouldBeEmpty()

        open()
        mainLooper.idle()

        reported shouldContainExactly held.map { it.toString() }
    }
}
