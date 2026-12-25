package com.zerokoo.gallery.manifest

import android.content.ContentUris
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.os.bundleOf
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.composable
import androidx.navigation.createGraph
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zerokoo.gallery.R
import com.zerokoo.gallery.app.MainActivity
import com.zerokoo.gallery.app.MenuRoute
import com.zerokoo.gallery.app.MoreRoutes
import com.zerokoo.gallery.app.TrashRoute
import com.zerokoo.gallery.core.permission.fullAccessPermission
import com.zerokoo.gallery.feature.viewer.ViewerRoute
import com.zerokoo.gallery.support.MediaStoreTestHelper
import com.zerokoo.gallery.support.OtherAppPhoto.Companion.shell
import com.zerokoo.gallery.support.goHome
import com.zerokoo.gallery.support.resizeAndWaitFor
import com.zerokoo.gallery.support.waitFor
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.reflect.KClass
import kotlin.time.Duration.Companion.seconds

/** 앱을 켜는 문은 누구나 두드릴 수 있다. 다른 앱이 무엇을 넣어 불러도 첫 화면으로 켜져야 한다. 앱이 죽으면 테스트의 프로세스도 함께 죽는다. */
@RunWith(AndroidJUnit4::class)
class ForeignIntentTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val automation = instrumentation.uiAutomation

    private val photo = MediaStoreTestHelper.insertTestJpeg()

    /** 허용한 것은 되돌릴 수 없다. 권한 없는 때를 보는 테스트보다 뒤에 돌게 이 패키지에 둔다. */
    @Before fun allowPhotos() =
        automation
            .grantRuntimePermission(context.packageName, fullAccessPermission(Build.VERSION.SDK_INT))

    @After fun leave() {
        shell("wm size reset")
        MediaStoreTestHelper.delete(photo)
        runBlocking { automation.goHome() }
    }

    private fun mainActivity(flags: Int = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK) =
        Intent(context, MainActivity::class.java).addFlags(flags)

    private fun callFromOtherApp(
        intent: Intent,
        unreadable: Boolean = false,
    ) = context.startActivity(
        Intent()
            .setClassName(CALLER, "com.zerokoo.gallery.caller.CallerActivity")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            .putExtra("intent", intent)
            .putExtra("unreadable", unreadable),
    )

    /** 제목도 메뉴의 자리와 이름이 같아, 고른 자리 안에서 이름을 찾는다. */
    private suspend fun waitForPhotos() =
        eventually(20.seconds) {
            withClue("고른 자리") {
                val selected = nodes(automation.rootInActiveWindow.shouldNotBeNull()).filter { it.isSelected }.flatMap(::nodes)
                selected.map { "${it.text ?: it.contentDescription}" } shouldContain context.getString(R.string.photos)
            }
        }

    private fun nodes(node: AccessibilityNodeInfo): List<AccessibilityNodeInfo> =
        listOf(node) + (0 until node.childCount).mapNotNull(node::getChild).flatMap(::nodes)

    /** 앱의 화면과 번호가 같은 것을 둔 Navigation. 메인 스레드에서만 쓴다. */
    private fun navigation() =
        NavController(context).apply {
            navigatorProvider.addNavigator(ComposeNavigator())
            graph =
                createGraph(startDestination = MenuRoute) {
                    composable<MenuRoute> {}
                    composable<ViewerRoute> {}
                    composable<MoreRoutes> {}
                    composable<TrashRoute> {}
                }
        }

    private fun idOf(route: KClass<*>): Int {
        var id = 0
        instrumentation.runOnMainSync {
            id =
                navigation()
                    .graph
                    .first { it.hasRoute(route) }
                    .id
        }
        return id
    }

    private fun Intent.toScreen(
        vararg ids: Int,
        args: List<Bundle>? = null,
    ) = putExtra("android-support-nav:controller:deepLinkIds", intArrayOf(ROOT, *ids)).apply {
        if (args != null) putParcelableArrayListExtra("android-support-nav:controller:deepLinkArgs", ArrayList(args))
    }

    /** Navigation 이 덤의 이름이나 읽는 법을 바꾸면 아래의 테스트는 막지 않아도 통과한다. 그때 여기서 안다. */
    @Test fun navigation_itself_obeys_these_extras() {
        val call = mainActivity().toScreen(idOf(ViewerRoute::class), args = listOf(bundleOf("photoId" to 1L), bundleOf("photoId" to 1L)))
        instrumentation.runOnMainSync {
            val navigation = navigation()
            navigation.handleDeepLink(call) shouldBe true
            navigation.currentDestination?.hasRoute<ViewerRoute>() shouldBe true
        }
    }

    /** 이 앱이 풀 수 없는 덤이 함께 와도 그렇다. */
    @Test fun a_nested_screen_can_not_be_chosen() =
        runBlocking<Unit> {
            callFromOtherApp(mainActivity().toScreen(idOf(MoreRoutes::class), idOf(TrashRoute::class)), unreadable = true)
            waitForPhotos()
        }

    @Test fun a_photo_can_not_be_chosen() =
        runBlocking<Unit> {
            val args = bundleOf("photoId" to ContentUris.parseId(photo))
            callFromOtherApp(mainActivity().toScreen(idOf(ViewerRoute::class), args = listOf(args, args)))
            waitForPhotos()
        }

    @Test fun a_screen_without_its_arguments_does_not_crash() =
        runBlocking<Unit> {
            callFromOtherApp(mainActivity().toScreen(idOf(ViewerRoute::class)))
            waitForPhotos()
        }

    @Test fun too_few_arguments_do_not_crash() =
        runBlocking<Unit> {
            callFromOtherApp(mainActivity().toScreen(idOf(ViewerRoute::class), args = emptyList()))
            waitForPhotos()
        }

    /** 떠 있는 앱을 다시 부르거나, 그 뒤에 접고 펴도 보던 자리다. */
    @Test fun the_open_screen_stays_when_called_again_and_folded() =
        runBlocking<Unit> {
            callFromOtherApp(mainActivity().toScreen(idOf(MoreRoutes::class), idOf(TrashRoute::class)))
            waitForPhotos()
            generateSequence(automation.waitFor(R.string.albums)) { it.parent }
                .first { it.isClickable }
                .performAction(AccessibilityNodeInfo.ACTION_CLICK)
            automation.waitFor(R.string.new_album)
            automation.goHome()

            val again = mainActivity(flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            callFromOtherApp(again.toScreen(idOf(MoreRoutes::class), idOf(TrashRoute::class)), unreadable = true)
            automation.waitFor(R.string.new_album)
            automation.resizeAndWaitFor(1848, R.string.new_album)
        }

    private companion object {
        const val CALLER = "com.zerokoo.gallery.test"

        /** 앱의 두 그래프는 이름이 없어 번호가 0 이다. */
        const val ROOT = 0
    }
}
