package com.zerokoo.gallery.feature.map

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.espresso.Espresso
import com.zerokoo.gallery.app.PlaceholderApp
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.core.ui.LocalIsCovered
import com.zerokoo.gallery.data.model.PlaceCluster
import com.zerokoo.gallery.data.model.PlaceKey
import com.zerokoo.gallery.support.DrawnPhotos
import com.zerokoo.gallery.support.FakePlaces
import com.zerokoo.gallery.support.screenRule
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ko-rKR-w475dp-h751dp-160dpi")
class MapScreenTest {
    private val compose = screenRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(DrawnPhotos()).around(compose)

    private val opened = mutableListOf<Pair<Long, PlaceKey>>()
    private val shownAll = mutableListOf<PlaceKey>()
    private val onGoogleMaps = mutableListOf<PlaceCluster>()
    private var zoom by mutableFloatStateOf(13f)

    private fun show() {
        compose.setContent {
            GalleryTheme {
                PlaceholderApp(map = {
                    val spied = MapLinks({ id, key -> opened += id to key }, { key -> shownAll += key })
                    TestMap(FakePlaces(CITY), spied, zoom) { cluster -> onGoogleMaps += cluster }
                })
            }
        }
        compose.onNode(hasText("지도") and isSelectable()).performClick()
        waitFor(pin(214))
    }

    private fun pin(count: Int) = hasContentDescription("이곳에서 찍은 사진 ${count}장")

    private fun waitFor(matcher: SemanticsMatcher) =
        compose.waitUntil(5_000) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    private val menu get() = compose.onAllNodes(isSelectable()).fetchSemanticsNodes()

    /** 고른 것이 풀린 상태는 ViewModel 이 작업 스레드에서 만들므로, 화면이 쉬는 것만 기다리면 모자란다. */
    private fun waitForMenu() {
        compose.waitUntil(5_000) { menu.size == 5 }
        compose.waitForIdle()
    }

    private fun pick(count: Int) {
        waitFor(pin(count))
        compose.onNode(pin(count)).performClick()
        waitFor(hasText("이곳에서 찍은 사진"))
        compose.waitForIdle()
    }

    @Test fun `묶음을 누르면 아래 판이 메뉴를 대신하고, 뒤로 가면 메뉴가 돌아온다`() {
        show()
        pick(28)
        compose.onNodeWithText("28장 · 12월 25일").assertIsDisplayed()
        menu.shouldBeEmpty()

        Espresso.pressBackUnconditionally()
        waitForMenu()
        compose.onAllNodesWithText("이곳에서 찍은 사진").fetchSemanticsNodes().shouldBeEmpty()

        pick(28)
        compose.onNodeWithContentDescription("뒤로").performClick()
        waitForMenu()
    }

    @Test
    @Config(qualifiers = "ko-rKR-w932dp-h704dp-land-160dpi")
    fun `넓은 창에서는 판이 옆에 서고 메뉴가 남는다`() {
        show()
        pick(214)
        compose.onNodeWithText("2024년 8월 – 2026년 12월 · 214장").assertIsDisplayed()
        menu.size shouldBe 5
        compose.onNodeWithText("구글 지도에서 열기").performClick()
        onGoogleMaps.single().count shouldBe 214
    }

    @Test fun `판에서 사진 모두 보기, 사진 한 장, 구글 지도로 간다`() {
        show()
        pick(28)
        onGoogleMaps.shouldBeEmpty()
        compose.onNodeWithText("사진 모두 보기").performClick()
        shownAll.single().level shouldBe 13
        compose.onAllNodes(hasContentDescription("2026년 12월 25일 사진"))[1].performClick()
        val first = CITY.first { it.dateTakenUtc == CITY.maxOf { photo -> photo.dateTakenUtc!! } }.mediaStoreId
        opened shouldContainExactly listOf(first + 1 to PlaceKey(first, 13))
        compose.onNodeWithText("구글 지도").performClick()
        onGoogleMaps.single().count shouldBe 28
    }

    @Test fun `지도를 줄이면 고른 묶음이 합쳐진 묶음으로 바뀐다`() {
        show()
        pick(28)
        zoom = 3f
        waitFor(hasText("523장", substring = true))
    }

    @Test fun `지도를 받지 못해도 핀은 남고 까닭을 알린다`() {
        compose.setContent {
            GalleryTheme {
                PlaceholderApp(map = { TestMap(FakePlaces(CITY), it, loads = false) })
            }
        }
        compose.onNode(hasText("지도") and isSelectable()).performClick()
        waitFor(pin(214))
        compose.onNodeWithText("지도를 받지 못했어요", substring = true).assertIsDisplayed()
    }

    @Test fun `전체 화면에 갔다 오면 지도를 받지 못했다는 말 없이 다시 기다린다`() {
        var isCovered by mutableStateOf(false)
        compose.setContent {
            GalleryTheme {
                PlaceholderApp(map = {
                    CompositionLocalProvider(LocalIsCovered provides isCovered) { TestMap(FakePlaces(CITY), it, loads = false) }
                })
            }
        }
        compose.onNode(hasText("지도") and isSelectable()).performClick()
        waitFor(hasText("지도를 받지 못했어요", substring = true))

        isCovered = true
        compose.waitForIdle()
        compose.onAllNodesWithText("지도를 받지 못했어요", substring = true).fetchSemanticsNodes().shouldBeEmpty()
    }

    @Test fun `찍은 곳이 적힌 사진이 없으면 구글 지도를 만들지 않는다`() {
        var made = false
        compose.setContent {
            GalleryTheme {
                MapContent(
                    state = MapUiState(photoCount = 0, everywhere = null, percent = null, pins = null, selected = null),
                    viewedId = null,
                    links = MapLinks({ _, _ -> }, {}),
                    onMove = {},
                    onSelect = {},
                    onUnselect = {},
                    onOpenGoogleMaps = {},
                    snackbar = SnackbarHostState(),
                    canvas = { _, _ -> made = true },
                )
            }
        }
        compose.onNodeWithText("찍은 곳이 적힌 사진이 없어요").assertIsDisplayed()
        made shouldBe false
    }
}
