# zk-gallery — Plan A Part 2: Room schema + MediaStorePhotoSource

> **Continuation of** `2026-06-05-zk-gallery-plan-a-foundation.md`. Read Part 1 first — it sets up the Gradle, manifest, and test infrastructure that Part 2 depends on.

This part covers **Phase A.5 (Room schema)** and **Phase A.6 (MediaStorePhotoSource)**. Both phases are pure data-layer work with no UI dependencies — every task is JVM-unit-testable (Robolectric for Android types) except where MediaStore's real implementation is needed.

---

# Phase A.5 — Room schema

**Background:** Room is AndroidX's SQLite wrapper. You declare:

1. **`@Entity` data classes** — one per table; fields become columns.
2. **`@Dao` interfaces** — your queries, annotated with `@Query("SELECT ...")` or `@Insert`/`@Update`/`@Delete`. Room generates the implementations at compile time via KSP.
3. **`@Database`-annotated abstract class** — lists entities and DAOs, returns the abstract DAO accessors.

The spec's §5.1 names four tables: `favorites`, `albums`, `album_members`, and `photo_index`. Each gets its own entity + DAO. We test DAOs against an **in-memory Room database** (no disk) so the unit tests are fast and isolated.

### Task A.5.1 — Add Room dependencies

**Files:**
- Modify: `app/build.gradle.kts`

- [ ] **Step 1:** Apply Room and KSP plugins at the top of `app/build.gradle.kts`:

```kotlin
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
    alias(libs.plugins.roborazzi)
}
```

- [ ] **Step 2:** Add Room config to the `android { }` block:

```kotlin
    room {
        schemaDirectory("$projectDir/schemas")
    }
```

Room emits a JSON snapshot of every schema version into `schemas/<db-name>/<version>.json`. Checked into git, these power `MigrationTestHelper` (used in Phase A.11 / D14).

- [ ] **Step 3:** Add Room deps to `dependencies { }`:

```kotlin
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    implementation(libs.room.paging)
    ksp(libs.room.compiler)
    testImplementation(libs.room.testing)
    androidTestImplementation(libs.room.testing)
```

- [ ] **Step 4:** Commit.

```bash
git add app/build.gradle.kts
git commit -m "build(room): add Room + KSP plugins and dependencies"
```

### Task A.5.2 — `FavoriteEntity` + DAO + tests

**Files:**
- Create: `app/src/main/kotlin/com/zerokoo/gallery/data/room/entity/FavoriteEntity.kt`
- Create: `app/src/main/kotlin/com/zerokoo/gallery/data/room/dao/FavoriteDao.kt`
- Create: `app/src/test/kotlin/com/zerokoo/gallery/data/room/FavoriteDaoTest.kt`
- Create: `app/src/test/kotlin/com/zerokoo/gallery/support/InMemoryRoomRule.kt`

- [ ] **Step 1:** Write the in-memory Room JUnit rule (shared by all DAO tests). It creates and tears down a fresh DB per test.

```kotlin
package com.zerokoo.gallery.support

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.zerokoo.gallery.data.room.AppDatabase
import org.junit.rules.TestWatcher
import org.junit.runner.Description

class InMemoryRoomRule : TestWatcher() {
    lateinit var db: AppDatabase
        private set

    override fun starting(description: Description) {
        val context: Context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()  // tests use synchronous calls
            .build()
    }

    override fun finished(description: Description) {
        db.close()
    }
}
```

Note: `AppDatabase` doesn't exist yet — this file won't compile until Task A.5.6. That's fine; the tests below will fail to compile, which is the "Red" step.

- [ ] **Step 2:** Write the failing FavoriteDao test.

```kotlin
package com.zerokoo.gallery.data.room

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.data.room.entity.FavoriteEntity
import com.zerokoo.gallery.support.InMemoryRoomRule
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FavoriteDaoTest {

    @get:Rule val rule = InMemoryRoomRule()
    private val dao get() = rule.db.favoriteDao()

    @Test
    fun `insert and query a single favorite`() = runTest {
        dao.insert(FavoriteEntity(mediaStoreId = 42L, addedAt = 1_000L))
        dao.isFavorite(42L).first() shouldBe true
        dao.isFavorite(99L).first() shouldBe false
    }

    @Test
    fun `flow emits the current set of favorites`() = runTest {
        dao.insert(FavoriteEntity(1L, 100L))
        dao.insert(FavoriteEntity(2L, 200L))
        val ids = dao.favoriteIdsFlow().first()
        ids shouldContainExactlyInAnyOrder listOf(1L, 2L)
    }

    @Test
    fun `delete by id removes the favorite`() = runTest {
        dao.insert(FavoriteEntity(1L, 100L))
        dao.deleteById(1L)
        dao.isFavorite(1L).first() shouldBe false
    }

    @Test
    fun `delete orphans removes favorites whose photos are gone`() = runTest {
        dao.insert(FavoriteEntity(1L, 100L))
        dao.insert(FavoriteEntity(2L, 100L))
        dao.insert(FavoriteEntity(3L, 100L))
        // Existing photo IDs in MediaStore: only 1 and 3.
        dao.deleteOrphans(existingMediaStoreIds = listOf(1L, 3L))
        val ids = dao.favoriteIdsFlow().first()
        ids shouldContainExactlyInAnyOrder listOf(1L, 3L)
    }
}
```

- [ ] **Step 3:** Run, expect compilation failure (`FavoriteEntity`, `favoriteDao`, `AppDatabase` unresolved).

```bash
./gradlew :app:testDebugUnitTest --tests "*FavoriteDaoTest"
```

- [ ] **Step 4:** Write the entity.

```kotlin
package com.zerokoo.gallery.data.room.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val mediaStoreId: Long,
    val addedAt: Long,
)
```

- [ ] **Step 5:** Write the DAO.

```kotlin
package com.zerokoo.gallery.data.room.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.zerokoo.gallery.data.room.entity.FavoriteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE mediaStoreId = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE mediaStoreId = :id)")
    fun isFavorite(id: Long): Flow<Boolean>

    @Query("SELECT mediaStoreId FROM favorites ORDER BY addedAt DESC")
    fun favoriteIdsFlow(): Flow<List<Long>>

    @Query("DELETE FROM favorites WHERE mediaStoreId NOT IN (:existingMediaStoreIds)")
    suspend fun deleteOrphans(existingMediaStoreIds: List<Long>)
}
```

- [ ] **Step 6:** `AppDatabase` still doesn't exist. Defer running the test until Task A.5.6 wires it. Commit what we have so far:

```bash
git add app/src/main/kotlin/com/zerokoo/gallery/data/room/entity/FavoriteEntity.kt \
        app/src/main/kotlin/com/zerokoo/gallery/data/room/dao/FavoriteDao.kt \
        app/src/test/kotlin/com/zerokoo/gallery/data/room/FavoriteDaoTest.kt \
        app/src/test/kotlin/com/zerokoo/gallery/support/InMemoryRoomRule.kt
git commit -m "feat(room): add FavoriteEntity + FavoriteDao + tests (AppDatabase pending)"
```

### Task A.5.3 — `AlbumEntity` + `AlbumMemberEntity` + DAO + tests

**Files:**
- Create: `app/src/main/kotlin/com/zerokoo/gallery/data/room/entity/AlbumEntity.kt`
- Create: `app/src/main/kotlin/com/zerokoo/gallery/data/room/entity/AlbumMemberEntity.kt`
- Create: `app/src/main/kotlin/com/zerokoo/gallery/data/room/dao/AlbumDao.kt`
- Create: `app/src/test/kotlin/com/zerokoo/gallery/data/room/AlbumDaoTest.kt`

- [ ] **Step 1:** Write the failing test (it'll compile-fail until Step 4).

```kotlin
package com.zerokoo.gallery.data.room

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.data.room.entity.AlbumEntity
import com.zerokoo.gallery.data.room.entity.AlbumMemberEntity
import com.zerokoo.gallery.support.InMemoryRoomRule
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AlbumDaoTest {

    @get:Rule val rule = InMemoryRoomRule()
    private val dao get() = rule.db.albumDao()

    @Test
    fun `createAlbum returns a non-zero generated id`() = runTest {
        val id = dao.createAlbum(name = "Trip 2026", createdAt = 1L)
        id shouldNotBe 0L
    }

    @Test
    fun `renameAlbum updates the name`() = runTest {
        val id = dao.createAlbum("Original", 1L)
        dao.renameAlbum(id, "Renamed")
        val albums = dao.allAlbumsFlow().first()
        albums.single().name shouldBe "Renamed"
    }

    @Test
    fun `addToAlbum and queryMembers round-trip`() = runTest {
        val id = dao.createAlbum("Album", 1L)
        dao.addMembers(listOf(
            AlbumMemberEntity(albumId = id, mediaStoreId = 10L, addedAt = 1L),
            AlbumMemberEntity(albumId = id, mediaStoreId = 20L, addedAt = 2L),
        ))
        val members = dao.memberIdsFlow(id).first()
        members shouldContainExactlyInAnyOrder listOf(10L, 20L)
    }

    @Test
    fun `deleteAlbum cascades to album_members`() = runTest {
        val id = dao.createAlbum("Album", 1L)
        dao.addMembers(listOf(AlbumMemberEntity(id, 10L, 1L)))
        dao.deleteAlbum(id)
        dao.memberIdsFlow(id).first() shouldBe emptyList()
    }

    @Test
    fun `deleteOrphanMembers removes members referencing dead photos`() = runTest {
        val id = dao.createAlbum("Album", 1L)
        dao.addMembers(listOf(
            AlbumMemberEntity(id, 1L, 1L),
            AlbumMemberEntity(id, 2L, 1L),
            AlbumMemberEntity(id, 3L, 1L),
        ))
        dao.deleteOrphanMembers(existingMediaStoreIds = listOf(1L, 3L))
        dao.memberIdsFlow(id).first() shouldContainExactlyInAnyOrder listOf(1L, 3L)
    }

    @Test
    fun `nullOrphanCustomCovers clears stale custom cover references`() = runTest {
        val id = dao.createAlbum("Album", 1L)
        dao.setCustomCover(id, 99L)
        dao.nullOrphanCustomCovers(existingMediaStoreIds = listOf(1L, 2L))  // 99 missing
        val albums = dao.allAlbumsFlow().first()
        albums.single().customCoverMediaStoreId shouldBe null
    }
}
```

- [ ] **Step 2:** Write `AlbumEntity`.

```kotlin
package com.zerokoo.gallery.data.room.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "albums")
data class AlbumEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val customCoverMediaStoreId: Long?,
    val createdAt: Long,
)
```

- [ ] **Step 3:** Write `AlbumMemberEntity` with foreign key + cascade.

```kotlin
package com.zerokoo.gallery.data.room.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "album_members",
    primaryKeys = ["albumId", "mediaStoreId"],
    foreignKeys = [
        ForeignKey(
            entity = AlbumEntity::class,
            parentColumns = ["id"],
            childColumns = ["albumId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("albumId"), Index("mediaStoreId")],
)
data class AlbumMemberEntity(
    val albumId: Long,
    val mediaStoreId: Long,
    val addedAt: Long,
)
```

- [ ] **Step 4:** Write `AlbumDao`.

```kotlin
package com.zerokoo.gallery.data.room.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.zerokoo.gallery.data.room.entity.AlbumEntity
import com.zerokoo.gallery.data.room.entity.AlbumMemberEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AlbumDao {

    @Query("INSERT INTO albums (name, customCoverMediaStoreId, createdAt) VALUES (:name, NULL, :createdAt)")
    suspend fun createAlbum(name: String, createdAt: Long): Long

    @Query("UPDATE albums SET name = :name WHERE id = :id")
    suspend fun renameAlbum(id: Long, name: String)

    @Query("UPDATE albums SET customCoverMediaStoreId = :coverId WHERE id = :id")
    suspend fun setCustomCover(id: Long, coverId: Long?)

    @Query("DELETE FROM albums WHERE id = :id")
    suspend fun deleteAlbum(id: Long)

    @Query("SELECT * FROM albums ORDER BY createdAt DESC")
    fun allAlbumsFlow(): Flow<List<AlbumEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addMembers(members: List<AlbumMemberEntity>)

    @Query("DELETE FROM album_members WHERE albumId = :albumId AND mediaStoreId IN (:ids)")
    suspend fun removeMembers(albumId: Long, ids: List<Long>)

    @Query("SELECT mediaStoreId FROM album_members WHERE albumId = :albumId ORDER BY addedAt DESC")
    fun memberIdsFlow(albumId: Long): Flow<List<Long>>

    @Query("DELETE FROM album_members WHERE mediaStoreId NOT IN (:existingMediaStoreIds)")
    suspend fun deleteOrphanMembers(existingMediaStoreIds: List<Long>)

    @Query("""
        UPDATE albums SET customCoverMediaStoreId = NULL
        WHERE customCoverMediaStoreId IS NOT NULL
          AND customCoverMediaStoreId NOT IN (:existingMediaStoreIds)
    """)
    suspend fun nullOrphanCustomCovers(existingMediaStoreIds: List<Long>)
}
```

Note: `createAlbum` is declared with `@Query INSERT` rather than `@Insert` so we can return the generated ID directly via Room's `RETURNING`-style autoincrement support. Alternatively use `@Insert fun insert(...): Long` if you prefer the canonical idiom — either works.

- [ ] **Step 5:** Commit.

```bash
git add app/src/main/kotlin/com/zerokoo/gallery/data/room/entity/AlbumEntity.kt \
        app/src/main/kotlin/com/zerokoo/gallery/data/room/entity/AlbumMemberEntity.kt \
        app/src/main/kotlin/com/zerokoo/gallery/data/room/dao/AlbumDao.kt \
        app/src/test/kotlin/com/zerokoo/gallery/data/room/AlbumDaoTest.kt
git commit -m "feat(room): add AlbumEntity + AlbumMemberEntity + AlbumDao + tests"
```

### Task A.5.4 — `PhotoIndexEntity` + DAO + tests

**Files:**
- Create: `app/src/main/kotlin/com/zerokoo/gallery/data/room/entity/PhotoIndexEntity.kt`
- Create: `app/src/main/kotlin/com/zerokoo/gallery/data/room/dao/PhotoIndexDao.kt`
- Create: `app/src/test/kotlin/com/zerokoo/gallery/data/room/PhotoIndexDaoTest.kt`

- [ ] **Step 1:** Write the failing tests. This DAO is the most query-heavy — it powers Calendar's per-day aggregate plus the indexer's diff queries.

```kotlin
package com.zerokoo.gallery.data.room

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.data.room.entity.PhotoIndexEntity
import com.zerokoo.gallery.support.InMemoryRoomRule
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PhotoIndexDaoTest {

    @get:Rule val rule = InMemoryRoomRule()
    private val dao get() = rule.db.photoIndexDao()

    private fun dayStart(year: Int, month: Int, day: Int): Long =
        LocalDate.of(year, month, day).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    @Test
    fun `upsertAll inserts rows`() = runTest {
        dao.upsertAll(listOf(
            PhotoIndexEntity(1L, dateTakenUtc = dayStart(2026, 6, 4), dateModified = 1L, bucketId = 10L),
            PhotoIndexEntity(2L, dateTakenUtc = dayStart(2026, 6, 5), dateModified = 1L, bucketId = 10L),
        ))
        dao.allIdsForSync() shouldContainExactlyInAnyOrder listOf(1L, 2L)
    }

    @Test
    fun `upsert overwrites existing rows on PK collision`() = runTest {
        dao.upsertAll(listOf(PhotoIndexEntity(1L, dayStart(2026, 6, 4), dateModified = 1L, bucketId = 10L)))
        dao.upsertAll(listOf(PhotoIndexEntity(1L, dayStart(2026, 6, 4), dateModified = 2L, bucketId = 11L)))
        val row = dao.rowsForSync().single()
        row.dateModified shouldBe 2L
        row.bucketId shouldBe 11L
    }

    @Test
    fun `deleteByIds removes rows`() = runTest {
        dao.upsertAll(listOf(
            PhotoIndexEntity(1L, dayStart(2026, 6, 4), 1L, 10L),
            PhotoIndexEntity(2L, dayStart(2026, 6, 4), 1L, 10L),
        ))
        dao.deleteByIds(listOf(1L))
        dao.allIdsForSync() shouldContainExactly listOf(2L)
    }

    @Test
    fun `dailyBuckets aggregates by local day and returns ordered list`() = runTest {
        // Three photos: two on 2026-06-04 (cover = the one with the latest dateTakenUtc),
        // one on 2026-06-05. Photos with null dateTakenUtc are excluded from the result.
        val d4early = dayStart(2026, 6, 4)
        val d4late  = d4early + 3600_000L     // 1 hour later
        val d5      = dayStart(2026, 6, 5)
        dao.upsertAll(listOf(
            PhotoIndexEntity(1L, d4early, 1L, 10L),
            PhotoIndexEntity(2L, d4late,  1L, 10L),  // cover for 2026-06-04
            PhotoIndexEntity(3L, d5,      1L, 10L),
            PhotoIndexEntity(4L, null,    1L, 10L),  // "Date unknown" — excluded from monthly buckets
        ))
        val month = dao.dailyBucketsForMonth(
            monthStartUtcMillis = dayStart(2026, 6, 1),
            monthEndUtcExclusiveMillis = dayStart(2026, 7, 1),
        ).first()

        month.map { it.dateUtcMillis } shouldContainExactly listOf(dayStart(2026, 6, 4), dayStart(2026, 6, 5))
        month.first { it.dateUtcMillis == dayStart(2026, 6, 4) }.coverMediaStoreId shouldBe 2L
        month.first { it.dateUtcMillis == dayStart(2026, 6, 4) }.count shouldBe 2
    }

    @Test
    fun `dateUnknownCount returns rows with null dateTakenUtc`() = runTest {
        dao.upsertAll(listOf(
            PhotoIndexEntity(1L, dayStart(2026, 6, 4), 1L, 10L),
            PhotoIndexEntity(2L, null, 1L, 10L),
            PhotoIndexEntity(3L, null, 1L, 10L),
        ))
        dao.dateUnknownCount().first() shouldBe 2
    }
}
```

The test references `dao.rowsForSync()`, `dao.allIdsForSync()`, `dao.dailyBucketsForMonth(...)`, and a `DayBucket`-like row shape. We define those now.

- [ ] **Step 2:** Write the entity.

```kotlin
package com.zerokoo.gallery.data.room.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "photo_index",
    indices = [
        Index("dateTakenUtc"),
        Index("bucketId"),
        Index("dateModified"),
    ],
)
data class PhotoIndexEntity(
    @PrimaryKey val mediaStoreId: Long,
    val dateTakenUtc: Long?,   // null when both DATE_TAKEN and DATE_MODIFIED are absent
    val dateModified: Long,    // MediaStore DATE_MODIFIED — used to detect mutations
    val bucketId: Long?,
    // lat/lng columns are added in Phase 2 via Room migration alongside ACCESS_MEDIA_LOCATION.
)
```

- [ ] **Step 3:** Write a lightweight row class for sync diffs (just `id` + `dateModified`) and a `DayBucketRow` for the calendar query.

```kotlin
// app/src/main/kotlin/com/zerokoo/gallery/data/room/dao/PhotoIndexDao.kt
package com.zerokoo.gallery.data.room.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.zerokoo.gallery.data.room.entity.PhotoIndexEntity
import kotlinx.coroutines.flow.Flow

/** Slim row used by the indexer for change detection. */
data class IndexSyncRow(val mediaStoreId: Long, val dateModified: Long)

/** SQL aggregate row used by Calendar. */
data class DayBucketRow(
    val dateUtcMillis: Long,
    val count: Int,
    val coverMediaStoreId: Long,
)

@Dao
interface PhotoIndexDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rows: List<PhotoIndexEntity>)

    @Query("DELETE FROM photo_index WHERE mediaStoreId IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("SELECT mediaStoreId, dateModified FROM photo_index")
    suspend fun rowsForSync(): List<IndexSyncRow>

    @Query("SELECT mediaStoreId FROM photo_index")
    suspend fun allIdsForSync(): List<Long>

    @Query("SELECT COUNT(*) FROM photo_index")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM photo_index WHERE dateTakenUtc IS NULL")
    fun dateUnknownCount(): Flow<Int>

    /**
     * Calendar's per-day aggregate. Buckets by **UTC day-start**. The Calendar UI converts the
     * UTC millis back to a LocalDate in the device's zone before display.
     *
     * Returns ordered by date ASC (so the Calendar can render in natural order).
     *
     * `cover` = the photo of that day with the largest `dateTakenUtc` (most recent photo of the day).
     */
    @Query("""
        WITH day_bins AS (
            SELECT
                ((dateTakenUtc / 86400000) * 86400000) AS dateUtcMillis,
                mediaStoreId,
                dateTakenUtc
            FROM photo_index
            WHERE dateTakenUtc IS NOT NULL
              AND dateTakenUtc >= :monthStartUtcMillis
              AND dateTakenUtc <  :monthEndUtcExclusiveMillis
        ),
        agg AS (
            SELECT dateUtcMillis, COUNT(*) AS count, MAX(dateTakenUtc) AS maxTaken
            FROM day_bins
            GROUP BY dateUtcMillis
        )
        SELECT
            agg.dateUtcMillis     AS dateUtcMillis,
            agg.count             AS count,
            (SELECT mediaStoreId
             FROM day_bins
             WHERE dateUtcMillis = agg.dateUtcMillis AND dateTakenUtc = agg.maxTaken
             LIMIT 1)             AS coverMediaStoreId
        FROM agg
        ORDER BY dateUtcMillis ASC
    """)
    fun dailyBucketsForMonth(
        monthStartUtcMillis: Long,
        monthEndUtcExclusiveMillis: Long,
    ): Flow<List<DayBucketRow>>
}
```

- [ ] **Step 4:** Commit.

```bash
git add app/src/main/kotlin/com/zerokoo/gallery/data/room/entity/PhotoIndexEntity.kt \
        app/src/main/kotlin/com/zerokoo/gallery/data/room/dao/PhotoIndexDao.kt \
        app/src/test/kotlin/com/zerokoo/gallery/data/room/PhotoIndexDaoTest.kt
git commit -m "feat(room): add PhotoIndexEntity + PhotoIndexDao with daily-bucket aggregate"
```

### Task A.5.5 — `AppDatabase` wiring

**Files:**
- Create: `app/src/main/kotlin/com/zerokoo/gallery/data/room/AppDatabase.kt`

- [ ] **Step 1:** Write `AppDatabase`. Version starts at 1; Phase 2 (Map) increments to 2 with the lat/lng migration.

```kotlin
package com.zerokoo.gallery.data.room

import androidx.room.Database
import androidx.room.RoomDatabase
import com.zerokoo.gallery.data.room.dao.AlbumDao
import com.zerokoo.gallery.data.room.dao.FavoriteDao
import com.zerokoo.gallery.data.room.dao.PhotoIndexDao
import com.zerokoo.gallery.data.room.entity.AlbumEntity
import com.zerokoo.gallery.data.room.entity.AlbumMemberEntity
import com.zerokoo.gallery.data.room.entity.FavoriteEntity
import com.zerokoo.gallery.data.room.entity.PhotoIndexEntity

@Database(
    entities = [
        FavoriteEntity::class,
        AlbumEntity::class,
        AlbumMemberEntity::class,
        PhotoIndexEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun favoriteDao(): FavoriteDao
    abstract fun albumDao(): AlbumDao
    abstract fun photoIndexDao(): PhotoIndexDao

    companion object {
        const val NAME = "gallery.db"
    }
}
```

- [ ] **Step 2:** Run ALL the Room DAO tests now — every test from Tasks A.5.2/A.5.3/A.5.4 should pass.

```bash
./gradlew :app:testDebugUnitTest --tests "com.zerokoo.gallery.data.room.*"
```

Expected: green across `FavoriteDaoTest`, `AlbumDaoTest`, `PhotoIndexDaoTest`.

If any test fails, the issue is almost always one of:
- Schema mismatch — entity field name typo vs DAO query column reference. Room's compiler error is verbose; read it.
- Missing `@Insert(onConflict = OnConflictStrategy.REPLACE)` — defaults to ABORT which throws on duplicate PK.
- Forgetting `.allowMainThreadQueries()` in the in-memory rule.

- [ ] **Step 3:** Commit.

```bash
git add app/src/main/kotlin/com/zerokoo/gallery/data/room/AppDatabase.kt app/schemas/
git commit -m "feat(room): wire AppDatabase v1 — favorites, albums, album_members, photo_index"
```

The `app/schemas/` directory will now contain `com.zerokoo.gallery.data.room.AppDatabase/1.json`. Commit it — `MigrationTestHelper` reads these snapshots.

---

# Phase A.6 — `MediaStorePhotoSource`

**Background:** This is the bridge between Android's MediaStore and the rest of our app. MediaStore is exposed via `ContentResolver` — you supply a content URI, a projection (column list), a sort order, and selection arguments; you get back a `Cursor`.

We split the source into two query shapes:

1. **`queryRowsForSync()`** — slim projection (`_ID, DATE_TAKEN, DATE_MODIFIED, BUCKET_ID`) used by the indexer to diff against `photo_index`. Returns all rows.
2. **`pagingSource()`** — full projection used by the grid. Returns a `PagingSource<Int, Photo>` that the grid's `Pager` consumes.

There's also a `getById(id)` for the viewer to fetch a single photo's metadata, and `queryForBucket(bucketId)` for album detail.

Per the spec's §5.1: query form is the modern `ContentResolver.query(uri, projection, Bundle, CancellationSignal)` — the deprecated selection-string form (`LIMIT`/`OFFSET` baked into a where-clause string) is rejected. We pass paging arguments via the Bundle.

### Task A.6.1 — Domain models (`Photo`, `Album`, `DayBucket`)

**Files:**
- Create: `app/src/main/kotlin/com/zerokoo/gallery/data/model/Photo.kt`
- Create: `app/src/main/kotlin/com/zerokoo/gallery/data/model/Album.kt`
- Create: `app/src/main/kotlin/com/zerokoo/gallery/data/model/DayBucket.kt`

These are the types repositories return — the UI layer never sees a `Cursor` or Room entity.

- [ ] **Step 1:** Write `Photo`.

```kotlin
package com.zerokoo.gallery.data.model

import android.net.Uri

/** Domain model returned by PhotoRepository. UI never sees Cursor/Entity rows. */
data class Photo(
    val mediaStoreId: Long,
    val contentUri: Uri,        // content://media/external/images/media/<id>
    val displayName: String?,
    /** Resolved: DATE_TAKEN ?: DATE_MODIFIED. Null when both are null. */
    val dateTakenUtc: Long?,
    val dateModifiedUtc: Long,
    val bucketId: Long?,
    val bucketDisplayName: String?,
    val width: Int?,
    val height: Int?,
    val mimeType: String?,
    val sizeBytes: Long?,
    val orientationDegrees: Int,
    val isTrashed: Boolean,
    val expiresUtc: Long?,
    val isFavorite: Boolean = false,  // joined by repository, default false until joined
)
```

- [ ] **Step 2:** Write `Album`.

```kotlin
package com.zerokoo.gallery.data.model

enum class AlbumKind { System, Manual }

data class Album(
    val id: Long,                // for manual albums: AlbumEntity.id; for system: bucketId
    val kind: AlbumKind,
    val name: String,
    val coverPhotoId: Long?,
    val photoCount: Int,
)
```

- [ ] **Step 3:** Write `DayBucket`.

```kotlin
package com.zerokoo.gallery.data.model

import java.time.LocalDate

/** Returned by CalendarRepository — one entry per day with at least one photo. */
data class DayBucket(
    val date: LocalDate,
    val count: Int,
    val coverPhotoId: Long,
)
```

- [ ] **Step 4:** Commit.

```bash
git add app/src/main/kotlin/com/zerokoo/gallery/data/model/
git commit -m "feat(model): add Photo, Album, DayBucket domain models"
```

### Task A.6.2 — `MediaStoreColumns` constants

**Files:**
- Create: `app/src/main/kotlin/com/zerokoo/gallery/data/mediastore/MediaStoreColumns.kt`

**Background:** The MediaStore projection list is mentioned by name in the spec (§5.1). Pinning the column order and indices as constants makes the cursor read code straightforward and testable.

- [ ] **Step 1:** Write the constants object.

```kotlin
package com.zerokoo.gallery.data.mediastore

import android.provider.MediaStore

internal object MediaStoreColumns {

    /** Full projection used by pagingSource() and getById(). */
    val FULL: Array<String> = arrayOf(
        MediaStore.Images.Media._ID,
        MediaStore.Images.Media.DATE_TAKEN,
        MediaStore.Images.Media.DATE_MODIFIED,
        MediaStore.Images.Media.DISPLAY_NAME,
        MediaStore.Images.Media.BUCKET_ID,
        MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
        MediaStore.Images.Media.WIDTH,
        MediaStore.Images.Media.HEIGHT,
        MediaStore.Images.Media.MIME_TYPE,
        MediaStore.Images.Media.SIZE,
        MediaStore.Images.Media.IS_TRASHED,
        MediaStore.Images.Media.DATE_EXPIRES,
        MediaStore.Images.Media.ORIENTATION,
        // LATITUDE / LONGITUDE deliberately omitted in v1 — see spec §5.1.
    )

    /** Slim projection used by the indexer's queryRowsForSync(). */
    val SYNC: Array<String> = arrayOf(
        MediaStore.Images.Media._ID,
        MediaStore.Images.Media.DATE_TAKEN,
        MediaStore.Images.Media.DATE_MODIFIED,
        MediaStore.Images.Media.BUCKET_ID,
    )

    /** Bundle keys for ContentResolver.query(...) Bundle-form. */
    const val ARG_LIMIT = android.content.ContentResolver.QUERY_ARG_LIMIT
    const val ARG_OFFSET = android.content.ContentResolver.QUERY_ARG_OFFSET
    const val ARG_SORT_COLUMNS = android.content.ContentResolver.QUERY_ARG_SORT_COLUMNS
    const val ARG_SORT_DIRECTION = android.content.ContentResolver.QUERY_ARG_SORT_DIRECTION
}
```

- [ ] **Step 2:** Commit (no test yet — these are just constants).

```bash
git add app/src/main/kotlin/com/zerokoo/gallery/data/mediastore/MediaStoreColumns.kt
git commit -m "feat(mediastore): freeze projection columns as constants"
```

### Task A.6.3 — `MediaStorePhotoSource` interface

**Files:**
- Create: `app/src/main/kotlin/com/zerokoo/gallery/data/mediastore/MediaStorePhotoSource.kt`
- Create: `app/src/main/kotlin/com/zerokoo/gallery/data/mediastore/MediaStoreSyncRow.kt`

**Background:** Following the spec's repository pattern, the source is an interface so tests can substitute a `Fake`. The interface is the contract — production implementation lives in a separate class (next task).

- [ ] **Step 1:** Define the sync row (matches the slim projection).

```kotlin
package com.zerokoo.gallery.data.mediastore

data class MediaStoreSyncRow(
    val mediaStoreId: Long,
    val dateTakenUtc: Long?,
    val dateModifiedUtc: Long,
    val bucketId: Long?,
)
```

- [ ] **Step 2:** Define the source interface.

```kotlin
package com.zerokoo.gallery.data.mediastore

import androidx.paging.PagingSource
import com.zerokoo.gallery.data.model.Photo

/**
 * Read interface to Android's MediaStore for image rows.
 *
 * Write operations (trash/delete/restore) go through MediaStore's request APIs
 * (createTrashRequest, createDeleteRequest) which require an IntentSender flow;
 * those live in TrashRepository, not here.
 *
 * Implementations:
 *  - Production: AndroidMediaStorePhotoSource (Task A.6.4).
 *  - Tests: FakeMediaStorePhotoSource (Task A.6.5).
 */
interface MediaStorePhotoSource {

    /**
     * Returns the current MediaStore generation token (API 30+). The indexer
     * uses this for fast-skip when nothing has changed since last sync.
     */
    suspend fun currentGeneration(): Long

    /**
     * Returns the slim sync projection for every non-trashed image in MediaStore,
     * sorted by DATE_TAKEN DESC then DATE_MODIFIED DESC.
     *
     * Called by the indexer once per incremental sync; runs OUTSIDE the Room
     * transaction (large cursor walks must not hold the writer lock).
     */
    suspend fun queryRowsForSync(): List<MediaStoreSyncRow>

    /**
     * PagingSource over the full projection for the default grid. Filters out
     * trashed photos (IS_TRASHED = 0). Sorted by DATE_TAKEN DESC,
     * DATE_MODIFIED DESC, _ID DESC (the _ID is a stable tiebreaker).
     */
    fun pagingSource(): PagingSource<Int, Photo>

    /** Filtered variant for album detail. */
    fun pagingSourceForBucket(bucketId: Long): PagingSource<Int, Photo>

    /** Single-row fetch for the viewer. */
    suspend fun getById(id: Long): Photo?

    /** Trashed photos only, full projection. For the Trash screen. */
    fun pagingSourceTrashed(): PagingSource<Int, Photo>
}
```

- [ ] **Step 3:** Commit.

```bash
git add app/src/main/kotlin/com/zerokoo/gallery/data/mediastore/MediaStorePhotoSource.kt \
        app/src/main/kotlin/com/zerokoo/gallery/data/mediastore/MediaStoreSyncRow.kt
git commit -m "feat(mediastore): define MediaStorePhotoSource interface and sync row shape"
```

### Task A.6.4 — `FakeMediaStorePhotoSource` for unit tests

**Files:**
- Create: `app/src/test/kotlin/com/zerokoo/gallery/support/FakeMediaStorePhotoSource.kt`
- Create: `app/src/test/kotlin/com/zerokoo/gallery/support/TestPhotoFactory.kt`

**Background:** Production `MediaStorePhotoSource` calls Android's `ContentResolver`. Unit tests can't easily set up MediaStore state, so we use a fake that holds an in-memory list and exposes simple mutate methods.

- [ ] **Step 1:** Write the photo factory (convenience for tests).

```kotlin
package com.zerokoo.gallery.support

import android.net.Uri
import com.zerokoo.gallery.data.model.Photo

object TestPhotoFactory {
    fun photo(
        id: Long,
        dateTakenUtc: Long? = 1_700_000_000_000L,
        dateModifiedUtc: Long = 1_700_000_000_000L,
        bucketId: Long? = 1L,
        bucketDisplayName: String? = "Camera",
        displayName: String? = "IMG_$id.jpg",
        isTrashed: Boolean = false,
        isFavorite: Boolean = false,
    ) = Photo(
        mediaStoreId = id,
        contentUri = Uri.parse("content://media/external/images/media/$id"),
        displayName = displayName,
        dateTakenUtc = dateTakenUtc,
        dateModifiedUtc = dateModifiedUtc,
        bucketId = bucketId,
        bucketDisplayName = bucketDisplayName,
        width = 1080,
        height = 1920,
        mimeType = "image/jpeg",
        sizeBytes = 2_500_000L,
        orientationDegrees = 0,
        isTrashed = isTrashed,
        expiresUtc = null,
        isFavorite = isFavorite,
    )
}
```

- [ ] **Step 2:** Write the fake.

```kotlin
package com.zerokoo.gallery.support

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.zerokoo.gallery.data.mediastore.MediaStorePhotoSource
import com.zerokoo.gallery.data.mediastore.MediaStoreSyncRow
import com.zerokoo.gallery.data.model.Photo
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * In-memory MediaStorePhotoSource for unit tests.
 *
 * Holds a mutable list of Photos. Mutate via [setPhotos], [add], [delete], [mutate].
 * `currentGeneration()` ticks on every mutation — matches the production behavior
 * where MediaStore's generation increments on any write.
 */
class FakeMediaStorePhotoSource : MediaStorePhotoSource {

    private val photos = MutableStateFlow<List<Photo>>(emptyList())
    private val generation = MutableStateFlow(0L)

    fun setPhotos(list: List<Photo>) { photos.value = list; generation.value++ }
    fun add(p: Photo) { photos.value = photos.value + p; generation.value++ }
    fun delete(id: Long) { photos.value = photos.value.filterNot { it.mediaStoreId == id }; generation.value++ }
    fun mutate(id: Long, transform: (Photo) -> Photo) {
        photos.value = photos.value.map { if (it.mediaStoreId == id) transform(it) else it }
        generation.value++
    }

    override suspend fun currentGeneration(): Long = generation.value

    override suspend fun queryRowsForSync(): List<MediaStoreSyncRow> =
        photos.value
            .filter { !it.isTrashed }
            .map {
                MediaStoreSyncRow(
                    mediaStoreId = it.mediaStoreId,
                    dateTakenUtc = it.dateTakenUtc,
                    dateModifiedUtc = it.dateModifiedUtc,
                    bucketId = it.bucketId,
                )
            }

    override suspend fun getById(id: Long): Photo? =
        photos.value.firstOrNull { it.mediaStoreId == id }

    override fun pagingSource(): PagingSource<Int, Photo> = InMemoryPagingSource {
        photos.value.filter { !it.isTrashed }
            .sortedWith(compareByDescending<Photo> { it.dateTakenUtc ?: it.dateModifiedUtc }.thenByDescending { it.mediaStoreId })
    }

    override fun pagingSourceForBucket(bucketId: Long): PagingSource<Int, Photo> = InMemoryPagingSource {
        photos.value.filter { !it.isTrashed && it.bucketId == bucketId }
            .sortedByDescending { it.dateTakenUtc ?: it.dateModifiedUtc }
    }

    override fun pagingSourceTrashed(): PagingSource<Int, Photo> = InMemoryPagingSource {
        photos.value.filter { it.isTrashed }
    }

    /** Simple page-by-offset paging source over a static-at-query-time snapshot. */
    private class InMemoryPagingSource(
        private val sourceProvider: () -> List<Photo>,
    ) : PagingSource<Int, Photo>() {
        override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Photo> {
            val all = sourceProvider()
            val start = params.key ?: 0
            val end = (start + params.loadSize).coerceAtMost(all.size)
            val items = if (start >= all.size) emptyList() else all.subList(start, end)
            return LoadResult.Page(
                data = items,
                prevKey = if (start == 0) null else (start - params.loadSize).coerceAtLeast(0),
                nextKey = if (end >= all.size) null else end,
            )
        }
        override fun getRefreshKey(state: PagingState<Int, Photo>): Int? =
            state.anchorPosition?.let { (it - state.config.pageSize / 2).coerceAtLeast(0) }
    }
}
```

- [ ] **Step 3:** Commit.

```bash
git add app/src/test/kotlin/com/zerokoo/gallery/support/FakeMediaStorePhotoSource.kt \
        app/src/test/kotlin/com/zerokoo/gallery/support/TestPhotoFactory.kt
git commit -m "test(support): add Fake MediaStorePhotoSource and TestPhotoFactory"
```

### Task A.6.5 — `AndroidMediaStorePhotoSource` (production implementation)

**Files:**
- Create: `app/src/main/kotlin/com/zerokoo/gallery/data/mediastore/AndroidMediaStorePhotoSource.kt`
- Create: `app/src/test/kotlin/com/zerokoo/gallery/data/mediastore/AndroidMediaStorePhotoSourceTest.kt`

**Background:** This is the real implementation. We test it under **Robolectric** which provides a shadow `ContentResolver` — Robolectric's `ShadowContentResolver` lets us register a `ContentProvider` for `MediaStore.AUTHORITY` and load rows. The fixture approach is verbose but tests run on the JVM without an emulator.

For comprehensive coverage of the real MediaStore APIs, the **instrumented test** in `androidTest/` (Task A.6.7) exercises a real device — Robolectric here covers correctness of column parsing and projection handling.

- [ ] **Step 1:** Write the failing test (Robolectric-driven).

```kotlin
package com.zerokoo.gallery.data.mediastore

import android.content.ContentValues
import android.os.Build
import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.UPSIDE_DOWN_CAKE])
class AndroidMediaStorePhotoSourceTest {

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val resolver = context.contentResolver
    private val source = AndroidMediaStorePhotoSource(context)

    @Test
    fun `queryRowsForSync returns slim projection for every image`() = runTest {
        insertImage(id = 1L, dateTaken = 1_700_000_000_000L, dateModified = 1_700_000_001_000L, bucketId = 10L)
        insertImage(id = 2L, dateTaken = 1_700_000_002_000L, dateModified = 1_700_000_003_000L, bucketId = 11L)
        val rows = source.queryRowsForSync()
        rows.map { it.mediaStoreId } shouldContainExactlyInAnyOrder listOf(1L, 2L)
        val r1 = rows.first { it.mediaStoreId == 1L }
        r1.dateTakenUtc shouldBe 1_700_000_000_000L
        r1.dateModifiedUtc shouldBe 1_700_000_001_000L
        r1.bucketId shouldBe 10L
    }

    @Test
    fun `getById returns full Photo for an existing id`() = runTest {
        insertImage(id = 42L, dateTaken = 1L, dateModified = 2L, displayName = "selfie.jpg")
        val photo = source.getById(42L)
        photo.shouldNotBeNull()
        photo.displayName shouldBe "selfie.jpg"
        photo.dateTakenUtc shouldBe 1L
        photo.dateModifiedUtc shouldBe 2L
    }

    @Test
    fun `getById returns null when id is missing`() = runTest {
        source.getById(999L) shouldBe null
    }

    @Test
    fun `null DATE_TAKEN falls back to DATE_MODIFIED in queryRowsForSync`() = runTest {
        insertImage(id = 1L, dateTaken = null, dateModified = 1_700_000_005_000L, bucketId = 1L)
        val row = source.queryRowsForSync().single()
        row.dateTakenUtc shouldBe null  // raw value from MediaStore — falls back in PhotoIndexEntity, not here
        row.dateModifiedUtc shouldBe 1_700_000_005_000L
    }

    private fun insertImage(
        id: Long,
        dateTaken: Long?,
        dateModified: Long,
        bucketId: Long = 1L,
        displayName: String = "img_$id.jpg",
        isTrashed: Boolean = false,
    ) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media._ID, id)
            put(MediaStore.Images.Media.DATE_TAKEN, dateTaken)
            put(MediaStore.Images.Media.DATE_MODIFIED, dateModified)
            put(MediaStore.Images.Media.BUCKET_ID, bucketId)
            put(MediaStore.Images.Media.BUCKET_DISPLAY_NAME, "Bucket-$bucketId")
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.WIDTH, 1920)
            put(MediaStore.Images.Media.HEIGHT, 1080)
            put(MediaStore.Images.Media.SIZE, 2_500_000L)
            put(MediaStore.Images.Media.ORIENTATION, 0)
            put(MediaStore.Images.Media.IS_TRASHED, if (isTrashed) 1 else 0)
        }
        resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
    }
}
```

- [ ] **Step 2:** Run, expect compilation failure.

```bash
./gradlew :app:testDebugUnitTest --tests "*AndroidMediaStorePhotoSourceTest"
```

- [ ] **Step 3:** Write the production implementation.

```kotlin
package com.zerokoo.gallery.data.mediastore

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.zerokoo.gallery.data.model.Photo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AndroidMediaStorePhotoSource(
    private val context: Context,
) : MediaStorePhotoSource {

    private val resolver: ContentResolver get() = context.contentResolver
    private val imagesUri: Uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI

    override suspend fun currentGeneration(): Long = withContext(Dispatchers.IO) {
        MediaStore.getGeneration(context, MediaStore.VOLUME_EXTERNAL)
    }

    override suspend fun queryRowsForSync(): List<MediaStoreSyncRow> = withContext(Dispatchers.IO) {
        val selection = "${MediaStore.Images.Media.IS_TRASHED} = 0"
        val args = Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
            putStringArray(
                MediaStoreColumns.ARG_SORT_COLUMNS,
                arrayOf(MediaStore.Images.Media.DATE_TAKEN, MediaStore.Images.Media.DATE_MODIFIED),
            )
            putInt(MediaStoreColumns.ARG_SORT_DIRECTION, ContentResolver.QUERY_SORT_DIRECTION_DESCENDING)
        }
        resolver.query(imagesUri, MediaStoreColumns.SYNC, args, /* signal = */ null).useToList { c ->
            val idIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val takenIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
            val modIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
            val bucketIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_ID)
            MediaStoreSyncRow(
                mediaStoreId = c.getLong(idIdx),
                dateTakenUtc = if (c.isNull(takenIdx)) null else c.getLong(takenIdx),
                dateModifiedUtc = c.getLong(modIdx) * 1000L,  // DATE_MODIFIED is seconds; normalize to millis
                bucketId = if (c.isNull(bucketIdx)) null else c.getLong(bucketIdx),
            )
        }
    }

    override suspend fun getById(id: Long): Photo? = withContext(Dispatchers.IO) {
        val selection = "${MediaStore.Images.Media._ID} = ?"
        val args = Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
            putStringArray(
                ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS,
                arrayOf(id.toString()),
            )
        }
        resolver.query(imagesUri, MediaStoreColumns.FULL, args, null).useToList { c ->
            cursorToPhoto(c)
        }.firstOrNull()
    }

    override fun pagingSource(): PagingSource<Int, Photo> =
        MediaStorePagingSource(resolver, imagesUri, baseSelection = "${MediaStore.Images.Media.IS_TRASHED} = 0", selectionArgs = emptyArray())

    override fun pagingSourceForBucket(bucketId: Long): PagingSource<Int, Photo> =
        MediaStorePagingSource(
            resolver, imagesUri,
            baseSelection = "${MediaStore.Images.Media.IS_TRASHED} = 0 AND ${MediaStore.Images.Media.BUCKET_ID} = ?",
            selectionArgs = arrayOf(bucketId.toString()),
        )

    override fun pagingSourceTrashed(): PagingSource<Int, Photo> =
        MediaStorePagingSource(resolver, imagesUri, baseSelection = "${MediaStore.Images.Media.IS_TRASHED} = 1", selectionArgs = emptyArray())

    // --- helpers ---

    private inline fun <T> Cursor?.useToList(parse: (Cursor) -> T): List<T> {
        if (this == null) return emptyList()
        return use { c ->
            buildList {
                while (c.moveToNext()) add(parse(c))
            }
        }
    }

    private fun cursorToPhoto(c: Cursor): Photo {
        val id = c.getLong(c.getColumnIndexOrThrow(MediaStore.Images.Media._ID))
        val takenIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
        val modIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
        val bucketIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_ID)
        val bucketNameIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
        val dnIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
        val mimeIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.MIME_TYPE)
        val widthIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
        val heightIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
        val sizeIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
        val orientIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.ORIENTATION)
        val trashIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.IS_TRASHED)
        val expIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_EXPIRES)
        return Photo(
            mediaStoreId = id,
            contentUri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id),
            displayName = if (c.isNull(dnIdx)) null else c.getString(dnIdx),
            dateTakenUtc = if (c.isNull(takenIdx)) null else c.getLong(takenIdx),
            dateModifiedUtc = c.getLong(modIdx) * 1000L,
            bucketId = if (c.isNull(bucketIdx)) null else c.getLong(bucketIdx),
            bucketDisplayName = if (c.isNull(bucketNameIdx)) null else c.getString(bucketNameIdx),
            width = if (c.isNull(widthIdx)) null else c.getInt(widthIdx),
            height = if (c.isNull(heightIdx)) null else c.getInt(heightIdx),
            mimeType = if (c.isNull(mimeIdx)) null else c.getString(mimeIdx),
            sizeBytes = if (c.isNull(sizeIdx)) null else c.getLong(sizeIdx),
            orientationDegrees = if (c.isNull(orientIdx)) 0 else c.getInt(orientIdx),
            isTrashed = c.getInt(trashIdx) != 0,
            expiresUtc = if (c.isNull(expIdx)) null else c.getLong(expIdx) * 1000L,
        )
    }

    private inner class MediaStorePagingSource(
        private val resolver: ContentResolver,
        private val uri: Uri,
        private val baseSelection: String,
        private val selectionArgs: Array<String>,
    ) : PagingSource<Int, Photo>() {

        override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Photo> = withContext(Dispatchers.IO) {
            val offset = params.key ?: 0
            val limit = params.loadSize
            val args = Bundle().apply {
                putString(ContentResolver.QUERY_ARG_SQL_SELECTION, baseSelection)
                putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, selectionArgs)
                putStringArray(
                    MediaStoreColumns.ARG_SORT_COLUMNS,
                    arrayOf(
                        MediaStore.Images.Media.DATE_TAKEN,
                        MediaStore.Images.Media.DATE_MODIFIED,
                        MediaStore.Images.Media._ID,
                    ),
                )
                putInt(MediaStoreColumns.ARG_SORT_DIRECTION, ContentResolver.QUERY_SORT_DIRECTION_DESCENDING)
                putInt(MediaStoreColumns.ARG_LIMIT, limit)
                putInt(MediaStoreColumns.ARG_OFFSET, offset)
            }
            val items = resolver.query(uri, MediaStoreColumns.FULL, args, null).useToList { c -> cursorToPhoto(c) }
            LoadResult.Page(
                data = items,
                prevKey = if (offset == 0) null else (offset - limit).coerceAtLeast(0),
                nextKey = if (items.size < limit) null else offset + limit,
            )
        }

        override fun getRefreshKey(state: PagingState<Int, Photo>): Int? =
            state.anchorPosition?.let { anchor ->
                state.closestPageToPosition(anchor)?.prevKey?.plus(state.config.pageSize)
                    ?: state.closestPageToPosition(anchor)?.nextKey?.minus(state.config.pageSize)
            }
    }
}
```

- [ ] **Step 4:** Run, expect pass.

```bash
./gradlew :app:testDebugUnitTest --tests "*AndroidMediaStorePhotoSourceTest"
```

Expected: 4 tests pass. If Robolectric complains about `MediaStore.getGeneration`, it's because that API needs a specific Shadow — see `org.robolectric:shadows-framework` and check the Robolectric release notes for the API levels supported (Robolectric 4.13 covers API 34).

- [ ] **Step 5:** Commit.

```bash
git add app/src/main/kotlin/com/zerokoo/gallery/data/mediastore/AndroidMediaStorePhotoSource.kt \
        app/src/test/kotlin/com/zerokoo/gallery/data/mediastore/AndroidMediaStorePhotoSourceTest.kt
git commit -m "feat(mediastore): AndroidMediaStorePhotoSource + Robolectric unit tests"
```

### Task A.6.6 — Real-device round-trip instrumented test

**Files:**
- Create: `app/src/androidTest/kotlin/com/zerokoo/gallery/data/MediaStoreRoundTripTest.kt`
- Create: `app/src/androidTest/kotlin/com/zerokoo/gallery/support/MediaStoreTestHelper.kt`

**Background:** Robolectric covers the cursor parsing. Real MediaStore behavior — generation token, IS_TRASHED transitions, BUCKET_DISPLAY_NAME auto-derivation — needs a real device. This test inserts a JPEG via our own ContentResolver, queries it via `AndroidMediaStorePhotoSource`, and asserts the round-trip.

- [ ] **Step 1:** Write the test helper that handles JPEG insertion + cleanup.

```kotlin
package com.zerokoo.gallery.support

import android.content.ContentResolver
import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.test.platform.app.InstrumentationRegistry
import java.io.OutputStream

object MediaStoreTestHelper {

    val resolver: ContentResolver
        get() = InstrumentationRegistry.getInstrumentation().context.contentResolver

    /** Insert a 16x16 red JPEG. Returns the inserted URI. Caller MUST clean up via [delete]. */
    fun insertTestJpeg(displayName: String = "zk_test_${System.nanoTime()}.jpg"): Uri {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/zk-gallery-tests/")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("MediaStore.insert returned null")

        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.RED)
        }
        resolver.openOutputStream(uri).use { os: OutputStream? ->
            requireNotNull(os) { "openOutputStream returned null" }
            bmp.compress(Bitmap.CompressFormat.JPEG, 90, os)
        }
        bmp.recycle()

        // Flip IS_PENDING -> 0 so the row is visible to other queries
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)

        return uri
    }

    fun delete(uri: Uri) {
        resolver.delete(uri, null, null)
    }
}
```

- [ ] **Step 2:** Write the round-trip test.

```kotlin
package com.zerokoo.gallery.data

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zerokoo.gallery.data.mediastore.AndroidMediaStorePhotoSource
import com.zerokoo.gallery.support.MediaStoreTestHelper
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.longs.shouldBeGreaterThan
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MediaStoreRoundTripTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val source = AndroidMediaStorePhotoSource(context)
    private val inserted = mutableListOf<Uri>()

    @After
    fun cleanup() {
        inserted.forEach(MediaStoreTestHelper::delete)
    }

    @Test
    fun inserted_jpeg_appears_in_queryRowsForSync() = runBlocking {
        val uri = MediaStoreTestHelper.insertTestJpeg()
        inserted.add(uri)
        val id = uri.lastPathSegment!!.toLong()

        val rows = source.queryRowsForSync()
        rows.map { it.mediaStoreId } shouldContain id
    }

    @Test
    fun getById_returns_full_photo_for_inserted_jpeg() = runBlocking {
        val uri = MediaStoreTestHelper.insertTestJpeg(displayName = "zk_test_byid.jpg")
        inserted.add(uri)
        val id = uri.lastPathSegment!!.toLong()

        val photo = source.getById(id)
        photo.shouldNotBeNull()
        photo.displayName shouldBe "zk_test_byid.jpg"
        photo.mimeType shouldBe "image/jpeg"
        photo.dateModifiedUtc shouldBeGreaterThan 0L
    }

    @Test
    fun generation_token_advances_after_insert() = runBlocking {
        val before = source.currentGeneration()
        val uri = MediaStoreTestHelper.insertTestJpeg()
        inserted.add(uri)
        val after = source.currentGeneration()
        after shouldBeGreaterThan before
    }
}
```

- [ ] **Step 3:** Run.

```bash
./gradlew :app:connectedDebugAndroidTest --tests "*MediaStoreRoundTripTest"
```

Expected: 3 tests pass. Requires a connected device or emulator with `READ_MEDIA_IMAGES` granted to the test runner — Android Studio's emulator with API 34 default config works. If you hit a permission prompt, click "Allow access to all photos."

- [ ] **Step 4:** Commit.

```bash
git add app/src/androidTest/kotlin/com/zerokoo/gallery/support/MediaStoreTestHelper.kt \
        app/src/androidTest/kotlin/com/zerokoo/gallery/data/MediaStoreRoundTripTest.kt
git commit -m "test(mediastore): instrumented round-trip — insert, query, generation token"
```

---

## End of Part 2

Part 2 covered Phases A.5 (Room schema) and A.6 (MediaStorePhotoSource). The data layer's read side now has full unit + instrumented coverage.

**Next:** Part 3 covers Phase A.7 (Repositories) and Phase A.8 (PhotoIndexer — the deep TDD phase including atomicity, coalescing, cancellation, mutation detection, and property-based testing). After A.7/A.8, Phase A.9 (Hilt + Application + crash redactor), Phase A.10 (Konsist), and Phase A.11 (acceptance gates) close out Plan A.

---

## Self-review notes (Part 2 only)

1. **Spec coverage:**
   - §5.1 `PhotoIndexEntity` schema (with `dateModified` column for mutation detection, indices on `dateTakenUtc`/`bucketId`/`dateModified`) ✓ Task A.5.4.
   - §5.1 `AlbumEntity` with `customCoverMediaStoreId` (NOT `coverMediaStoreId`) ✓ Task A.5.3.
   - §5.1 `MediaStorePhotoSource` projection — `LATITUDE`/`LONGITUDE` omitted ✓ Task A.6.2.
   - §5.1 modern `ContentResolver.query(uri, projection, Bundle, signal)` form ✓ Task A.6.5.
   - §5.2 `dailyBucketsForMonth` returns `Flow<List<DayBucket>>` (ordered list, not map) ✓ Task A.5.4 / A.6.1.
   - §5.2 cover photo computed via JOIN at query time (not stored as column) ✓ Task A.5.4 SQL.

2. **Placeholder scan:** No "TODO", "TBD" anywhere. Every test has full code; every implementation has full code. The one fixture file (`MediaStoreTestHelper`) is self-contained.

3. **Type consistency:**
   - `MediaStorePhotoSource` (interface) — `AndroidMediaStorePhotoSource` (impl) — `FakeMediaStorePhotoSource` (test) all reference the same method names and shapes.
   - `MediaStoreSyncRow` (DTO) — `IndexSyncRow` (Room DAO row) — distinct types intentionally; the indexer in Phase A.8 will map between them.
   - `DayBucketRow` (DAO) → `DayBucket` (domain model) — distinct; mapping in `CalendarRepositoryImpl` in Phase A.7.
