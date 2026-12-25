package com.zerokoo.gallery.feature.map

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performSemanticsAction
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.zerokoo.gallery.R
import com.zerokoo.gallery.app.PlaceholderApp
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.core.ui.Guide
import com.zerokoo.gallery.data.model.PlaceCluster
import com.zerokoo.gallery.support.DrawnPhotos
import com.zerokoo.gallery.support.FOLDED
import com.zerokoo.gallery.support.FakePlaces
import com.zerokoo.gallery.support.PHONE
import com.zerokoo.gallery.support.UNFOLDED
import com.zerokoo.gallery.support.screenRule
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 지도의 바탕만 가짜이고 핀, 이름표, 판, 메뉴는 앱의 것이다. */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class MapScreenshotTest(
    private val name: String,
    private val qualifiers: String,
    private val fontScale: Float,
    private val case: Case,
) {
    enum class Case(
        val picked: Int? = null,
    ) {
        Whole,
        Folded28(picked = 28),
        Side214(picked = 214),
        Offline,
        Reading,
        ReadingFirst,
        NoPlaces,
        NoKey,
    }

    private val compose = screenRule()

    @get:Rule
    val rules: RuleChain =
        RuleChain
            .outerRule(
                object : ExternalResource() {
                    override fun before() {
                        RuntimeEnvironment.setQualifiers(qualifiers)
                        RuntimeEnvironment.setFontScale(fontScale)
                    }
                },
            ).around(DrawnPhotos())
            .around(compose)

    @Test
    fun screen() {
        val places = FakePlaces(if (case == Case.ReadingFirst || case == Case.NoPlaces) emptyList() else CITY)
        if (case == Case.Reading || case == Case.ReadingFirst) places.percent.value = 35
        compose.setContent {
            GalleryTheme {
                PlaceholderApp(map = { if (case == Case.NoKey) NoKey() else TestMap(places, it, loads = case != Case.Offline) })
            }
        }
        val korean = qualifiers.startsWith("ko")
        compose.onNode(hasText(if (korean) "지도" else "Map") and isSelectable()).performSemanticsAction(SemanticsActions.OnClick)
        // 핀은 다른 스레드에서 묶고, 읽는 중이라는 글은 조금 뒤에 나온다.
        when (case) {
            Case.NoKey, Case.ReadingFirst -> Unit
            Case.NoPlaces -> waitFor(hasText("찍은 곳이 적힌 사진이 없어요"))
            Case.Whole, Case.Folded28, Case.Side214, Case.Offline, Case.Reading -> waitForPins()
        }
        if (places.percent.value != null) waitFor(hasText("35%", substring = true))
        settle()
        case.picked?.let { count ->
            val pin = if (korean) "이곳에서 찍은 사진 ${count}장" else "$count photos taken here"
            compose.onNodeWithContentDescription(pin).performSemanticsAction(SemanticsActions.OnClick)
            waitFor(hasText(if (korean) "이곳에서 찍은 사진" else "Photos taken here"))
            waitForPins()
            settle()
        }
        captureScreenRoboImage("src/test/snapshots/map-$name.png")
    }

    private fun waitFor(matcher: SemanticsMatcher) =
        compose.waitUntil(5_000L) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    /** 핀에 적힌 장수를 더하면 모든 사진이 될 때까지. */
    private fun waitForPins() {
        val pins = hasContentDescription("이곳에서 찍은 사진", substring = true) or hasContentDescription("taken here", substring = true)
        val digits = Regex("[0-9]+")
        compose.waitUntil(5_000L) {
            compose.onAllNodes(pins).fetchSemanticsNodes().sumOf { node ->
                val name = node.config[SemanticsProperties.ContentDescription].single()
                checkNotNull(digits.find(name)).value.toInt()
            } == CITY.size
        }
    }

    /** 판의 사진과 움직임이 끝나게 한다. */
    private fun settle() =
        repeat(8) {
            Thread.sleep(40)
            compose.mainClock.advanceTimeBy(300)
            compose.waitForIdle()
        }

    @Composable
    private fun NoKey() =
        Guide(
            stringResource(R.string.map_without_key),
            detail = stringResource(R.string.map_without_key_detail),
        )

    companion object {
        @JvmStatic
        @Parameters(name = "{0}")
        fun cases(): List<Array<Any>> =
            listOf(
                arrayOf("folded-light", "$FOLDED-notnight-420dpi", 1f, Case.Whole),
                arrayOf("folded-dark", "$FOLDED-night-420dpi", 1f, Case.Whole),
                arrayOf("unfolded-light", "$UNFOLDED-notnight-420dpi", 1f, Case.Whole),
                arrayOf("unfolded-dark", "$UNFOLDED-night-420dpi", 1f, Case.Whole),
                arrayOf("picked-folded-light", "$FOLDED-notnight-420dpi", 1f, Case.Folded28),
                arrayOf("picked-folded-dark", "$FOLDED-night-420dpi", 1f, Case.Folded28),
                arrayOf("picked-phone-light", "$PHONE-notnight-420dpi", 1f, Case.Side214),
                arrayOf("picked-unfolded-light", "$UNFOLDED-notnight-420dpi", 1f, Case.Side214),
                arrayOf("picked-unfolded-dark", "$UNFOLDED-night-420dpi", 1f, Case.Side214),
                arrayOf("picked-large-text", "en-w360dp-h800dp-notnight-420dpi", 2f, Case.Side214),
                arrayOf("offline", "$FOLDED-notnight-420dpi", 1f, Case.Offline),
                arrayOf("offline-unfolded-dark", "$UNFOLDED-night-420dpi", 1f, Case.Offline),
                arrayOf("reading", "$FOLDED-notnight-420dpi", 1f, Case.Reading),
                arrayOf("reading-first", "$FOLDED-notnight-420dpi", 1f, Case.ReadingFirst),
                arrayOf("no-places", "$FOLDED-notnight-420dpi", 1f, Case.NoPlaces),
                arrayOf("no-key", "$FOLDED-notnight-420dpi", 1f, Case.NoKey),
            )
    }
}

/** 진짜 화면에 가짜 지도를 둔 것. */
@Composable
internal fun TestMap(
    places: FakePlaces,
    links: MapLinks,
    zoom: Float = 13f,
    loads: Boolean = true,
    onOpenGoogleMaps: (PlaceCluster) -> Unit = {},
) {
    val model = remember { MapViewModel(SavedStateHandle(), places, CHRISTMAS) }
    val state by model.state.collectAsStateWithLifecycle()
    MapContent(
        state = state ?: return,
        viewedId = null,
        links = links,
        onMove = model::onMove,
        onSelect = model::select,
        onUnselect = model::unselect,
        onOpenGoogleMaps = onOpenGoogleMaps,
        snackbar = remember { SnackbarHostState() },
        canvas = { drawing, modifier -> FakeMap(drawing, zoom, modifier, loads) },
    )
}
