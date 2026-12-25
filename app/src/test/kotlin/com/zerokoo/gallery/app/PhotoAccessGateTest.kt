package com.zerokoo.gallery.app

import android.Manifest.permission.READ_EXTERNAL_STORAGE
import android.Manifest.permission.READ_MEDIA_IMAGES
import android.Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
import android.app.Application
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import androidx.core.graphics.createBitmap
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.asImage
import coil3.memory.MemoryCache
import com.zerokoo.gallery.core.image.FileDiskCache
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.support.screenRule
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import okio.Path.Companion.toOkioPath
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@OptIn(DelicateCoilApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en-w411dp-h914dp-420dpi")
class PhotoAccessGateTest {
    @get:Rule
    val compose = screenRule()

    class PhotosInMemory : ViewModel() {
        var cleared = false

        override fun onCleared() {
            cleared = true
        }
    }

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val seen = mutableListOf<PhotosInMemory>()
    private val requests = mutableListOf<List<String>>()
    private var answers = 0
    private var system: () -> Map<String, Boolean> = { emptyMap() }

    /** 시스템의 권한 창. [system] 이 사용자의 답이다. */
    private val registryOwner =
        object : ActivityResultRegistryOwner {
            override val activityResultRegistry =
                object : ActivityResultRegistry() {
                    override fun <I, O> onLaunch(
                        requestCode: Int,
                        contract: ActivityResultContract<I, O>,
                        input: I,
                        options: ActivityOptionsCompat?,
                    ) {
                        @Suppress("UNCHECKED_CAST") // 여러 권한을 묻는 계약만 쓰니 권한의 배열이다.
                        requests += (checkNotNull(input) as Array<String>).toList()
                        dispatchResult(requestCode, system())
                    }
                }
        }

    private fun show() {
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registryOwner) {
                GalleryTheme {
                    PhotoAccessGate(onAnswer = { answers++ }) { partialAccess, onRequest ->
                        val photos = viewModel<PhotosInMemory>()
                        if (photos !in seen) seen += photos
                        var taps by rememberSaveable { mutableIntStateOf(0) }
                        Column {
                            Text("${if (partialAccess) "Partial" else "Full"} $taps", Modifier.clickable { taps++ })
                            Text("Change", Modifier.clickable(onClick = onRequest))
                        }
                    }
                }
            }
        }
    }

    private fun grant(vararg permissions: String) = shadowOf(app).grantPermissions(*permissions)

    private fun revoke(vararg permissions: String) = shadowOf(app).denyPermissions(*permissions)

    private fun leaveAndReturn(whileAway: () -> Unit) {
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        whileAway()
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
    }

    private fun answerWithDenial(canAskAgain: Boolean) {
        system = {
            shadowOf(app.packageManager).setShouldShowRequestPermissionRationale(READ_MEDIA_IMAGES, canAskAgain)
            mapOf(READ_MEDIA_IMAGES to false, READ_MEDIA_VISUAL_USER_SELECTED to false)
        }
    }

    private fun press(label: String) {
        compose.onNodeWithText(label).performClick()
        compose.waitForIdle()
    }

    private fun assertShown(label: String) {
        compose.onNodeWithText(label).assertExists()
    }

    @Test
    fun `does not ask until the button is pressed, then asks for both permissions at once`() {
        show()
        assertShown("Allow")
        requests.shouldBeEmpty()

        system = {
            grant(READ_MEDIA_IMAGES, READ_MEDIA_VISUAL_USER_SELECTED)
            mapOf(READ_MEDIA_IMAGES to true, READ_MEDIA_VISUAL_USER_SELECTED to true)
        }
        press("Allow")

        requests shouldContainExactly listOf(listOf(READ_MEDIA_IMAGES, READ_MEDIA_VISUAL_USER_SELECTED))
        assertShown("Full 0")
    }

    @Test
    fun `the second refusal leads to settings instead of asking again`() {
        show()
        answerWithDenial(canAskAgain = true)
        press("Allow")
        assertShown("Allow")

        answerWithDenial(canAskAgain = false)
        press("Allow")
        assertShown("Open settings")

        press("Open settings")
        requests shouldHaveSize 2
        val opened: Intent = shadowOf(app).nextStartedActivity
        opened.action shouldBe Settings.ACTION_APPLICATION_DETAILS_SETTINGS
        opened.data shouldBe "package:${app.packageName}".toUri()
    }

    @Test
    fun `a refusal is remembered when the activity is recreated`() {
        show()
        answerWithDenial(canAskAgain = false)
        press("Allow")

        compose.activityRule.scenario.recreate()
        show()

        assertShown("Open settings")
    }

    @Test
    fun `an interrupted request is not a refusal`() {
        show()
        press("Allow")
        assertShown("Allow")
    }

    @Test
    fun `access given in settings after a refusal is seen on return`() {
        show()
        answerWithDenial(canAskAgain = false)
        press("Allow")

        leaveAndReturn { grant(READ_MEDIA_VISUAL_USER_SELECTED) }
        assertShown("Partial 0")

        leaveAndReturn { grant(READ_MEDIA_IMAGES) }
        assertShown("Full 0")
    }

    @Test
    fun `losing all access shows the gate and drops what the screens held`() {
        grant(READ_MEDIA_IMAGES)
        show()
        press("Full 0")
        assertShown("Full 1")

        leaveAndReturn { revoke(READ_MEDIA_IMAGES) }

        assertShown("Allow")
        seen.single().cleared shouldBe true

        leaveAndReturn { grant(READ_MEDIA_IMAGES) }

        assertShown("Full 0")
        seen shouldHaveSize 2
        seen.last().cleared shouldBe false
    }

    @Test
    fun `losing all access empties the thumbnails in memory and on disk`() {
        val images =
            ImageLoader
                .Builder(app)
                .memoryCache { MemoryCache.Builder().maxSizeBytes(1_000_000L).build() }
                .diskCache { FileDiskCache(app.cacheDir.resolve("thumbnails").toOkioPath(), maxSize = 1_000_000L) }
                .build()
        SingletonImageLoader.setUnsafe(images)
        images.memoryCache!![MemoryCache.Key("a")] = MemoryCache.Value(createBitmap(4, 4).asImage())
        images.diskCache!!.openEditor("a")!!.run {
            images.diskCache!!.fileSystem.write(data) { writeUtf8("photo") }
            commit()
        }
        grant(READ_MEDIA_IMAGES)
        show()
        images.memoryCache!!.keys.size shouldBe 1

        leaveAndReturn { revoke(READ_MEDIA_IMAGES) }

        assertShown("Allow")
        images.memoryCache!!.keys.shouldBeEmpty()
        compose.waitUntil(5_000L) { images.diskCache!!.openSnapshot("a")?.close() == null }
        SingletonImageLoader.reset()
    }

    @Test
    fun `narrowing to picked photos keeps the screen that was open`() {
        grant(READ_MEDIA_IMAGES, READ_MEDIA_VISUAL_USER_SELECTED)
        show()
        press("Full 0")

        leaveAndReturn { revoke(READ_MEDIA_IMAGES) }

        assertShown("Partial 1")
        seen.single().cleared shouldBe false
    }

    @Test
    fun `changing picked photos asks for both permissions again and stays on the screen`() {
        grant(READ_MEDIA_VISUAL_USER_SELECTED)
        show()
        system = { mapOf(READ_MEDIA_IMAGES to false, READ_MEDIA_VISUAL_USER_SELECTED to true) }

        press("Partial 0")

        press("Change")

        answers shouldBe 1
        requests shouldContainExactly listOf(listOf(READ_MEDIA_IMAGES, READ_MEDIA_VISUAL_USER_SELECTED))
        assertShown("Partial 1")
    }

    @Test
    fun `access lost after an old refusal can be asked for again`() {
        show()
        answerWithDenial(canAskAgain = false)
        press("Allow")
        leaveAndReturn { grant(READ_MEDIA_IMAGES) }

        leaveAndReturn { revoke(READ_MEDIA_IMAGES) }

        assertShown("Allow")
    }

    @Test
    @Config(sdk = [30, 33])
    fun `versions without partial access ask for their one permission`() {
        val permission = if (Build.VERSION.SDK_INT < 33) READ_EXTERNAL_STORAGE else READ_MEDIA_IMAGES
        show()
        system = {
            shadowOf(app.packageManager).setShouldShowRequestPermissionRationale(permission, true)
            mapOf(permission to false)
        }
        press("Allow")
        assertShown("Allow")

        system = {
            shadowOf(app.packageManager).setShouldShowRequestPermissionRationale(permission, false)
            mapOf(permission to false)
        }
        press("Allow")
        assertShown("Open settings")

        leaveAndReturn { grant(permission) }
        assertShown("Full 0")
        requests shouldContainExactly listOf(listOf(permission), listOf(permission))
    }
}
