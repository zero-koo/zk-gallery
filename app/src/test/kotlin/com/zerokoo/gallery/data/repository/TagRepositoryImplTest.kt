package com.zerokoo.gallery.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import com.zerokoo.gallery.data.model.TagPath
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.InMemoryRoomRule
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.maps.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TagRepositoryImplTest {
    @get:Rule val rule = InMemoryRoomRule()

    private val source = FakeMediaStorePhotoSource().apply { setPhotos((1L..6L).map { photo(it, dateTakenUtc = it) }) }
    private val repo: TagRepository by lazy { TagRepositoryImpl(source, rule.db.tagDao()) }

    private suspend fun tag(
        name: String,
        vararg ids: Long,
    ) = repo.tag(TagPath(name), ids.toSet())

    private suspend fun counts() = repo.tagsFlow().first().associate { it.path.text to it.count }

    private suspend fun contents(id: Long) = checkNotNull(repo.contentsFlow(id).first())

    private suspend fun idOf(name: String) =
        repo
            .tagsFlow()
            .first()
            .single { it.path.text == name }
            .id

    @Test fun `a tag brings its upper tags, and a photo is counted once in each`() =
        runTest {
            tag("with/family", 1L, 2L)
            tag("with/friends", 2L, 3L)
            tag("with", 3L, 4L)
            tag("trip", 1L)

            counts() shouldContainExactly mapOf("trip" to 1, "with" to 4, "with/family" to 2, "with/friends" to 2)
            contents(idOf("with")).photoIds shouldBe setOf(1L, 2L, 3L, 4L)
            contents(idOf("with/family")).photoIds shouldBe setOf(1L, 2L)
        }

    @Test fun `the cover is the latest photo of the tag and what is under it`() =
        runTest {
            tag("with", 2L)
            tag("with/family", 1L, 5L)
            repo.tagsFlow().first().map { it.cover?.mediaStoreId } shouldBe listOf(5L, 5L)
        }

    @Test fun `a photo that can not be seen is not counted, and comes back with its tags`() =
        runTest {
            tag("with", 1L, 2L)
            repo.tagsFlow().test {
                awaitItem().single().count shouldBe 2
                source.mutate(2L) { it.copy(isTrashed = true) }
                source.markChanged()
                awaitItem().single().count shouldBe 1
                source.mutate(2L) { it.copy(isTrashed = false) }
                source.markChanged()
                awaitItem().single().count shouldBe 2
            }
        }

    @Test fun `the same name in another case or split Hangul is the same tag, spelled as it was first`() =
        runTest {
            val first = tag("With/가족", 1L)
            tag("with/\u1100\u1161\u110C\u1169\u11A8", 2L) shouldBe first
            tag("WITH/Friends", 3L)
            counts() shouldContainExactly mapOf("With" to 3, "With/가족" to 2, "With/Friends" to 1)
        }

    @Test fun `tags are put on and taken off many photos at once`() =
        runTest {
            source.setPhotos((1L..1_200L).map { photo(it) })
            val id = repo.tag(TagPath("with"), (1L..1_200L).toSet())
            tag("trip", 1L)
            repo.tagsOnFlow(setOf(1L, 2L, 3L)).first().map { it.path.text to it.photos } shouldBe listOf("trip" to 1, "with" to 3)

            repo.setTag(id, (2L..1_200L).toSet(), isOn = false)
            counts() shouldContainExactly mapOf("trip" to 1, "with" to 1)
            // 사진이 하나도 없어도 태그는 남는다.
            repo.setTag(id, setOf(1L), isOn = false)
            counts() shouldContainExactly mapOf("trip" to 1, "with" to 0)
        }

    @Test fun `renaming takes the lower tags along`() =
        runTest {
            val with = tag("with", 1L)
            tag("with/family/2026", 2L)
            tag("without", 3L)
            repo.rename(with, TagPath("people/together"))

            counts() shouldContainExactly
                mapOf(
                    "people" to 2,
                    "people/together" to 2,
                    "people/together/family" to 1,
                    "people/together/family/2026" to 1,
                    "without" to 1,
                )
            contents(with).path shouldBe TagPath("people/together")
        }

    @Test fun `renaming to a tag that exists merges both and what is under them`() =
        runTest {
            val with = tag("with", 1L)
            tag("with/family", 2L)
            tag("with/work", 3L)
            tag("People", 1L, 4L)
            tag("People/Family", 2L, 5L)
            tag("People/pets", 6L)
            contents(with).otherKeys shouldContainExactlyInAnyOrder setOf("people", "people/family", "people/pets")
            repo.rename(with, TagPath("people"))

            counts() shouldContainExactly mapOf("People" to 6, "People/Family" to 2, "People/pets" to 1, "People/work" to 1)
            // 열어 둔 태그가 남는다.
            contents(with).path shouldBe TagPath("People")
        }

    @Test fun `a tag can be moved under itself, up to its upper tag, and to another case`() =
        runTest {
            val with = tag("with", 1L)
            tag("with/old", 2L)
            repo.rename(with, TagPath("with/old"))
            counts() shouldContainExactly mapOf("with" to 2, "with/old" to 2, "with/old/old" to 1)

            repo.rename(with, TagPath("with"))
            counts() shouldContainExactly mapOf("with" to 2, "with/old" to 1)

            repo.rename(with, TagPath("WITH"))
            counts() shouldContainExactly mapOf("WITH" to 2, "WITH/old" to 1)
        }

    @Test fun `deleting takes the lower tags and leaves the rest`() =
        runTest {
            val with = tag("with", 1L)
            tag("with/family", 1L, 2L)
            tag("without", 1L)
            contents(with).lowerCount shouldBe 1
            repo.delete(with)

            counts() shouldContainExactly mapOf("without" to 1)
            repo.contentsFlow(with).first() shouldBe null
            source.visibleCount shouldBe 6
        }
}
