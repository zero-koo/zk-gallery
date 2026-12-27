package com.zerokoo.gallery.feature.albums

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.AnnotatedString
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.zerokoo.gallery.app.PlaceholderApp
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.model.Tag
import com.zerokoo.gallery.data.model.TagContents
import com.zerokoo.gallery.data.model.TagOnPhotos
import com.zerokoo.gallery.data.model.TagPath
import com.zerokoo.gallery.feature.grid.GridItems
import com.zerokoo.gallery.feature.grid.GridUiState
import com.zerokoo.gallery.feature.grid.TagContent
import com.zerokoo.gallery.feature.grid.TagUiState
import com.zerokoo.gallery.support.DrawnPhotos
import com.zerokoo.gallery.support.FOLDED
import com.zerokoo.gallery.support.PHONE
import com.zerokoo.gallery.support.UNFOLDED
import com.zerokoo.gallery.support.inRtl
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
import java.time.YearMonth

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class TagsScreenshotTest(
    private val name: String,
    private val qualifiers: String,
    private val fontScale: Float,
    private val case: Case,
) {
    enum class Case { List, Open, Search, NoTags, OnePhoto, SomePhotos, Typing, Grid, Merging, Deleting }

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

    /** 아랍어의 글은 없어서 영어로 나온다. */
    private val isKorean get() = qualifiers.startsWith("ko")

    @Test
    fun tags() {
        val file = "src/test/snapshots/tags-$name.png"
        if (case in setOf(Case.OnePhoto, Case.SomePhotos, Case.Typing)) {
            val photoCount = if (case == Case.SomePhotos) 3 else 1
            val typed = TextFieldState(if (case == Case.Typing) "가" else "")
            compose.setContent {
                GalleryTheme {
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                        TagChoices(onPhotos(photoCount), photoCount, onType = { _, _ -> }, onSet = { _, _ -> }, typed = typed)
                    }
                }
            }
            compose.waitForIdle()
            compose.onRoot().captureRoboImage(file)
            return
        }
        compose.setContent {
            GalleryTheme {
                PlaceholderApp(
                    albums = { onOpenAlbum, onOpenTag ->
                        AlbumsContent(
                            albums = emptyList(),
                            onOpenAlbum,
                            onOpenTag,
                            onCreate = {},
                            tags = { if (case == Case.NoTags) emptyList() else TAGS },
                        )
                    },
                    tag = { onBack ->
                        TagContent(
                            name = FAMILY.path.text,
                            state = STATE,
                            onChooseDensity = { _, _ -> },
                            onBack,
                            onRename = {},
                            onDelete = {},
                        )
                    },
                )
            }
        }
        press(hasText(if (isKorean) "앨범" else "Albums") and isSelectable())
        press(hasText(if (isKorean) "태그" else "Tags") and isSelectable())
        when (case) {
            Case.Open -> {
                press(hasContentDescription(if (isKorean) "가족 아래의 태그" else "Tags under 가족"))
                press(hasContentDescription(if (isKorean) "가족/제주 아래의 태그" else "Tags under 가족/제주"))
            }

            Case.Search -> {
                type(hasTestTag("search-tags"), "제주")
            }

            Case.Grid, Case.Merging, Case.Deleting -> {
                press(hasContentDescription("가족") and SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick))
            }

            Case.List, Case.NoTags, Case.OnePhoto, Case.SomePhotos, Case.Typing -> {}
        }
        if (case == Case.Merging || case == Case.Deleting) {
            press(hasContentDescription("태그 관리"))
            press(hasText(if (case == Case.Merging) "이름 바꾸기" else "태그 지우기"))
            if (case == Case.Merging) compose.onNode(hasSetTextAction()).performTextReplacement("꽃")
            compose.waitForIdle()
            compose.onNode(isDialog()).captureRoboImage(file)
        } else {
            captureScreenRoboImage(file)
        }
    }

    private fun press(matcher: SemanticsMatcher) {
        compose.onNode(matcher).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    /** 초점이 가면 커서가 깜박여 찍을 때마다 다르다. 초점 없이 넣는다. */
    private fun type(
        matcher: SemanticsMatcher,
        text: String,
    ) {
        compose.onNode(matcher).performSemanticsAction(SemanticsActions.SetText) { it(AnnotatedString(text)) }
        compose.waitForIdle()
    }

    companion object {
        private fun tag(
            id: Long,
            path: String,
            count: Int,
        ) = Tag(id, TagPath(path), count, GridPhoto(id, 0L, 0L).takeIf { count > 0 })

        private val FAMILY = tag(1L, "가족", 1_234)
        private val TAGS =
            listOf(
                FAMILY,
                tag(4L, "가족/동생", 210),
                tag(2L, "가족/제주", 48),
                tag(3L, "가족/제주/할머니 댁에서 온 가족이 모여 찍은 오래된 사진", 12),
                tag(5L, "꽃", 0),
                tag(6L, "여행", 87),
                tag(7L, "여행/제주 2026", 52),
                tag(8L, "음식", 1),
            )
        private val STATE =
            TagUiState(
                TagContents(FAMILY.path, emptySet(), lowerCount = 3, otherKeys = setOf("꽃", "여행", "음식")),
                GridUiState(GridItems(photosByDay(YearMonth.of(2026, 6) to 8, YearMonth.of(2026, 5) to 12, perDay = 5))),
            )

        private fun onPhotos(photoCount: Int) =
            TAGS.map { tag ->
                TagOnPhotos(
                    tag.id,
                    tag.path,
                    photos =
                        when (tag.id) {
                            2L -> photoCount
                            6L -> 1
                            else -> 0
                        },
                )
            }

        @JvmStatic
        @Parameters(name = "{0}")
        fun cases(): List<Array<Any>> =
            listOf(
                arrayOf("phone-light", "$PHONE-notnight-420dpi", 1f, Case.Open),
                arrayOf("phone-dark", "$PHONE-night-420dpi", 1f, Case.Open),
                arrayOf("closed", "$PHONE-notnight-420dpi", 1f, Case.List),
                arrayOf("folded-light", "$FOLDED-notnight-420dpi", 1f, Case.Open),
                arrayOf("folded-dark", "$FOLDED-night-420dpi", 1f, Case.Open),
                arrayOf("unfolded-light", "$UNFOLDED-notnight-420dpi", 1f, Case.Open),
                arrayOf("unfolded-dark", "$UNFOLDED-night-420dpi", 1f, Case.Open),
                arrayOf("large-text", "en-w360dp-h800dp-notnight-420dpi", 2f, Case.Open),
                arrayOf("rtl", "${PHONE.inRtl()}-notnight-420dpi", 1f, Case.Open),
                arrayOf("popup", "ko-rKR-w228dp-h400dp-night-420dpi", 1f, Case.List),
                arrayOf("search", "$PHONE-notnight-420dpi", 1f, Case.Search),
                arrayOf("search-folded", "$FOLDED-night-420dpi", 1f, Case.Search),
                arrayOf("search-unfolded", "$UNFOLDED-night-420dpi", 1f, Case.Search),
                arrayOf("none", "$PHONE-notnight-420dpi", 1f, Case.NoTags),
                arrayOf("sheet", "$PHONE-notnight-420dpi", 1f, Case.OnePhoto),
                arrayOf("sheet-typing", "$PHONE-notnight-420dpi", 1f, Case.Typing),
                arrayOf("sheet-some-dark", "$PHONE-night-420dpi", 1f, Case.SomePhotos),
                arrayOf("sheet-folded", "$FOLDED-notnight-420dpi", 1f, Case.OnePhoto),
                arrayOf("sheet-unfolded", "$UNFOLDED-night-420dpi", 1f, Case.OnePhoto),
                arrayOf("sheet-large-text", "en-w360dp-h800dp-night-420dpi", 2f, Case.SomePhotos),
                arrayOf("grid", "$PHONE-notnight-420dpi", 1f, Case.Grid),
                arrayOf("grid-folded", "$FOLDED-notnight-420dpi", 1f, Case.Grid),
                arrayOf("grid-unfolded", "$UNFOLDED-night-420dpi", 1f, Case.Grid),
                arrayOf("merging", "$PHONE-notnight-420dpi", 1f, Case.Merging),
                arrayOf("deleting", "$PHONE-night-420dpi", 1f, Case.Deleting),
            )
    }
}
