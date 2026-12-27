package com.zerokoo.gallery.feature.viewer

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.support.DrawnDecoder
import com.zerokoo.gallery.support.DrawnPhotos
import com.zerokoo.gallery.support.FOLDED
import com.zerokoo.gallery.support.NoSheets
import com.zerokoo.gallery.support.PHONE
import com.zerokoo.gallery.support.SPANISH
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import com.zerokoo.gallery.support.UNFOLDED
import com.zerokoo.gallery.support.inRtl
import com.zerokoo.gallery.support.noViewerActions
import com.zerokoo.gallery.support.photosByDay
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
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class ViewerScreenshotTest(
    private val name: String,
    private val qualifiers: String,
    private val case: Case,
) {
    enum class Case(
        val photoId: Long,
        val barsShown: Boolean = true,
    ) {
        Portrait(9),
        Landscape(8),
        Hidden(8, barsShown = false),
        Zoomed(9, barsShown = false),
        Broken(5),
        Gone(100),
        Info(8),
        InMyAlbum(9),
        Pulled(9),

        /** 다음 사진으로 반쯤 넘긴 채다. */
        Turning(9),

        /** 맨 앞의 사진이라 띠의 한쪽이 빈다. */
        Newest(20),

        /** 두 장뿐이라 띠가 짧다. */
        OfTwo(2),
        MyAlbumMenu(9),
    }

    private val compose = screenRule()
    private val drawn = DrawnPhotos(broken = setOf(Case.Broken.photoId))

    @get:Rule
    val rules: RuleChain =
        RuleChain
            .outerRule(
                object : ExternalResource() {
                    override fun before() {
                        RuntimeEnvironment.setQualifiers(qualifiers)
                        if ("large-text" in name) RuntimeEnvironment.setFontScale(2f)
                    }
                },
            ).around(drawn)
            .around(compose)

    @Test
    fun viewer() {
        val photos = photosByDay(YearMonth.of(2026, 6) to if (case == Case.OfTwo) 2 else 20)
        compose.setContent {
            GalleryTheme {
                ViewerContent(
                    ViewerUiState(
                        ViewerPages.of(photos.zone, photos.days.flatMap { it.photos }, case.photoId, old = null),
                        today = LocalDate.of(2026, 6, 28),
                        favoriteIds = setOf(Case.Landscape.photoId),
                    ),
                    decoder = DrawnDecoder(broken = setOf(Case.Broken.photoId)),
                    barsShown = case.barsShown,
                    actions =
                        noViewerActions(
                            details = { photo(it, dateTakenUtc = 1_781_000_000_000L) },
                            onRemoveFromAlbum = if (case == Case.InMyAlbum || case == Case.MyAlbumMenu) { _ -> } else null,
                        ),
                    sheets = NoSheets,
                )
            }
        }
        compose.waitForIdle()
        if (case == Case.Zoomed) compose.onNodeWithContentDescription("2026년 6월 17일 사진").performTouchInput { doubleClick() }
        if (case == Case.Pulled) {
            compose.onRoot().performTouchInput {
                down(center)
                moveBy(Offset(150f, 400f))
            }
        }
        if (case == Case.Turning) {
            compose.onRoot().performTouchInput {
                down(center)
                moveBy(Offset(-width * 0.45f, 0f))
            }
        }
        compose.waitForIdle()
        if (case == Case.MyAlbumMenu) {
            compose.onNodeWithContentDescription("더 보기").performSemanticsAction(SemanticsActions.OnClick)
            // 노드로 찍으면 목록의 자리만큼 본 창을 잘라 찍는다.
            val menu = checkNotNull(compose.onNode(isPopup()).fetchSemanticsNode().root) as ViewRootForTest
            menu.view.captureRoboImage("src/test/snapshots/viewer-$name.png")
            return
        }
        if (case == Case.Info) {
            compose.onNodeWithContentDescription("정보").performClick()
            compose.onNode(isDialog()).captureRoboImage("src/test/snapshots/viewer-$name.png")
            return
        }
        captureScreenRoboImage("src/test/snapshots/viewer-$name.png")
    }

    companion object {
        @JvmStatic
        @Parameters(name = "{0}")
        fun cases(): List<Array<Any>> =
            listOf(
                arrayOf("phone-light", "$PHONE-notnight-420dpi", Case.Portrait),
                arrayOf("phone-dark", "$PHONE-night-420dpi", Case.Landscape),
                arrayOf("folded-light", "$FOLDED-notnight-420dpi", Case.Portrait),
                arrayOf("unfolded-light", "$UNFOLDED-notnight-420dpi", Case.Portrait),
                arrayOf("unfolded-dark", "$UNFOLDED-night-420dpi", Case.Landscape),
                arrayOf("hidden", "$PHONE-notnight-420dpi", Case.Hidden),
                arrayOf("zoomed", "$PHONE-notnight-420dpi", Case.Zoomed),
                arrayOf("zoomed-unfolded", "$UNFOLDED-notnight-420dpi", Case.Zoomed),
                arrayOf("broken", "$PHONE-notnight-420dpi", Case.Broken),
                arrayOf("info", "$PHONE-notnight-420dpi", Case.Info),
                arrayOf("info-folded", "$FOLDED-notnight-420dpi", Case.Info),
                arrayOf("info-unfolded", "$UNFOLDED-night-420dpi", Case.Info),
                arrayOf("my-album", "$PHONE-notnight-420dpi", Case.InMyAlbum),
                arrayOf("my-album-unfolded", "$UNFOLDED-notnight-420dpi", Case.InMyAlbum),
                arrayOf("rtl-pulled", "${PHONE.inRtl()}-notnight-420dpi", Case.Pulled),
                arrayOf("gone", "$PHONE-notnight-420dpi", Case.Gone),
                arrayOf("folded-dark", "$FOLDED-night-420dpi", Case.Landscape),
                arrayOf("large-text", "$PHONE-notnight-420dpi", Case.Landscape),
                arrayOf("large-text-unfolded", "$UNFOLDED-night-420dpi", Case.Portrait),
                arrayOf("large-text-spanish", SPANISH, Case.Portrait),
                arrayOf("small", "ko-rKR-w320dp-h640dp-notnight-320dpi", Case.Portrait),
                arrayOf("english", "en-rUS-w360dp-h780dp-notnight-420dpi", Case.Portrait),
                arrayOf("rtl-unfolded", "${UNFOLDED.inRtl()}-night-420dpi", Case.Portrait),
                arrayOf("turning", "$PHONE-notnight-420dpi", Case.Turning),
                arrayOf("newest", "$PHONE-notnight-420dpi", Case.Newest),
                arrayOf("of-two", "$PHONE-notnight-420dpi", Case.OfTwo),
                arrayOf("my-album-menu", "$PHONE-notnight-420dpi", Case.MyAlbumMenu),
            )
    }
}
