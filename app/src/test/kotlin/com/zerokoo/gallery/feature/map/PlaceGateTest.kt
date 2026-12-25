package com.zerokoo.gallery.feature.map

import android.Manifest.permission.ACCESS_MEDIA_LOCATION
import android.Manifest.permission.READ_MEDIA_IMAGES
import android.Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.Lifecycle
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.data.model.MapArea
import com.zerokoo.gallery.data.model.PlacedPhoto
import com.zerokoo.gallery.data.repository.PlaceRepository
import com.zerokoo.gallery.support.screenRule
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en-w411dp-h914dp-420dpi")
class PlaceGateTest {
    @get:Rule val compose = screenRule()

    private class FakePlaces : PlaceRepository {
        var permitted = false
        override val isOn = MutableStateFlow(false)
        override val percent = flowOf(null)

        override fun isPermitted() = permitted

        override suspend fun turnOn() {
            isOn.value = permitted
        }

        override suspend fun turnOff() {
            isOn.value = false
        }

        override fun photosIn(area: MapArea) = flowOf(emptyList<PlacedPhoto>())
    }

    private val places = FakePlaces()
    private val requests = mutableListOf<List<String>>()
    private var answers = 0
    private var system: () -> Map<String, Boolean> = { emptyMap() }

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

    private fun show(partialAccess: Boolean = false) {
        val viewModel = PlaceAccessViewModel(places)
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registryOwner) {
                GalleryTheme { PlaceGate(partialAccess, onAnswer = { answers++ }, viewModel) { Text("Map") } }
            }
        }
    }

    private fun answer(granted: Boolean) {
        system = {
            places.permitted = granted
            mapOf(ACCESS_MEDIA_LOCATION to granted)
        }
    }

    private fun press(label: String) {
        compose.onNodeWithText(label).performClick()
        compose.waitForIdle()
    }

    private fun assertShown(label: String) {
        compose.onNodeWithText(label).assertExists()
    }

    @Test fun `권한이 이미 있어도 시작을 누르기 전에는 묻지도 켜지도 않는다`() {
        places.permitted = true
        show()
        assertShown("Start")
        requests.shouldBeEmpty()
        places.isOn.value shouldBe false
    }

    @Test fun `시작을 누르면 사진 권한과 함께 묻고, 허락하면 켜고 지도를 보인다`() {
        show()
        answer(granted = true)
        press("Start")
        requests shouldContainExactly listOf(listOf(READ_MEDIA_IMAGES, READ_MEDIA_VISUAL_USER_SELECTED, ACCESS_MEDIA_LOCATION))
        answers shouldBe 1
        assertShown("Map")
    }

    @Test fun `거절하고 더 물을 수 없으면 설정을 열고, 설정에서 허락하고 돌아오면 다시 시작을 누를 수 있다`() {
        show()
        answer(granted = false)
        press("Start")
        assertShown("Open settings")

        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        places.permitted = true
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        assertShown("Start")
        places.isOn.value shouldBe false
    }

    @Test fun `일부 허용에서 창을 닫으면 다시 물을 수 있다`() {
        show(partialAccess = true)
        answer(granted = false)
        press("Start")
        assertShown("Start")
    }

    @Test fun `답하기 전에 요청이 끊기면 거절로 보지 않는다`() {
        show()
        press("Start")
        assertShown("Start")
    }

    @Test fun `켜 둔 채 권한을 끄고 돌아오면 다시 까닭을 보인다`() {
        places.permitted = true
        places.isOn.value = true
        show()
        assertShown("Map")
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        places.permitted = false
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        assertShown("Start")
    }
}
