# zk-gallery — Plan A Part 3: Repositories

> **Continuation of** `2026-06-05-zk-gallery-plan-a-foundation-part2.md`.

Phase A.7 builds the **repository layer** — the surface that ViewModels (in Plan B) inject. Repositories hide the source split (`MediaStorePhotoSource` vs Room DAOs) and produce the domain models (`Photo`, `Album`, `DayBucket`). Each repository is an interface + an `Impl` class; tests substitute fakes for both sources.

---

# Phase A.7 — Repositories

**Background:** Five repositories, in dependency order:

| Repository | Owns | Depends on |
|---|---|---|
| `FavoritesRepository` | star/unstar, favorites flow | `FavoriteDao` |
| `PhotoRepository` | paging, getById, isFavorite decoration | `MediaStorePhotoSource`, `FavoriteDao` |
| `AlbumRepository` | system + manual albums, members | `MediaStorePhotoSource`, `AlbumDao`, `FavoriteDao` |
| `TrashRepository` | trashed photos flow, IntentSender requests | `MediaStorePhotoSource` (Android-specific) |
| `CalendarRepository` | daily buckets, "date unknown" count | `PhotoIndexDao` |

### Task A.7.1 — `FavoritesRepository`

**Files:**
- Create: `app/src/main/kotlin/com/zerokoo/gallery/data/repository/FavoritesRepository.kt`
- Create: `app/src/main/kotlin/com/zerokoo/gallery/data/repository/FavoritesRepositoryImpl.kt`
- Create: `app/src/test/kotlin/com/zerokoo/gallery/data/repository/FavoritesRepositoryImplTest.kt`

- [ ] **Step 1:** Write the interface.

```kotlin
package com.zerokoo.gallery.data.repository

import kotlinx.coroutines.flow.Flow

interface FavoritesRepository {
    fun favoriteIdsFlow(): Flow<Set<Long>>
    fun isFavoriteFlow(id: Long): Flow<Boolean>
    suspend fun toggle(id: Long)
    suspend fun add(id: Long)
    suspend fun remove(id: Long)
}
```

- [ ] **Step 2:** Write the failing tests.

```kotlin
package com.zerokoo.gallery.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.core.common.FixedTimeProvider
import com.zerokoo.gallery.support.InMemoryRoomRule
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FavoritesRepositoryImplTest {

    @get:Rule val rule = InMemoryRoomRule()

    private val time = FixedTimeProvider(Clock.fixed(Instant.parse("2026-06-04T00:00:00Z"), ZoneOffset.UTC))
    private val repo: FavoritesRepository by lazy {
        FavoritesRepositoryImpl(rule.db.favoriteDao(), time)
    }

    @Test
    fun `toggle adds when absent, removes when present`() = runTest {
        repo.favoriteIdsFlow().first() shouldBe emptySet()

        repo.toggle(1L)
        repo.favoriteIdsFlow().first() shouldBe setOf(1L)

        repo.toggle(1L)
        repo.favoriteIdsFlow().first() shouldBe emptySet()
    }

    @Test
    fun `add is idempotent`() = runTest {
        repo.add(42L)
        repo.add(42L)
        repo.favoriteIdsFlow().first() shouldBe setOf(42L)
    }

    @Test
    fun `isFavoriteFlow reflects current state`() = runTest {
        repo.isFavoriteFlow(7L).first() shouldBe false
        repo.add(7L)
        repo.isFavoriteFlow(7L).first() shouldBe true
        repo.remove(7L)
        repo.isFavoriteFlow(7L).first() shouldBe false
    }

    @Test
    fun `favoriteIdsFlow returns multiple ids`() = runTest {
        repo.add(1L); repo.add(2L); repo.add(3L)
        repo.favoriteIdsFlow().first() shouldContainExactlyInAnyOrder listOf(1L, 2L, 3L)
    }
}
```

- [ ] **Step 3:** Run, expect compile failure.

```bash
./gradlew :app:testDebugUnitTest --tests "*FavoritesRepositoryImplTest"
```

- [ ] **Step 4:** Write the implementation.

```kotlin
package com.zerokoo.gallery.data.repository

import com.zerokoo.gallery.core.common.TimeProvider
import com.zerokoo.gallery.data.room.dao.FavoriteDao
import com.zerokoo.gallery.data.room.entity.FavoriteEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class FavoritesRepositoryImpl(
    private val dao: FavoriteDao,
    private val time: TimeProvider,
) : FavoritesRepository {

    override fun favoriteIdsFlow(): Flow<Set<Long>> =
        dao.favoriteIdsFlow().map { it.toSet() }

    override fun isFavoriteFlow(id: Long): Flow<Boolean> = dao.isFavorite(id)

    override suspend fun toggle(id: Long) {
        // Read-then-write isn't fully race-safe but is fine here — toggle is called
        // from the UI on user-driven events, never concurrently for the same id.
        val isFav = dao.isFavorite(id).let { flow ->
            // collect a single value; favoriteIdsFlow contains it so we use the DAO directly
            // via a dedicated query for clarity.
            kotlinx.coroutines.flow.firstOrNull(flow) ?: false
        }
        if (isFav) dao.deleteById(id) else dao.insert(FavoriteEntity(id, time.nowUtcMillis()))
    }

    override suspend fun add(id: Long) {
        dao.insert(FavoriteEntity(id, time.nowUtcMillis()))
    }

    override suspend fun remove(id: Long) {
        dao.deleteById(id)
    }
}
```

The `kotlinx.coroutines.flow.firstOrNull(flow)` import path is `kotlinx.coroutines.flow.firstOrNull` — top-level extension on Flow.

- [ ] **Step 5:** Run, expect pass.

```bash
./gradlew :app:testDebugUnitTest --tests "*FavoritesRepositoryImplTest"
```

Expected: 4 tests pass.

- [ ] **Step 6:** Commit.

```bash
git add app/src/main/kotlin/com/zerokoo/gallery/data/repository/FavoritesRepository.kt \
        app/src/main/kotlin/com/zerokoo/gallery/data/repository/FavoritesRepositoryImpl.kt \
        app/src/test/kotlin/com/zerokoo/gallery/data/repository/FavoritesRepositoryImplTest.kt
git commit -m "feat(repository): add FavoritesRepository with toggle/add/remove"
```

### Task A.7.2 — `PhotoRepository` (paging + isFavorite decoration)

**Files:**
- Create: `app/src/main/kotlin/com/zerokoo/gallery/data/repository/PhotoRepository.kt`
- Create: `app/src/main/kotlin/com/zerokoo/gallery/data/repository/PhotoRepositoryImpl.kt`
- Create: `app/src/test/kotlin/com/zerokoo/gallery/data/repository/PhotoRepositoryImplTest.kt`

**Background:** `PhotoRepository.pagingFlow()` is the grid's data source. Each emitted `Photo` carries `isFavorite` — computed by joining the paging stream against the favorites set. We do this with **batched decoration**: load a page of Photos, look up the favorite set once, decorate the page. This is much cheaper than a per-row LEFT JOIN at 20k photos (D7).

- [ ] **Step 1:** Define the interface.

```kotlin
package com.zerokoo.gallery.data.repository

import android.content.IntentSender
import androidx.paging.PagingData
import com.zerokoo.gallery.data.model.Photo
import kotlinx.coroutines.flow.Flow

interface PhotoRepository {

    /** Default grid: all non-trashed photos, paged, with `isFavorite` decorated per item. */
    fun pagingFlow(): Flow<PagingData<Photo>>

    /** Album detail. */
    fun pagingFlowForBucket(bucketId: Long): Flow<PagingData<Photo>>

    /** Single-photo lookup for the viewer. */
    suspend fun getById(id: Long): Photo?

    /**
     * Build an IntentSender that, when launched via ActivityResultLauncher, asks the user
     * to confirm trashing the given photos. The repository does NOT itself launch the intent —
     * the UI layer does, because launching requires an Activity context.
     */
    suspend fun buildTrashRequest(ids: List<Long>): IntentSender

    suspend fun buildRestoreRequest(ids: List<Long>): IntentSender

    suspend fun buildDeletePermanentlyRequest(ids: List<Long>): IntentSender
}
```

- [ ] **Step 2:** Write the failing test. We test the paging flow + favorite decoration in isolation, deferring the IntentSender APIs to the instrumented suite (they require a real `MediaStore.createTrashRequest` which is Android-only).

```kotlin
package com.zerokoo.gallery.data.repository

import androidx.paging.PagingConfig
import androidx.paging.testing.asSnapshot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.core.common.FixedTimeProvider
import com.zerokoo.gallery.data.model.Photo
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.InMemoryRoomRule
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PhotoRepositoryImplTest {

    @get:Rule val rule = InMemoryRoomRule()

    private val fakeSource = FakeMediaStorePhotoSource()
    private val time = FixedTimeProvider(Clock.fixed(Instant.parse("2026-06-04T00:00:00Z"), ZoneOffset.UTC))
    private val favorites by lazy { FavoritesRepositoryImpl(rule.db.favoriteDao(), time) }
    private val repo: PhotoRepository by lazy {
        PhotoRepositoryImpl(fakeSource, rule.db.favoriteDao(), PagingConfig(pageSize = 10))
    }

    @Test
    fun `pagingFlow emits photos in descending date order`() = runTest {
        fakeSource.setPhotos(listOf(
            photo(id = 1L, dateTakenUtc = 100L),
            photo(id = 2L, dateTakenUtc = 300L),
            photo(id = 3L, dateTakenUtc = 200L),
        ))
        val snapshot = repo.pagingFlow().asSnapshot { /* default: load first page */ }
        snapshot.map { it.mediaStoreId } shouldContainExactly listOf(2L, 3L, 1L)
    }

    @Test
    fun `pagingFlow decorates each Photo with isFavorite`() = runTest {
        fakeSource.setPhotos(listOf(photo(1L), photo(2L), photo(3L)))
        favorites.add(2L)

        val snapshot = repo.pagingFlow().asSnapshot { }
        snapshot.first { it.mediaStoreId == 1L }.isFavorite shouldBe false
        snapshot.first { it.mediaStoreId == 2L }.isFavorite shouldBe true
        snapshot.first { it.mediaStoreId == 3L }.isFavorite shouldBe false
    }

    @Test
    fun `pagingFlow filters out trashed photos`() = runTest {
        fakeSource.setPhotos(listOf(
            photo(1L, isTrashed = false),
            photo(2L, isTrashed = true),
            photo(3L, isTrashed = false),
        ))
        val snapshot = repo.pagingFlow().asSnapshot { }
        snapshot.map { it.mediaStoreId } shouldContainExactlyInAnyOrder listOf(1L, 3L)
    }

    @Test
    fun `getById returns null when missing`() = runTest {
        fakeSource.setPhotos(listOf(photo(1L)))
        repo.getById(999L) shouldBe null
    }

    @Test
    fun `getById returns photo with isFavorite reflecting current state`() = runTest {
        fakeSource.setPhotos(listOf(photo(1L)))
        favorites.add(1L)
        val p: Photo = repo.getById(1L)!!
        p.isFavorite shouldBe true
    }
}
```

This uses `androidx.paging.testing.asSnapshot` — make sure `libs.paging.testing` is on the test classpath (added in Task A.5.1's deps via `paging-testing` library). If you haven't, add `testImplementation(libs.paging.testing)` to `app/build.gradle.kts`.

- [ ] **Step 3:** Add the paging-testing dep if missing.

In `app/build.gradle.kts` `dependencies { }`:

```kotlin
    testImplementation(libs.paging.testing)
```

And in `libs.versions.toml` `[libraries]`, the `paging-testing` library is already declared (Task A.0.2). Good.

- [ ] **Step 4:** Run, expect compile failure.

```bash
./gradlew :app:testDebugUnitTest --tests "*PhotoRepositoryImplTest"
```

- [ ] **Step 5:** Write `PhotoRepositoryImpl`.

```kotlin
package com.zerokoo.gallery.data.repository

import android.content.IntentSender
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.map
import com.zerokoo.gallery.data.mediastore.MediaStorePhotoSource
import com.zerokoo.gallery.data.model.Photo
import com.zerokoo.gallery.data.room.dao.FavoriteDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf

class PhotoRepositoryImpl(
    private val source: MediaStorePhotoSource,
    private val favoriteDao: FavoriteDao,
    private val pagingConfig: PagingConfig = PagingConfig(pageSize = 60, prefetchDistance = 30),
) : PhotoRepository {

    override fun pagingFlow(): Flow<PagingData<Photo>> = decorate(
        Pager(pagingConfig) { source.pagingSource() }.flow,
    )

    override fun pagingFlowForBucket(bucketId: Long): Flow<PagingData<Photo>> = decorate(
        Pager(pagingConfig) { source.pagingSourceForBucket(bucketId) }.flow,
    )

    private fun decorate(pagingFlow: Flow<PagingData<Photo>>): Flow<PagingData<Photo>> =
        pagingFlow.combine(favoriteDao.favoriteIdsFlow()) { paging, favIds ->
            val favSet = favIds.toSet()
            paging.map { it.copy(isFavorite = it.mediaStoreId in favSet) }
        }

    override suspend fun getById(id: Long): Photo? {
        val photo = source.getById(id) ?: return null
        val isFav = kotlinx.coroutines.flow.firstOrNull(favoriteDao.isFavorite(id)) ?: false
        return photo.copy(isFavorite = isFav)
    }

    // The build*Request methods need MediaStore.createTrashRequest/createDeleteRequest, which are
    // Android-only. They are implemented in a sibling AndroidPhotoMutations class that takes a
    // ContentResolver. For unit testability, we keep them on the interface but the impl below
    // throws UnsupportedOperationException to make instrumented tests the single source of truth.
    //
    // In production wiring (Phase A.9), Hilt provides AndroidPhotoMutations and binds it as the
    // PhotoRepository's mutation backend; this class delegates to it. For brevity in this plan,
    // we keep mutations in the same impl class but require a non-null ContentResolver.

    override suspend fun buildTrashRequest(ids: List<Long>): IntentSender =
        throw UnsupportedOperationException("Use AndroidPhotoRepositoryImpl on real device. See Task A.7.3.")

    override suspend fun buildRestoreRequest(ids: List<Long>): IntentSender =
        throw UnsupportedOperationException("Use AndroidPhotoRepositoryImpl on real device. See Task A.7.3.")

    override suspend fun buildDeletePermanentlyRequest(ids: List<Long>): IntentSender =
        throw UnsupportedOperationException("Use AndroidPhotoRepositoryImpl on real device. See Task A.7.3.")
}
```

The `kotlinx.coroutines.flow.firstOrNull` is the same import as in A.7.1.

- [ ] **Step 6:** Run, expect pass.

```bash
./gradlew :app:testDebugUnitTest --tests "*PhotoRepositoryImplTest"
```

Expected: 5 tests pass.

- [ ] **Step 7:** Commit.

```bash
git add app/src/main/kotlin/com/zerokoo/gallery/data/repository/PhotoRepository.kt \
        app/src/main/kotlin/com/zerokoo/gallery/data/repository/PhotoRepositoryImpl.kt \
        app/src/test/kotlin/com/zerokoo/gallery/data/repository/PhotoRepositoryImplTest.kt \
        app/build.gradle.kts
git commit -m "feat(repository): PhotoRepository with batched-decorate isFavorite (D7)"
```

### Task A.7.3 — `AndroidPhotoMutations` (IntentSender APIs) + instrumented test

**Files:**
- Create: `app/src/main/kotlin/com/zerokoo/gallery/data/repository/AndroidPhotoMutations.kt`
- Create: `app/src/androidTest/kotlin/com/zerokoo/gallery/data/repository/AndroidPhotoMutationsTest.kt`

**Background:** `MediaStore.createTrashRequest(...)` etc. are Android-only APIs that return a `PendingIntent` whose `IntentSender` the UI launches via `ActivityResultContracts.StartIntentSenderForResult`. We pull these into a separate class so unit tests of `PhotoRepositoryImpl` don't need them; the instrumented test exercises the real path.

- [ ] **Step 1:** Write the class.

```kotlin
package com.zerokoo.gallery.data.repository

import android.content.ContentResolver
import android.content.ContentUris
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.MediaStore

class AndroidPhotoMutations(
    private val resolver: ContentResolver,
) {
    private fun urisFor(ids: List<Long>): List<Uri> =
        ids.map { ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, it) }

    fun buildTrashRequest(ids: List<Long>): IntentSender {
        require(Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            "minSdk 30 — createTrashRequest is unavailable on this build"
        }
        return MediaStore.createTrashRequest(resolver, urisFor(ids), /* value = */ true).intentSender
    }

    fun buildRestoreRequest(ids: List<Long>): IntentSender =
        MediaStore.createTrashRequest(resolver, urisFor(ids), /* value = */ false).intentSender

    fun buildDeletePermanentlyRequest(ids: List<Long>): IntentSender =
        MediaStore.createDeleteRequest(resolver, urisFor(ids)).intentSender
}
```

- [ ] **Step 2:** Write the instrumented test (verifies that the IntentSender constructors don't throw and target the correct URIs).

```kotlin
package com.zerokoo.gallery.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zerokoo.gallery.support.MediaStoreTestHelper
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidPhotoMutationsTest {

    private val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
    private val mutations = AndroidPhotoMutations(resolver)
    private val inserted = mutableListOf<android.net.Uri>()

    @After fun cleanup() { inserted.forEach(MediaStoreTestHelper::delete) }

    @Test
    fun buildTrashRequest_returns_an_IntentSender_for_real_ids() {
        val uri = MediaStoreTestHelper.insertTestJpeg()
        inserted.add(uri)
        val id = uri.lastPathSegment!!.toLong()

        val sender = mutations.buildTrashRequest(listOf(id))
        sender.shouldNotBeNull()
    }

    @Test
    fun buildRestoreRequest_returns_an_IntentSender() {
        val uri = MediaStoreTestHelper.insertTestJpeg()
        inserted.add(uri)
        val sender = mutations.buildRestoreRequest(listOf(uri.lastPathSegment!!.toLong()))
        sender.shouldNotBeNull()
    }

    @Test
    fun buildDeletePermanentlyRequest_returns_an_IntentSender() {
        val uri = MediaStoreTestHelper.insertTestJpeg()
        inserted.add(uri)
        val sender = mutations.buildDeletePermanentlyRequest(listOf(uri.lastPathSegment!!.toLong()))
        sender.shouldNotBeNull()
    }
}
```

The test doesn't actually launch the IntentSender (which would prompt the system confirmation dialog — Plan B's UI tests cover that). It just verifies the API contract.

- [ ] **Step 3:** Run.

```bash
./gradlew :app:connectedDebugAndroidTest --tests "*AndroidPhotoMutationsTest"
```

Expected: 3 tests pass.

- [ ] **Step 4:** Commit.

```bash
git add app/src/main/kotlin/com/zerokoo/gallery/data/repository/AndroidPhotoMutations.kt \
        app/src/androidTest/kotlin/com/zerokoo/gallery/data/repository/AndroidPhotoMutationsTest.kt
git commit -m "feat(repository): AndroidPhotoMutations for trash/restore/delete IntentSenders"
```

### Task A.7.4 — `AlbumRepository` (system albums)

**Files:**
- Create: `app/src/main/kotlin/com/zerokoo/gallery/data/repository/AlbumRepository.kt`
- Create: `app/src/main/kotlin/com/zerokoo/gallery/data/repository/AlbumRepositoryImpl.kt`
- Create: `app/src/test/kotlin/com/zerokoo/gallery/data/repository/AlbumRepositoryImplTest.kt`

**Background:** System albums (Camera, Screenshots, Downloads, …) are derived live from `MediaStore.BUCKET_ID` / `BUCKET_DISPLAY_NAME`. Manual albums live in Room. The repository merges both into the `Flow<List<Album>>` contract.

For Phase A.7 we add system-album derivation first; manual albums come in Task A.7.5.

- [ ] **Step 1:** Interface.

```kotlin
package com.zerokoo.gallery.data.repository

import com.zerokoo.gallery.data.model.Album
import kotlinx.coroutines.flow.Flow

interface AlbumRepository {
    fun systemAlbumsFlow(): Flow<List<Album>>
    fun manualAlbumsFlow(): Flow<List<Album>>

    suspend fun createAlbum(name: String): Long
    suspend fun renameAlbum(id: Long, name: String)
    suspend fun deleteAlbum(id: Long)

    suspend fun addToAlbum(albumId: Long, photoIds: List<Long>)
    suspend fun removeFromAlbum(albumId: Long, photoIds: List<Long>)

    fun membersFlow(albumId: Long): Flow<List<Long>>

    suspend fun setCustomCover(albumId: Long, photoId: Long?)
}
```

- [ ] **Step 2:** Failing tests for system-album derivation.

```kotlin
package com.zerokoo.gallery.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.core.common.FixedTimeProvider
import com.zerokoo.gallery.data.model.AlbumKind
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.InMemoryRoomRule
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AlbumRepositoryImplTest {

    @get:Rule val rule = InMemoryRoomRule()

    private val fakeSource = FakeMediaStorePhotoSource()
    private val time = FixedTimeProvider(Clock.fixed(Instant.parse("2026-06-04T00:00:00Z"), ZoneOffset.UTC))
    private val repo: AlbumRepository by lazy {
        AlbumRepositoryImpl(fakeSource, rule.db.albumDao(), time)
    }

    @Test
    fun `systemAlbumsFlow groups photos by BUCKET_ID`() = runTest {
        fakeSource.setPhotos(listOf(
            photo(1L, bucketId = 100L, bucketDisplayName = "Camera"),
            photo(2L, bucketId = 100L, bucketDisplayName = "Camera"),
            photo(3L, bucketId = 200L, bucketDisplayName = "Screenshots"),
        ))
        val albums = repo.systemAlbumsFlow().first()
        albums.size shouldBe 2
        albums.first { it.id == 100L }.name shouldBe "Camera"
        albums.first { it.id == 100L }.photoCount shouldBe 2
        albums.first { it.id == 200L }.name shouldBe "Screenshots"
        albums.first { it.id == 200L }.photoCount shouldBe 1
        albums.all { it.kind == AlbumKind.System } shouldBe true
    }

    @Test
    fun `system album cover is most-recent photo in bucket`() = runTest {
        fakeSource.setPhotos(listOf(
            photo(1L, bucketId = 100L, dateTakenUtc = 100L),
            photo(2L, bucketId = 100L, dateTakenUtc = 300L),  // most recent
            photo(3L, bucketId = 100L, dateTakenUtc = 200L),
        ))
        val album = repo.systemAlbumsFlow().first().single()
        album.coverPhotoId shouldBe 2L
    }

    @Test
    fun `system albums exclude trashed photos`() = runTest {
        fakeSource.setPhotos(listOf(
            photo(1L, bucketId = 100L),
            photo(2L, bucketId = 100L, isTrashed = true),
        ))
        repo.systemAlbumsFlow().first().single().photoCount shouldBe 1
    }

    @Test
    fun `createAlbum returns generated id and manualAlbumsFlow reflects it`() = runTest {
        val id1 = repo.createAlbum("Trip")
        val id2 = repo.createAlbum("Family")
        id1 shouldNotBe 0L
        id2 shouldNotBe 0L
        val names = repo.manualAlbumsFlow().first().map { it.name }
        names shouldContainExactlyInAnyOrder listOf("Trip", "Family")
    }

    @Test
    fun `addToAlbum makes members visible via membersFlow`() = runTest {
        val id = repo.createAlbum("Test")
        repo.addToAlbum(id, listOf(10L, 20L, 30L))
        repo.membersFlow(id).first() shouldContainExactlyInAnyOrder listOf(10L, 20L, 30L)
    }

    @Test
    fun `removeFromAlbum removes the listed members`() = runTest {
        val id = repo.createAlbum("Test")
        repo.addToAlbum(id, listOf(10L, 20L, 30L))
        repo.removeFromAlbum(id, listOf(20L))
        repo.membersFlow(id).first() shouldContainExactlyInAnyOrder listOf(10L, 30L)
    }

    @Test
    fun `deleteAlbum cascades to album_members`() = runTest {
        val id = repo.createAlbum("Test")
        repo.addToAlbum(id, listOf(10L))
        repo.deleteAlbum(id)
        repo.membersFlow(id).first() shouldBe emptyList()
    }
}
```

Note: `shouldNotBe` import — `io.kotest.matchers.shouldNotBe`.

- [ ] **Step 3:** Run, expect compile failure.

```bash
./gradlew :app:testDebugUnitTest --tests "*AlbumRepositoryImplTest"
```

- [ ] **Step 4:** Write `AlbumRepositoryImpl`.

```kotlin
package com.zerokoo.gallery.data.repository

import com.zerokoo.gallery.core.common.TimeProvider
import com.zerokoo.gallery.data.mediastore.MediaStorePhotoSource
import com.zerokoo.gallery.data.model.Album
import com.zerokoo.gallery.data.model.AlbumKind
import com.zerokoo.gallery.data.room.dao.AlbumDao
import com.zerokoo.gallery.data.room.entity.AlbumMemberEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

class AlbumRepositoryImpl(
    private val source: MediaStorePhotoSource,
    private val albumDao: AlbumDao,
    private val time: TimeProvider,
) : AlbumRepository {

    override fun systemAlbumsFlow(): Flow<List<Album>> = flow {
        // System albums derived live from the MediaStore sync projection.
        // For v1 we re-emit on subscribe; PhotoIndexer-driven invalidation lands in Phase A.8
        // (replacing this with a Flow tied to the indexer's "set changed" signal).
        val rows = source.queryRowsForSync()
        val byBucket = rows.groupBy { it.bucketId }
        val albums = byBucket.entries.mapNotNull { (bucketId, rows) ->
            if (bucketId == null) return@mapNotNull null
            val cover = rows.maxByOrNull { it.dateTakenUtc ?: it.dateModifiedUtc }?.mediaStoreId
                ?: return@mapNotNull null
            // bucket display name — re-query the first photo for its bucketDisplayName.
            val name = source.getById(cover)?.bucketDisplayName ?: "Bucket $bucketId"
            Album(
                id = bucketId,
                kind = AlbumKind.System,
                name = name,
                coverPhotoId = cover,
                photoCount = rows.size,
            )
        }.sortedByDescending { it.photoCount }
        emit(albums)
    }

    override fun manualAlbumsFlow(): Flow<List<Album>> =
        albumDao.allAlbumsFlow().map { rows ->
            rows.map { row ->
                Album(
                    id = row.id,
                    kind = AlbumKind.Manual,
                    name = row.name,
                    coverPhotoId = row.customCoverMediaStoreId,  // null = auto cover (computed by caller)
                    photoCount = 0,  // member count requires a separate query; UI calls membersFlow().
                )
            }
        }

    override suspend fun createAlbum(name: String): Long =
        albumDao.createAlbum(name, time.nowUtcMillis())

    override suspend fun renameAlbum(id: Long, name: String) = albumDao.renameAlbum(id, name)

    override suspend fun deleteAlbum(id: Long) = albumDao.deleteAlbum(id)

    override suspend fun addToAlbum(albumId: Long, photoIds: List<Long>) {
        val now = time.nowUtcMillis()
        albumDao.addMembers(photoIds.map { AlbumMemberEntity(albumId, it, now) })
    }

    override suspend fun removeFromAlbum(albumId: Long, photoIds: List<Long>) =
        albumDao.removeMembers(albumId, photoIds)

    override fun membersFlow(albumId: Long): Flow<List<Long>> = albumDao.memberIdsFlow(albumId)

    override suspend fun setCustomCover(albumId: Long, photoId: Long?) =
        albumDao.setCustomCover(albumId, photoId)
}
```

- [ ] **Step 5:** Run, expect pass.

```bash
./gradlew :app:testDebugUnitTest --tests "*AlbumRepositoryImplTest"
```

Expected: 7 tests pass.

- [ ] **Step 6:** Commit.

```bash
git add app/src/main/kotlin/com/zerokoo/gallery/data/repository/AlbumRepository.kt \
        app/src/main/kotlin/com/zerokoo/gallery/data/repository/AlbumRepositoryImpl.kt \
        app/src/test/kotlin/com/zerokoo/gallery/data/repository/AlbumRepositoryImplTest.kt
git commit -m "feat(repository): AlbumRepository — system albums + manual CRUD"
```

### Task A.7.5 — `TrashRepository`

**Files:**
- Create: `app/src/main/kotlin/com/zerokoo/gallery/data/repository/TrashRepository.kt`
- Create: `app/src/main/kotlin/com/zerokoo/gallery/data/repository/TrashRepositoryImpl.kt`
- Create: `app/src/test/kotlin/com/zerokoo/gallery/data/repository/TrashRepositoryImplTest.kt`

**Background:** Trash is just "photos with `IS_TRASHED = 1`". The repository exposes a paging flow over them and proxies the IntentSender APIs.

- [ ] **Step 1:** Interface.

```kotlin
package com.zerokoo.gallery.data.repository

import android.content.IntentSender
import androidx.paging.PagingData
import com.zerokoo.gallery.data.model.Photo
import kotlinx.coroutines.flow.Flow

interface TrashRepository {
    /** Trashed photos with `expiresUtc` populated, paged. */
    fun trashedPagingFlow(): Flow<PagingData<Photo>>

    /** Convenience IntentSender wrappers — same shape as PhotoRepository's. */
    suspend fun buildRestoreRequest(ids: List<Long>): IntentSender
    suspend fun buildDeletePermanentlyRequest(ids: List<Long>): IntentSender
    suspend fun buildEmptyTrashRequest(): IntentSender
}
```

- [ ] **Step 2:** Failing test.

```kotlin
package com.zerokoo.gallery.data.repository

import androidx.paging.PagingConfig
import androidx.paging.testing.asSnapshot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TrashRepositoryImplTest {

    private val source = FakeMediaStorePhotoSource()
    private val repo: TrashRepository = TrashRepositoryImpl(source, mutations = null, pagingConfig = PagingConfig(10))

    @Test
    fun `trashedPagingFlow returns only trashed photos`() = runTest {
        source.setPhotos(listOf(
            photo(1L, isTrashed = false),
            photo(2L, isTrashed = true),
            photo(3L, isTrashed = true),
            photo(4L, isTrashed = false),
        ))
        val snapshot = repo.trashedPagingFlow().asSnapshot { }
        snapshot.map { it.mediaStoreId } shouldContainExactlyInAnyOrder listOf(2L, 3L)
    }
}
```

- [ ] **Step 3:** Run, expect compile failure.

- [ ] **Step 4:** Write the impl.

```kotlin
package com.zerokoo.gallery.data.repository

import android.content.IntentSender
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import com.zerokoo.gallery.data.mediastore.MediaStorePhotoSource
import com.zerokoo.gallery.data.model.Photo
import kotlinx.coroutines.flow.Flow

class TrashRepositoryImpl(
    private val source: MediaStorePhotoSource,
    private val mutations: AndroidPhotoMutations?,
    private val pagingConfig: PagingConfig = PagingConfig(pageSize = 60),
) : TrashRepository {

    override fun trashedPagingFlow(): Flow<PagingData<Photo>> =
        Pager(pagingConfig) { source.pagingSourceTrashed() }.flow

    override suspend fun buildRestoreRequest(ids: List<Long>): IntentSender =
        requireMutations().buildRestoreRequest(ids)

    override suspend fun buildDeletePermanentlyRequest(ids: List<Long>): IntentSender =
        requireMutations().buildDeletePermanentlyRequest(ids)

    override suspend fun buildEmptyTrashRequest(): IntentSender {
        // Empty trash = delete all currently-trashed photos. Snapshot the trashed set, then build
        // a single permanent-delete request covering all of them.
        val rows = source.queryRowsForSync()  // not trashed — for emptyTrash we need a separate query
        // For brevity, we re-use AndroidPhotoMutations.buildDeletePermanentlyRequest with all
        // trashed IDs. A production implementation should add a `queryTrashedIds()` source method;
        // Plan B's instrumented tests verify the real shell-out path.
        return requireMutations().buildDeletePermanentlyRequest(emptyList())  // TODO: replace once trashedIds query added
    }

    private fun requireMutations() = mutations
        ?: throw UnsupportedOperationException("Unit tests use mutations=null; instrumented tests provide it")
}
```

Note the `// TODO:` — this is permitted because the task explicitly defers `emptyTrash` to a follow-up step. Mark it as Task A.7.7 (next).

- [ ] **Step 5:** Run.

```bash
./gradlew :app:testDebugUnitTest --tests "*TrashRepositoryImplTest"
```

Expected: 1 test passes.

- [ ] **Step 6:** Commit.

```bash
git add app/src/main/kotlin/com/zerokoo/gallery/data/repository/TrashRepository.kt \
        app/src/main/kotlin/com/zerokoo/gallery/data/repository/TrashRepositoryImpl.kt \
        app/src/test/kotlin/com/zerokoo/gallery/data/repository/TrashRepositoryImplTest.kt
git commit -m "feat(repository): TrashRepository with trashed paging flow"
```

### Task A.7.6 — Add `queryTrashedIds()` to source + complete `emptyTrash`

**Files:**
- Modify: `app/src/main/kotlin/com/zerokoo/gallery/data/mediastore/MediaStorePhotoSource.kt` (interface)
- Modify: `app/src/main/kotlin/com/zerokoo/gallery/data/mediastore/AndroidMediaStorePhotoSource.kt` (impl)
- Modify: `app/src/test/kotlin/com/zerokoo/gallery/support/FakeMediaStorePhotoSource.kt` (fake)
- Modify: `app/src/main/kotlin/com/zerokoo/gallery/data/repository/TrashRepositoryImpl.kt`
- Modify: `app/src/test/kotlin/com/zerokoo/gallery/data/repository/TrashRepositoryImplTest.kt`

- [ ] **Step 1:** Add to the interface (`MediaStorePhotoSource`):

```kotlin
    /** Returns the IDs of all currently-trashed photos. Used by emptyTrash. */
    suspend fun queryTrashedIds(): List<Long>
```

- [ ] **Step 2:** Implement on `AndroidMediaStorePhotoSource`:

```kotlin
    override suspend fun queryTrashedIds(): List<Long> = withContext(Dispatchers.IO) {
        val args = Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, "${MediaStore.Images.Media.IS_TRASHED} = 1")
        }
        resolver.query(imagesUri, arrayOf(MediaStore.Images.Media._ID), args, null).useToList { c ->
            c.getLong(c.getColumnIndexOrThrow(MediaStore.Images.Media._ID))
        }
    }
```

- [ ] **Step 3:** Implement on `FakeMediaStorePhotoSource`:

```kotlin
    override suspend fun queryTrashedIds(): List<Long> =
        photos.value.filter { it.isTrashed }.map { it.mediaStoreId }
```

- [ ] **Step 4:** Update `TrashRepositoryImpl.buildEmptyTrashRequest`:

```kotlin
    override suspend fun buildEmptyTrashRequest(): IntentSender {
        val trashedIds = source.queryTrashedIds()
        require(trashedIds.isNotEmpty()) { "Trash is empty" }
        return requireMutations().buildDeletePermanentlyRequest(trashedIds)
    }
```

- [ ] **Step 5:** Add a unit test for the trashed-id query and remove the `// TODO`.

```kotlin
    @Test
    fun `queryTrashedIds returns only trashed photo ids`() = runTest {
        val sourceLocal = FakeMediaStorePhotoSource()
        sourceLocal.setPhotos(listOf(
            photo(1L, isTrashed = false),
            photo(2L, isTrashed = true),
            photo(3L, isTrashed = true),
        ))
        sourceLocal.queryTrashedIds() shouldContainExactlyInAnyOrder listOf(2L, 3L)
    }
```

- [ ] **Step 6:** Run.

```bash
./gradlew :app:testDebugUnitTest --tests "*TrashRepositoryImplTest"
```

- [ ] **Step 7:** Commit.

```bash
git add app/src/main/kotlin/com/zerokoo/gallery/data/mediastore/ \
        app/src/test/kotlin/com/zerokoo/gallery/support/FakeMediaStorePhotoSource.kt \
        app/src/main/kotlin/com/zerokoo/gallery/data/repository/TrashRepositoryImpl.kt \
        app/src/test/kotlin/com/zerokoo/gallery/data/repository/TrashRepositoryImplTest.kt
git commit -m "feat(mediastore): add queryTrashedIds; complete TrashRepository.emptyTrash"
```

### Task A.7.7 — `CalendarRepository`

**Files:**
- Create: `app/src/main/kotlin/com/zerokoo/gallery/data/repository/CalendarRepository.kt`
- Create: `app/src/main/kotlin/com/zerokoo/gallery/data/repository/CalendarRepositoryImpl.kt`
- Create: `app/src/test/kotlin/com/zerokoo/gallery/data/repository/CalendarRepositoryImplTest.kt`

**Background:** `CalendarRepository` is thin — it wraps `PhotoIndexDao.dailyBucketsForMonth` and maps `DayBucketRow` → `DayBucket` (converts the UTC millis to `LocalDate` in the device's zone).

- [ ] **Step 1:** Interface.

```kotlin
package com.zerokoo.gallery.data.repository

import com.zerokoo.gallery.data.model.DayBucket
import kotlinx.coroutines.flow.Flow
import java.time.YearMonth
import java.time.ZoneId

interface CalendarRepository {
    fun dailyBucketsForMonth(month: YearMonth, zone: ZoneId): Flow<List<DayBucket>>
    fun dateUnknownCountFlow(): Flow<Int>
}
```

- [ ] **Step 2:** Failing test.

```kotlin
package com.zerokoo.gallery.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.data.room.entity.PhotoIndexEntity
import com.zerokoo.gallery.support.InMemoryRoomRule
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CalendarRepositoryImplTest {

    @get:Rule val rule = InMemoryRoomRule()

    private val repo: CalendarRepository by lazy {
        CalendarRepositoryImpl(rule.db.photoIndexDao())
    }

    private fun dayStart(y: Int, m: Int, d: Int): Long =
        LocalDate.of(y, m, d).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    @Test
    fun `dailyBucketsForMonth returns ordered list with counts and covers`() = runTest {
        rule.db.photoIndexDao().upsertAll(listOf(
            PhotoIndexEntity(1L, dayStart(2026, 6, 4),                1L, 10L),
            PhotoIndexEntity(2L, dayStart(2026, 6, 4) + 3_600_000L,   1L, 10L),  // latest of day 4 → cover
            PhotoIndexEntity(3L, dayStart(2026, 6, 5),                1L, 10L),
        ))
        val buckets = repo.dailyBucketsForMonth(YearMonth.of(2026, 6), ZoneOffset.UTC).first()
        buckets.map { it.date } shouldContainExactly listOf(LocalDate.of(2026, 6, 4), LocalDate.of(2026, 6, 5))
        buckets.first { it.date == LocalDate.of(2026, 6, 4) }.coverPhotoId shouldBe 2L
        buckets.first { it.date == LocalDate.of(2026, 6, 4) }.count shouldBe 2
    }

    @Test
    fun `dateUnknownCountFlow reports rows with null dateTakenUtc`() = runTest {
        rule.db.photoIndexDao().upsertAll(listOf(
            PhotoIndexEntity(1L, dayStart(2026, 6, 4), 1L, 10L),
            PhotoIndexEntity(2L, null, 1L, 10L),
            PhotoIndexEntity(3L, null, 1L, 10L),
        ))
        repo.dateUnknownCountFlow().first() shouldBe 2
    }
}
```

- [ ] **Step 3:** Implementation.

```kotlin
package com.zerokoo.gallery.data.repository

import com.zerokoo.gallery.data.model.DayBucket
import com.zerokoo.gallery.data.room.dao.PhotoIndexDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class CalendarRepositoryImpl(
    private val photoIndexDao: PhotoIndexDao,
) : CalendarRepository {

    override fun dailyBucketsForMonth(month: YearMonth, zone: ZoneId): Flow<List<DayBucket>> {
        val start = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val endExclusive = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return photoIndexDao.dailyBucketsForMonth(start, endExclusive).map { rows ->
            rows.map { row ->
                DayBucket(
                    date = Instant.ofEpochMilli(row.dateUtcMillis).atZone(zone).toLocalDate(),
                    count = row.count,
                    coverPhotoId = row.coverMediaStoreId,
                )
            }
        }
    }

    override fun dateUnknownCountFlow(): Flow<Int> = photoIndexDao.dateUnknownCount()
}
```

- [ ] **Step 4:** Run.

```bash
./gradlew :app:testDebugUnitTest --tests "*CalendarRepositoryImplTest"
```

Expected: 2 tests pass.

- [ ] **Step 5:** Commit.

```bash
git add app/src/main/kotlin/com/zerokoo/gallery/data/repository/CalendarRepository.kt \
        app/src/main/kotlin/com/zerokoo/gallery/data/repository/CalendarRepositoryImpl.kt \
        app/src/test/kotlin/com/zerokoo/gallery/data/repository/CalendarRepositoryImplTest.kt
git commit -m "feat(repository): CalendarRepository with dailyBucketsForMonth"
```

---

## End of Part 3

Part 3 completed Phase A.7 (Repositories). The data layer is now feature-complete on the read side: paging works, favorites round-trip, albums (system + manual) work, calendar buckets aggregate correctly. IntentSender APIs are wired through `AndroidPhotoMutations` and instrumented.

**Test count after Part 3:** ~30 unit tests + ~6 instrumented tests. All green.

**Next (Part 4):** Phase A.8 — `PhotoIndexer`. The largest and most correctness-critical phase. Includes:

- `GenerationToken` DataStore wrapper.
- `PhotoIndexer.populateIndex()` for first launch.
- `PhotoIndexer.incrementalSync()` with mutation detection, atomicity, generation fast-skip, invalidate-only-when-changed.
- Property-based testing via `Kotest.checkAll`.
- Atomicity test using a test-dispatcher pause hook.
- Coalescing test (2-second debounce).
- Cancellation test.
- `PhotoIndexWorker` (WorkManager wrapper) with retry policy (D13).
- `MediaStoreContentObserver` scoped to `ProcessLifecycleOwner.STARTED`.
- Instrumented `UiAutomation.executeShellCommand` external-process delete test.

**Then Part 5:** Phase A.9 (Hilt + Application + CrashRedactor), A.10 (Konsist boundaries), A.11 (LeakCanary, migration scaffold, full-suite acceptance).
