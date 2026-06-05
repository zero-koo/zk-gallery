# zk-gallery — Android Gallery App Design Spec

- **Date:** 2026-06-04
- **Status:** Approved (brainstorming phase complete; review pass applied; awaiting implementation plan)
- **Author:** zerokoo (with Claude)
- **Target:** Google Play Store production release (v1.0)
- **Review passes:** two rounds of independent review from system-architect, security-engineer, quality-engineer, and performance-engineer agents. Round-one critical findings applied; round-two findings split into:
  - **Inline edits** (this document) — XML for backup/network configs (§8.1), API 33 vs 34+ permission paths (§8.2), positive-whitelist crash log redaction (§8.3), all-variant INTERNET check (§8.4 #3), API-level-stratified permission state matrix (§9.1), JUnit 4 throughout + property-based model + atomicity mechanism + shell-driven external delete (§10.1, §10.4), Macrobenchmark release gates (§10.7), expanded risk table (§12)
  - **Deferred to implementation (§14, twenty `D#` items)** — decisions whose resolution is mechanical or measurement-driven; cheaper to resolve while building than by speccing more prose

---

## 1. Goals & Non-Goals

### Goals

- Ship a polished, privacy-respecting on-device photo gallery to the Play Store.
- Deliver two complementary "lenses" on the same library in v1: a time-based grid and a calendar view.
- Establish a data layer that can later support Map, Search, and Faces views without re-architecture.
- Make "no internet permission" the privacy headline — declared in the manifest, defensible in the Data Safety form.

### Non-Goals (v1)

- Cloud sync, backup, or any server-side component.
- Account systems, user identity, social features.
- Editing (crop, filters, markup). Share-to-editor only.
- Map view, search, face/object clustering — explicitly deferred to Phase 2.
- App-lock, hidden albums — Phase 2.
- Tablet/foldable optimized layouts beyond Material's automatic navigation rail. v1 ships phone-first.

### Success criteria

- 60 fps scroll through a 20,000-photo grid on a mid-tier 2024 device.
- First-launch index build completes in under 30 seconds on the same class.
- Zero `INTERNET` permission usage — manifest-verifiable.
- Play Store Data Safety form: "Does not collect or share user data."

---

## 2. Selected Approach (Approach C — Repository-fronted hybrid)

Two alternatives were considered and rejected:

- **Approach A (lean MediaStore-direct):** simplest, but Calendar's per-day aggregates over 20k+ photos are too slow at query time; adding Map later requires a full EXIF re-scan.
- **Approach B (full multi-module with Room mirror):** correct end-state, but ~2–3× upfront effort and a real sync-correctness engineering problem. Wrong for v1 solo-dev scope.

**Approach C:** single Gradle module with the package layout shaped to extract into modules later. MediaStore-direct paging for the main grid; a thin Room "photo_index" cache (id, dateTaken, bucketId, lat, lng — only the columns we aggregate over) backs Calendar, future Map, and future Search. Favorites, manual albums, and album_members live in Room. The repository pattern hides the source split so ViewModels never reach into either backing store.

---

## 3. Tech Stack

| Concern | Choice | Notes |
|---|---|---|
| Language | Kotlin 2.x | JVM target 17 |
| UI | Jetpack Compose + Material 3 | Single Activity; no XML views |
| Navigation | Compose Navigation | Bottom-nav driven |
| DI | Hilt | Right size for a multi-feature single-module app |
| Async | Coroutines + Flow | StateFlow for UI state |
| Persistence | Room (KSP) | Three tables: favorites, albums, album_members, plus photo_index cache |
| Preferences | AndroidX DataStore | sort order, grid density, theme |
| Image loading | Coil 3 | Compose-native; clean content:// URI support |
| Paging | Paging 3 | PagingSource directly off ContentResolver cursor |
| Background work | WorkManager | First-launch indexer; ContentObserver in foreground |
| Build | Gradle KTS + version catalog | `libs.versions.toml` |
| Min/target SDK | `minSdk = 30`, `targetSdk = 36` | Android 11–16 |

---

## 4. Module / Package Layout

Single `app` module for v1. Internal packages are pre-shaped so each `feature/*` can later extract into its own Gradle module with minimal refactor.

```
com.zerokoo.gallery
├── app/                     Application class, Hilt entry point, MainActivity
├── core/
│   ├── ui/                  theme, shared composables, Material 3 tokens
│   └── common/              dispatcher providers, Result types, time utils
├── data/
│   ├── mediastore/          MediaStorePhotoSource (live cursor queries)
│   ├── room/                AppDatabase, DAOs, entities, migrations
│   ├── repository/          PhotoRepository, AlbumRepository, FavoritesRepository,
│   │                        TrashRepository, CalendarRepository
│   └── indexer/             PhotoIndexer, ContentObserver hook, WorkManager job
├── feature/
│   ├── grid/                Default time-based grid (screen + viewmodel)
│   ├── calendar/            Calendar screen + viewmodel
│   ├── albums/              Albums list + album detail
│   ├── favorites/           Favorites screen
│   ├── trash/               Trash screen
│   └── viewer/              Full-screen photo viewer (shared)
└── navigation/              NavGraph, routes, transition setup
```

Architecture pattern: **MVI-lite**. ViewModel exposes `StateFlow<UiState>`; intents are suspend functions on the VM. No use-cases layer in v1 — repositories injected directly into VMs. Use-cases can be added later if a single repository call grows complex enough to warrant extraction.

**Module boundary enforcement (Konsist).** Because v1 is single-module by choice, the pre-shaped package boundaries erode quickly under PR pressure unless mechanically enforced. Konsist tests (run on every PR) assert the following:

- `feature/*` packages may not import from each other.
- `feature/*` may only import from `core/*` and `data/repository/*` — never from `data/mediastore/*`, `data/room/*`, or `data/indexer/*` directly.
- `data/repository/*` may import from `data/mediastore/*`, `data/room/*`, `data/indexer/*`, and `core/*` — nothing else.
- `core/*` has no upward imports.

These rules become the module dependency graph when (if) we later extract to true Gradle modules in Approach B territory.

---

## 5. Data Layer

### 5.1 Sources

**Source 1 — MediaStore (system source of truth)**

`MediaStorePhotoSource` wraps `ContentResolver` queries against `MediaStore.Images.Media.EXTERNAL_CONTENT_URI`.

- Projection (v1): `_ID`, `DATE_TAKEN`, `DATE_MODIFIED`, `DISPLAY_NAME`, `BUCKET_ID`, `BUCKET_DISPLAY_NAME`, `WIDTH`, `HEIGHT`, `MIME_TYPE`, `SIZE`, `IS_TRASHED`, `DATE_EXPIRES`, `ORIENTATION`. **`LATITUDE`/`LONGITUDE` are deliberately omitted in v1** — without `ACCESS_MEDIA_LOCATION` runtime-granted MediaStore returns redacted zeros, not nulls; including them in the projection would be misleading. Added in Phase 2.
- Sort: `DATE_TAKEN DESC`, with `DATE_MODIFIED DESC` as the secondary sort for rows with null DATE_TAKEN.
- Query form: `ContentResolver.query(uri, projection, Bundle, CancellationSignal)` (API 26+). The deprecated selection-string form (`LIMIT`/`OFFSET` baked into a where-clause string) is rejected — invalidation must be able to cancel an in-flight page load.
- Implements `PagingSource<Int, Photo>` so the main grid scrolls without ever touching Room.

**Source 2 — Room (`gallery.db`)**

Four tables:

```kotlin
@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val mediaStoreId: Long,
    val addedAt: Long,
)

@Entity(tableName = "albums")
data class AlbumEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val name: String,
    val customCoverMediaStoreId: Long?,   // null = auto cover (most recent member); set only when user picks one
    val createdAt: Long,
)

@Entity(
    tableName = "album_members",
    primaryKeys = ["albumId", "mediaStoreId"],
    foreignKeys = [
        ForeignKey(
            entity = AlbumEntity::class,
            parentColumns = ["id"],
            childColumns = ["albumId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
)
data class AlbumMemberEntity(
    val albumId: Long,
    val mediaStoreId: Long,
    val addedAt: Long,
)

@Entity(
    tableName = "photo_index",
    indices = [Index("dateTakenUtc"), Index("bucketId"), Index("dateModified")],
)
data class PhotoIndexEntity(
    @PrimaryKey val mediaStoreId: Long,
    val dateTakenUtc: Long?,      // null when both DATE_TAKEN and DATE_MODIFIED are absent
    val dateModified: Long,       // MediaStore DATE_MODIFIED — used to detect mutations
    val bucketId: Long?,
    // lat/lng columns are added in Phase 2 via Room migration alongside ACCESS_MEDIA_LOCATION
)
```

`photo_index` is a slim mirror — only the columns the app aggregates over. A 50,000-photo library is roughly 3 MB on disk and queryable in under 10 ms.

**Source 3 — DataStore** — UI preferences (sort order, grid density, theme). Not in the data-integrity discussion.

### 5.2 Repository surface

| Repository | Method (representative) | Returns |
|---|---|---|
| `PhotoRepository` | `pagingFlow()` | `Flow<PagingData<Photo>>` |
| | `getById(id)` | `Photo?` |
| | `getByBucket(bucketId)` | `Flow<PagingData<Photo>>` |
| | `moveToTrash(ids)` / `restore(ids)` / `deletePermanently(ids)` | request `IntentSender` (system confirm) |
| `AlbumRepository` | `systemAlbums()` | `Flow<List<Album>>` (derived from MediaStore BUCKET_*) |
| | `manualAlbums()` | `Flow<List<Album>>` (Room) |
| | `createAlbum(name)` / `renameAlbum(id, name)` / `deleteAlbum(id)` | `Unit` |
| | `addToAlbum(albumId, photoIds)` / `removeFromAlbum(...)` | `Unit` |
| `FavoritesRepository` | `flow()` | `Flow<List<Photo>>` |
| | `toggle(id)` | `Unit` |
| | `isFavorite(id)` | `Flow<Boolean>` |
| `TrashRepository` | `trashedFlow()` | `Flow<List<Photo>>` (MediaStore IS_TRASHED=1) |
| | `emptyTrash()` | request `IntentSender` |
| `CalendarRepository` | `dailyBucketsForMonth(year, month)` | `Flow<List<DayBucket>>` (ordered by date asc) |

`DayBucket(date: LocalDate, count: Int, coverPhotoId: Long)` — populated by a SQL aggregate over `photo_index`. Returns a `List` (not `Map`) so the ordering is part of the contract and partial updates don't force the whole month to re-emit. `coverPhotoId` is computed via JOIN at query time (`SELECT … FROM photo_index WHERE … ORDER BY dateTakenUtc DESC LIMIT 1 GROUP BY day`) rather than stored on a row — this means a cover photo that was externally deleted simply yields a new cover on the next query, no orphan to reap.

The same JOIN-at-query-time strategy applies to `AlbumEntity.coverMediaStoreId`: do **not** store it as a column. Compute "cover = most recently added album member that still exists in MediaStore" via JOIN. Users who explicitly pick a custom cover get a separate `customCoverMediaStoreId: Long?` column that the orphan reaper does scan and null out on dangling references.

### 5.3 The indexer

`PhotoIndexer` owns the photo_index lifecycle. The only piece of the data layer with non-trivial correctness logic.

**First launch:** Expedited `OneTimeWorkRequest` via WorkManager. `populateIndex()` pages MediaStore in batches of 500 and bulk-upserts into `photo_index` inside a single Room transaction per batch. The grid is usable immediately (pages directly off MediaStore); Calendar shows a determinate "Building index — N%" banner until completion.

**Generation token fast-skip:** before any sync, compare `MediaStore.getGeneration(volume)` against the value stored in DataStore from the last sync. Equal → no work to do, return immediately. This is the single biggest perf win for resume-then-resume cases.

**Steady state:** A single `ContentObserver` registered on `EXTERNAL_CONTENT_URI`, **scoped to `ProcessLifecycleOwner` STARTED** (not Application). The observer is registered when the app enters foreground and unregistered on STOPPED — eliminates background wakeups, satisfies Play Console behavior expectations, and keeps battery clean. The `onResume` reconcile (below) is the safety net for events missed while backgrounded.

On observer fire: debounce **2 s on the trailing edge** (so a Google Photos batch import firing 50+ observer events in a 30 s window collapses into ~15 sync runs, not 50). Coalesce concurrent triggers via `Mutex`. Inside the transaction, **the MediaStore cursor walk happens BEFORE the transaction begins** — only the diff-and-apply runs inside `withTransaction { }`. Holding Room's WAL writer mutex during a 50k-row cursor walk would block all concurrent reads (favorites toggle, paging refresh).

```
sync() = mutex.withLock {
  if (mediaStore.generation() == lastSyncedGeneration) return

  // Reads OUTSIDE the write transaction — long, possibly seconds.
  val mediaRows  = mediaStore.queryRowsForSync()          // (id, dateTaken, dateModified, bucketId)
  val mediaIdSet = mediaRows.mapTo(HashSet()) { it.id }   // O(n) HashSet, not list scan

  val touched: Boolean = withTransaction {
    val indexById = room.indexRowsForSync().associateBy { it.id }   // HashMap, O(1) lookups

    val departed = indexById.keys - mediaIdSet
    val arrivedOrMutated = mediaRows.filter { row ->
      val existing = indexById[row.id]
      existing == null || existing.dateModified != row.dateModified
    }
    if (departed.isEmpty() && arrivedOrMutated.isEmpty()) return@withTransaction false

    room.deleteByIds(departed)
    room.upsertAll(arrivedOrMutated.map { it.toIndexEntity() })
    room.deleteOrphanFavorites()
    room.deleteOrphanAlbumMembers()
    room.nullOrphanCustomCovers()
    true
  }

  lastSyncedGeneration = mediaStore.generation()
  if (touched) pagingSource.invalidate()    // Only invalidate when the set actually changed
}
Four properties this guarantees:

1. **Atomicity.** No external reader sees `photo_index` with stale rows deleted but new rows not yet inserted.
2. **Mutation detection.** Same `_ID` with changed `DATE_TAKEN` / `BUCKET_ID` / `DATE_MODIFIED` (the Google Photos in-place edit case) is detected via `dateModified` comparison and re-upserted. Without this the Calendar drifts permanently.
3. **No phantom upserts.** The upsert is keyed on `_ID`; if a row was deleted in MediaStore between the cursor walk and the transaction, the next sync's `departed` set catches it.
4. **No grid thrash.** `pagingSource.invalidate()` only fires when `departed` or `arrivedOrMutated` is non-empty. The common case of "ContentObserver fired but nothing actually changed for us" (e.g., audio added) costs one generation token comparison and an aborted transaction.

**App resume:** trigger a debounced `incrementalSync()` even when the generation token matches — explicitly guards against the rare OEM case where `getGeneration` doesn't tick. Cheap with the fast-skip in place.

**Boundary tests for the data layer:**

- External delete → grid and calendar reflect within 500 ms.
- External in-place edit (DATE_TAKEN changed by Google Photos) → calendar moves the photo to the new day.
- 20k-photo first-launch index build → completes in < 30 s on a mid-tier device.
- Favoriting a now-deleted photo's ID → no orphan rows survive `incrementalSync()`.
- Two ContentObserver pulses fire within 100 ms of each other → only one sync transaction commits.
- Process killed mid-batch during `populateIndex()` → resumes correctly on relaunch; `mediaStoreId` PK + upsert is idempotent.

---

## 6. UI Structure & Navigation

Selected pattern: **Bottom Navigation, 4 items.**

| Slot | Destination | Notes |
|---|---|---|
| 1 | **Photos** | Default grid (the home screen) |
| 2 | **Calendar** | Calendar view |
| 3 | **Albums** | System + manual albums tabbed |
| 4 | **More** | Modal bottom sheet: Favorites · Trash · Settings · About |

Rationale: Material 3's preferred top-level pattern. Keeps the bar from feeling 5-deep, and the slot stays open for **Map** to slide in as a fifth tab in Phase 2 (at which point "More" demotes to overflow). "More" as a sheet rather than a screen avoids stacking destinations the user doesn't visit often.

Navigation host: `NavHost` with `composable("photos")`, `composable("calendar")`, `composable("albums")`, plus deep routes like `albums/{id}`, `viewer/{id}?source=...`.

Top app bar: per-screen, not global. The viewer is a full-screen route with its own immersive bar.

Tablet / foldable inner display: Material 3's `NavigationSuiteScaffold` swaps to a `NavigationRail` automatically at the medium width breakpoint. Phone is the design target; tablet works correctly but isn't custom-tuned in v1.

---

## 7. Feature Anatomy

### 7.1 Default grid (`feature/grid`)

- `LazyVerticalGrid`, 3 columns default, square-aspect items, center-cropped.
- **Sticky date headers** ("November 2026"): full-row span, declared with **stable `contentType` keys** so `LazyVerticalGrid` recycles header items and photo items in separate pools (avoids re-measuring on every fling). Header items use `span = { GridItemSpan(maxLineSpan) }`; photo items use `span = { GridItemSpan(1) }` and `contentType = "photo"`. Without these two annotations, mixed-span recycling collapses and frame budget breaks above ~12 items per frame.
- **Pinch-to-densify** re-tiles between 2 / 3 / 4 / 6 columns. To prevent jank: density change is **applied on gesture release**, not during the pinch. During the pinch the grid scales as a visual transform (`Modifier.graphicsLayer`); on release, the snap-to-density triggers one layout pass + a Coil prefetch of the next target size for visible items. New density persists via DataStore.
- **Fast scroller** on the right edge — draggable thumb with month-bubble preview. The position-to-month lookup is **O(log n) via a pre-computed `month → firstItemIndex` map** built when paging emits header items; no linear scan on drag. Custom Compose, ~80 LoC.
- **Multi-select** entered via long-press. Top bar swaps to "N selected" with actions: Share · Add to Album · Favorite · Move to Trash. System back exits. Selection survives configuration change via `SavedStateHandle`.
- **Indexer banner** appears only during the first-launch index build.
- State: `GridUiState(pagingFlow, selection: Set<Long>, density: GridDensity, indexerProgress: Float?)`.

### 7.2 Calendar (`feature/calendar`)

- Vertical scrolling list of months; each month is a 7×N day-cell grid.
- Each cell with photos shows a tiny cover thumbnail (the day's most recent photo) with the day number overlaid; empty days are flat tiles with just the number, no ripple.
- Tap a populated date → day-detail screen: a `LazyVerticalGrid` filtered to that date (visually identical to 7.1, bounded).
- Photos with `DATE_TAKEN == null` and `DATE_MODIFIED == null` are surfaced in a virtual **"Date unknown"** month above the current month, never under 1970.
- Cover photos come from `CalendarRepository.dailyBucketsForMonth(...)` — a single aggregate query over `photo_index`.
- State: `CalendarUiState(months: PagingData<MonthBucket>, jumpedToDate: LocalDate?)`.

### 7.3 Full-screen viewer (`feature/viewer`)

- Entry: any thumbnail tap from any screen, with `(mediaStoreId, sourceQuery)`. The viewer reconstructs the same paging list so swiping stays within the user's current context (viewer-from-favorites stays within favorites, etc.).
- `HorizontalPager` with `beyondViewportPageCount = 1`. Only **three pages are ever instantiated** (current + immediate neighbors). Image source budget per page:
  - **Current page:** decoded at the screen's pixel dimensions for fit-mode (typically ~1080×1920 = 8 MB ARGB_8888); tile-based subsampling activates when the user zooms past 2× — full-resolution tiles loaded on demand only for the visible viewport.
  - **Neighbor pages (off-screen, ±1):** decoded at **a fixed 1024px long-side ceiling** (~4 MB). Pre-decoded so swipe transitions are instant, but never at full resolution.
  - **Total budget:** ≤ ~16 MB of bitmap memory per viewer session, well inside the 256 MB per-app heap on Pixel 4a class.
  - This rules out the naive "load all three at 4096px" path, which would hit ~192 MB and OOM. Tile-based subsampling is the **default** rendering path, not a fallback when OOM occurs.
- Top bar: back · share · info · overflow. Bottom bar: favorite-star · delete · add-to-album.
- Gestures: swipe-down dismisses (cross-fade back to grid position); single tap toggles chrome (immersive).
- Shared element transition from thumbnail → full-screen (Compose 1.7+ shared element APIs).
- **External display privacy:** Window has `FLAG_SECURE` set whenever the viewer is foregrounded. This blocks screenshots, screen recording, and mirroring to Cast/external displays/WearOS companion-screen-sharing. The trade-off (no in-app screenshots even by the user) is accepted for the privacy-first posture; documented in privacy policy.
- **Share action intent flags:** the share intent passes the URI with `Intent.FLAG_GRANT_READ_URI_PERMISSION` **only**. **Never** `FLAG_GRANT_PERSISTABLE_URI_PERMISSION` — a persistable grant survives reboot and allows the recipient to re-read the photo without further user interaction. Multi-select share uses `ClipData` with the same flag policy.
- State: `ViewerUiState(currentId, chromeVisible, isFavorite, sourceQuery)`. Image loading per-frame via Coil; Coil's `MemoryCache` is pinned at `0.15 * appHeap` (see §3 — overrides Coil's 25% default to leave headroom for the viewer's own bitmaps).

### 7.4 Albums (`feature/albums`)

- Tabs inside the Albums screen: **All** | **System** | **My albums**.
- **System albums:** derived live from MediaStore `BUCKET_*` aggregates. No Room write.
- **Manual albums:** Room-backed CRUD. Creating an album never copies photo bytes — `album_members` is a join table. Deleting an album does **not** delete its photos; it only unlinks.
- Cover photo: most-recently-added member by default, user-overridable.
- "Add to album" sheet: invoked from grid multi-select, lists manual albums plus a "Create new" entry.
- Album detail: same grid component, filtered by `bucketId` (system) or `albumId` (manual).

### 7.5 Favorites (`feature/favorites`)

- Reuses the grid composable, bound to `FavoritesRepository.flow()`.
- Empty state: "Star photos to find them here" with a single icon hint.
- Long-press supports unstar / share / move-to-trash. No add affordance (photos are favorited from the viewer).

### 7.6 Trash (`feature/trash`)

- Reuses the grid composable, bound to `TrashRepository.trashedFlow()`.
- Persistent top banner: "Items will be deleted permanently after 30 days." (Matches MediaStore's hard expiry — never promise more.)
- Per-item actions: Restore · Delete permanently (with confirmation).
- Bulk overflow action: Empty trash.
- All mutations go through `MediaStore.createTrashRequest` / `createDeleteRequest`, which on API 30+ shows the system confirmation sheet — no custom permission flow.

### 7.7 Settings & "More" sheet

- "More" tab opens a modal bottom sheet (not a route): Favorites · Trash · Settings · About.
- Settings screen: theme (system/light/dark) · grid density default · "Rebuild index" (debug aid) · open-source licenses · privacy policy link.

---

## 8. Permissions & Privacy

### 8.1 Manifest permissions (the entire list)

```xml
<uses-permission android:name="android.permission.READ_MEDIA_IMAGES" />
<uses-permission android:name="android.permission.READ_MEDIA_VISUAL_USER_SELECTED" />
<uses-permission
    android:name="android.permission.READ_EXTERNAL_STORAGE"
    android:maxSdkVersion="32" />
```

**Not declared (deliberate):**

- `INTERNET` — architecture forbids it; no network code, no analytics, no remote crash reporting. **Enforced**, not just intended (see §8.4 Build-time guardrails).
- `WRITE_EXTERNAL_STORAGE` — never needed under Scoped Storage; deletes and edits go through MediaStore request APIs.
- `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` — GPS read from EXIF, not the device sensor.
- `ACCESS_MEDIA_LOCATION` — **not declared in v1.** Declared permissions are surfaced to Play Store reviewers, drive Data Safety form obligations, and appear in the listing's permission summary regardless of runtime grant. Declaring it without a v1 feature that uses it contradicts the "photos never leave / no location" privacy headline. Re-added in the Phase 2 release manifest when Map ships.
- `POST_NOTIFICATIONS` — no notifications in v1.

**Application-level manifest attributes (privacy hardening):**

```xml
<application
    android:allowBackup="false"
    android:dataExtractionRules="@xml/data_extraction_rules"
    android:usesCleartextTraffic="false"
    android:networkSecurityConfig="@xml/network_security_config"
    ...>
    <activity
        android:name=".app.MainActivity"
        android:exported="true">          <!-- exported=true required for LAUNCHER -->
        <intent-filter>
            <action android:name="android.intent.action.MAIN" />
            <category android:name="android.intent.category.LAUNCHER" />
        </intent-filter>
        <!-- NO other intent filters. No schemes, no deep links, no MIME shares (v1).
             Any future deep-link addition requires explicit threat-model review. -->
    </activity>
</application>
```

**`res/xml/data_extraction_rules.xml` (full content):**

```xml
<?xml version="1.0" encoding="utf-8"?>
<data-extraction-rules>
    <!-- Auto Backup (cloud) — deny everything sensitive -->
    <cloud-backup disableIfNoEncryptionCapabilities="true">
        <exclude domain="database" />
        <exclude domain="database" path="gallery.db-wal" />
        <exclude domain="database" path="gallery.db-shm" />
        <exclude domain="file" path="datastore/" />
        <exclude domain="file" path="no_backup/" />
        <exclude domain="cache" />
        <exclude domain="external_cache" />
    </cloud-backup>
    <!-- Android-to-Android device transfer (D2D) — same denylist -->
    <device-transfer>
        <exclude domain="database" />
        <exclude domain="database" path="gallery.db-wal" />
        <exclude domain="database" path="gallery.db-shm" />
        <exclude domain="file" path="datastore/" />
        <exclude domain="file" path="no_backup/" />
        <exclude domain="cache" />
        <exclude domain="external_cache" />
    </device-transfer>
</data-extraction-rules>
```

WAL sidecars (`gallery.db-wal`, `gallery.db-shm`) are excluded by name — they sit next to the main DB and contain in-flight transaction state that could leak partial data if backed up.

**`res/xml/network_security_config.xml` (full content):**

```xml
<?xml version="1.0" encoding="utf-8"?>
<network-security-config>
    <base-config cleartextTrafficPermitted="false">
        <trust-anchors>
            <!-- intentionally empty: no CA bundle, no system anchors.
                 Any TLS attempt fails handshake — fails closed. -->
        </trust-anchors>
    </base-config>
    <domain-config cleartextTrafficPermitted="false">
        <domain includeSubdomains="true">.</domain>   <!-- Block any domain -->
    </domain-config>
</network-security-config>
```

- `allowBackup="false"` — primary backstop.
- `dataExtractionRules` — explicit deny per path; covers both Cloud Backup and Android-to-Android device transfer (D2D). Both rule sets are required; omitting `<device-transfer>` leaves data exposed during phone-to-phone migration.
- `usesCleartextTraffic="false"` + `networkSecurityConfig` — defense in depth. The empty trust-anchors block + the catch-all `<domain>.</domain>` make any TLS or cleartext attempt fail closed.
- `<activity android:exported="true">` is REQUIRED for the launcher activity (targetSdk 36 mandates explicit exported declaration). The activity advertises *only* MAIN/LAUNCHER — no third-party app can supply intent extras to drive the viewer or any other screen. Any future deep link must come back through threat-model review.

**Note on `READ_MEDIA_VISUAL_USER_SELECTED`:** the constant exists only on API 34+. Declaring it bare is harmless on API 30–33 (ignored) but Play Console's pre-launch report flags it. The spec accepts this single Play Console nit as the cost of the cleaner-than-`tools:targetApi` declaration; documented in §11 release notes.

### 8.2 Permission UX

Single screen, no nag loop. Behavior splits cleanly on API level because `READ_MEDIA_VISUAL_USER_SELECTED` only exists from API 34+.

**Path A — API 33 (one permission only):**

`READ_MEDIA_VISUAL_USER_SELECTED` does not exist; the only states are *granted* (full) and *not-granted*. Users on API 33 do not get an in-app partial-access mode. The picker (`ACTION_PICK_IMAGES`) exists from API 33+ but grants only per-URI, transient grants — the spec deliberately does not use the picker as a partial-access alternative on API 33 because per-launch URI grants don't survive process restart and would produce a "where did my photos go?" experience.

1. Cold start without `READ_MEDIA_IMAGES` → `PermissionGateScreen`.
2. Primary CTA: request `READ_MEDIA_IMAGES` (or `READ_EXTERNAL_STORAGE` on API 30–32).
3. **Granted** → grid.
4. **Denied (first time)** → screen stays; primary CTA still requests on next tap.
5. **Denied (`shouldShowRequestPermissionRationale == false`)** → primary CTA flips to "Open Settings" deeplink to the app's permission page. We never trigger the system dialog again.

**Path B — API 34+ (full vs partial vs none):**

`READ_MEDIA_VISUAL_USER_SELECTED` exists; the system can grant *full*, *partial*, or *neither*. The "change selection" affordance is meaningful here.

1. Cold start without any media grant → `PermissionGateScreen`.
2. Primary CTA: request `READ_MEDIA_IMAGES`. The system returns:
   - **Full granted** → grid.
   - **Partial granted (`READ_MEDIA_VISUAL_USER_SELECTED` set, `READ_MEDIA_IMAGES` not)** → grid + persistent top-app-bar chip *"Showing N selected photos · Change selection"*.
   - **Neither granted (denied)** → screen stays.
3. **Already-partial AND user tapped "Change selection" (chip or empty state)** → launch `ACTION_PICK_IMAGES`. **Do NOT re-request `READ_MEDIA_IMAGES`.** The picker on API 34+ updates the `READ_MEDIA_VISUAL_USER_SELECTED` grant set; subsequent MediaStore queries reflect the new selection naturally. Empty picker return → "Selection unchanged" snackbar.
4. **Denied twice** → primary CTA flips to "Open Settings".

**Mid-session state changes (both paths)** — full matrix in §9.1, but key transitions:

- Full → revoked while backgrounded → on resume, cross-fade to `PermissionGateScreen` with in-memory caches cleared.
- Full → downgraded to partial (API 34+ only, user adjusted in Settings) → on resume, MediaStore queries naturally return the smaller set; the chip appears; no gate screen.
- Partial → all photos removed via system Settings → MediaStore cursor returns empty; empty state with "Choose photos" CTA shown (not the gate screen).

**Critical invariant:** the spec NEVER re-prompts a permission the system has already decided. Re-prompts are a Play Policy "dark pattern" flag and the system suppresses them after two denies anyway. "Open Settings" is the only escape after the second denial.

### 8.3 Privacy guarantees

- **No data collected.** No analytics, no telemetry, no remote crash uploading. Note that Google Play platform vitals (ANR / native crash tombstones) are reported by the OS to Google outside our control — privacy policy will note this as "Google Play platform telemetry, outside app control" to preempt the Data Safety review nit.
- **No network access.** Verifiable via manifest; the README links to the manifest as social proof. Enforced by build-time guardrails (§8.4), not just intent.
- **Photo data never leaves the device.** Including EXIF, including location.
- **Sharing caveat:** the system share sheet hands raw `content://` URIs to the user-selected target app with EXIF intact. v1 does not strip EXIF on share; the privacy policy must state this honestly. EXIF-strip toggle is Phase 2.
- **Play Store Data Safety:** declare "App does not collect or share user data." Defensible because there is no `INTERNET` permission and there is no local crash log shipped to any third party.

**Local crash log (optional, opt-in only):**

- Stored at `getNoBackupFilesDir()/crash.log` (not `getExternalFilesDir()` — `noBackup` is app-private, not world-readable on legacy OEMs, and excluded from Auto Backup by definition).
- **Redaction is positive whitelisting, not negative blacklisting** — only an explicit set of fields is allowed through. The crash handler reformats the exception before writing; the raw `Throwable.toString()` / `printStackTrace()` is never written.
- **Permitted fields:** exception class FQN, stack trace **with file paths normalized** (only `<appPackage>/...` lines retained; framework lines kept as `android.*`; everything else collapsed to `<vendor>`), app version, device model, Android API level, opaque `mediaStoreId` integer if relevant.
- **Filtered fields (banned, with active scrubber on `Throwable.message` and the entire `cause` chain):**
  - Any `content://media/...` URI (Coil error messages routinely embed the source URI — `mediaStoreId` is fine as a bare integer but the URI form is a cross-reference into the user's MediaStore).
  - Absolute file paths (`/storage/...`, `/data/...`, `/sdcard/...`).
  - `BUCKET_DISPLAY_NAME` (often the user's folder name — "Therapy Photos").
  - EXIF field values.
  - Photo `DISPLAY_NAME`.
  - Album names from Room.
- **Implementation:** a `redact(throwable: Throwable): String` function applies regex strip-down to `message` and walks `cause` recursively before serialization. The function has its own unit test suite asserting the scrubber catches each banned pattern.
- User shares the log manually via "Send bug report" in Settings — the system share sheet, user chooses the recipient app.

**Coil disk cache:**

- Coil 3 enables a disk cache by default at `cacheDir/image_cache`. Contains decoded thumbnails of user photos.
- Excluded from Auto Backup via `dataExtractionRules` (§8.1). Always lives on app-private storage.

**Privacy policy content checklist (single-page static site on GitHub Pages, linked from listing AND Settings → About):**

| Required element | Content |
|---|---|
| Developer entity | "zerokoo (individual developer)" |
| Contact email | dedicated address; not a personal inbox |
| Permissions accessed | `READ_MEDIA_IMAGES` (+ `READ_MEDIA_VISUAL_USER_SELECTED` for partial); v1 does NOT include location |
| Data retention | "All data remains on your device. We collect nothing." |
| "No collection" statement | Explicit, top of page |
| Child policy | "App is not directed to children under 13" line if applicable to Play category |
| Effective date | ISO date |
| Change log | Visible append-only history of policy updates |
| Google Play vitals disclosure | "Crash and ANR reports are sent by Google Play, outside our control" |
| Sharing caveat | "When you share a photo through the Android share sheet, EXIF data (including location) is included in the file you send" |

### 8.4 Build-time guardrails (enforcement, not intent)

Without these, the "no network" claim is aspirational — a future dep bump or careless contributor could silently violate it.

1. **Instrumented assertion** (`androidTest`):
   ```kotlin
   @Test fun manifest_has_no_internet_permission() {
       val pi = context.packageManager.getPackageInfo(
           context.packageName, PackageManager.GET_PERMISSIONS,
       )
       assertThat(pi.requestedPermissions ?: emptyArray())
           .doesNotContain(Manifest.permission.INTERNET)
   }
   ```
2. **Debug-build StrictMode network death:**
   ```kotlin
   if (BuildConfig.DEBUG) {
       StrictMode.setVmPolicy(VmPolicy.Builder().detectAll().penaltyDeath().build())
   }
   ```
   Any accidental network attempt in development crashes immediately.
3. **Gradle merged-manifest check (all variants):** custom task that fails the build if any of `app/build/intermediates/merged_manifests/{debug,release,debugAndroidTest,releaseAndroidTest}/AndroidManifest.xml` contains `INTERNET`. Critical — checking *only* the release manifest leaves a hole: test dependencies (`androidx.test.espresso-web`, `androidx.benchmark`, Coil's debug network engine, etc.) can pull `INTERNET` into the debug/androidTest manifest, and the §8.4 #1 instrumented assertion would then run in a process that *has* `INTERNET`, masking the regression on release. The check runs as a `preBuild` task hook so failure happens early.
4. **Lint / detekt deny-list rules** banning imports: `okhttp3.*`, `retrofit2.*`, `java.net.URL`, `java.net.HttpURLConnection`, `android.net.ConnectivityManager`, `android.net.http.*`, `io.ktor.*`. Applied to `app/` sources.
5. **Dependency Guard / Renovate-style baseline:** `dependencyGuard` plugin tracks the resolved dependency tree on each PR. Any addition triggers manual review of its manifest contribution.

---

## 9. Error Handling & Edge Cases

### 9.1 Permission states

| State | API level | Detection | UI |
|---|---|---|---|
| Full access | 30+ | `READ_MEDIA_IMAGES` (33+) or `READ_EXTERNAL_STORAGE` (30–32) granted | Normal grid; no chip |
| Partial (system-managed) | 34+ | `READ_MEDIA_VISUAL_USER_SELECTED` only | Persistent chip + "Change selection" CTA; tap chip → `ACTION_PICK_IMAGES` updates the grant set |
| Denied (never granted) | 30+ | No relevant grant | `PermissionGateScreen` with primary CTA "Allow access" |
| Denied twice (system suppression active) | 30+ | `shouldShowRequestPermissionRationale == false` after a request | `PermissionGateScreen` with primary CTA "Open Settings" deeplink |
| Revoked mid-session (full → none) | 30+ | `onResume` detects revocation | Cross-fade to `PermissionGateScreen`; in-memory caches + PagingSource invalidated |
| Downgraded mid-session (full → partial) | 34+ | `onResume` detects state transition | Stay on current screen; MediaStore queries naturally return the smaller set; persistent chip appears |
| Partial with zero selected | 34+ | `READ_MEDIA_VISUAL_USER_SELECTED` granted, MediaStore cursor empty | Empty state with "Choose photos" CTA (launches `ACTION_PICK_IMAGES`) |
| **Picker-grant only (no `READ_MEDIA_VISUAL_USER_SELECTED`)** | **33** | **User has picker-granted URIs but no media permission** | **Not used by zk-gallery.** API 33's per-launch picker URIs don't persist across process restart, so we deliberately do not offer a partial-access mode on API 33. The user is in either "full" or "gate" — no in-between. |

ViewModel exposes a top-level `PermissionState` Flow; `MainScreen` switches between gate and content based on it. The flow updates on every `Lifecycle.Event.ON_RESUME` because Android does not deliver a callback when permissions change in Settings.

### 9.2 Photo I/O failures

- **Deleted by another app while in viewer** → Coil load fails with `FileNotFoundException`. Show centered "This photo is no longer available" with a Back button. ContentObserver fires within ~500 ms; the grid behind the viewer is already updated on return.
- **Corrupted or unsupported format** → Coil error placeholder (subtle broken-image icon). Failure cached for the session; no retry storm.
- **Heavy HEIF on low-RAM** → Coil downsampling enabled; long-side ceiling 4096 px in grid, 2048 px in calendar cell. Full size only in the viewer's zoomed state.
- **OOM on a 100-megapixel photo** → viewer uses tile-based subsampling (PhotoView-style).

### 9.3 MediaStore-level edges

- **`DATE_TAKEN` null or 0** → fall back to `DATE_MODIFIED`. If both null → "Date unknown" bucket at top of timeline (not 1970).
- **`DATE_TAKEN` in the far future** → clamp to "Now" for ordering; preserve original for display.
- **Dot-prefixed paths** (`.thumbnails/`, etc.) → hidden by default; Settings toggle "Show hidden folders" (off by default).
- **Trashed photos in the main grid** → query includes `IS_TRASHED = 0`; repository integration test asserts grid count drops by 1 when a photo is trashed.
- **`createDeleteRequest` returns `RESULT_CANCELED`** → snackbar: "Delete canceled." No toast on success — only on failure or destructive cancellation.
- **External BUCKET_ID change while paged** → `ContentObserver` invalidates the PagingSource; Paging 3's `getRefreshKey` preserves scroll position.

### 9.4 Indexer / sync correctness

- **First-launch interrupted (process killed)** → WorkManager resumes; insert-or-replace by `mediaStoreId` is idempotent.
- **Orphan rows** → reaper SQL anti-join on every `incrementalSync()` cleans `photo_index`, `favorites`, and `album_members`.
- **OEM ContentObserver gaps** → `ProcessLifecycleOwner` `ON_RESUME` debounced `incrementalSync()` covers the gap.
- **Schema migration** → Room migration; if a fully clean rebuild is needed, drop and re-populate (photo bytes are untouched and safe).

### 9.5 Empty states (one per screen)

- **Default grid, no photos** → illustration + "No photos on this device yet" + CTA to launch the camera via `ACTION_IMAGE_CAPTURE`.
- **Calendar, month empty** → month tile muted; scroll reveals populated months.
- **Favorites empty** → "Star photos in the viewer to find them here" + star icon.
- **Album empty (manual)** → "This album is empty" + "Browse photos" CTA.
- **Trash empty** → "No deleted items" (no CTA — good news).
- **Partial access, no shares** → "You haven't shared any photos with zk-gallery yet" + "Choose photos" CTA.

### 9.6 Explicit non-handling

- Photos > 4 GB (large RAW) — broken-image placeholder if OOM; acceptable for v1.
- Network volumes via SAF / `documents://` — out of scope.
- USB OTG storage — out of scope.

---

## 10. Testing Strategy

```
Manual / dogfood        (~10-15 cases)      — release-candidate gate
Instrumented            (~25 tests)         — real MediaStore on emulator
Screenshot (Paparazzi)  (~15 shots × 2)     — per-screen states, light + dark
Unit                    (~80 tests)         — ViewModels, repos, indexer
```

### 10.1 Unit (`src/test/`)

**Test runner decision:** **JUnit 4 throughout** (not JUnit 5). Rationale: `compose-ui-test-junit4` (the official Compose testing rule) requires the JUnit 4 runner; `Roborazzi`/`Paparazzi` ship with JUnit 4 integration first-class; `androidx.test.runner` for instrumented tests is JUnit 4 only. JUnit 5's parameter resolution and nested-class features are not worth the dual-runtime cost (`junit-vintage-engine` plus split source sets). Kotest assertion DSL is used standalone — it does not require its own runner; `kotest-runner-junit5` is rejected.

**Stack:** JUnit 4 runner, `kotest-assertions-core`, `kotest-property` (property-based testing), MockK, Turbine, `kotlinx-coroutines-test` `runTest`, `androidx.work:work-testing` (`WorkManagerTestInitHelper.initializeTestWorkManager(...)` in test rule). Robolectric for tests that need an Android context (Compose semantic-tree tests, ContentResolver).

Targets:

- **ViewModels:** state-machine assertions across permission, paging, multi-select, indexer-progress transitions. Includes the seven permission states from §9.1 (every row of the table is a test case).
- **Repositories:** in-memory Room + `FakeMediaStorePhotoSource` exposing a `MutableStateFlow<List<Photo>>` plus a synthetic `generationToken` counter. Concurrency tests for ContentObserver-triggered convergence; transaction-atomicity assertions that no reader observes a half-applied sync.
- **Indexer (highest value, coverage target ≥ 95% branch):**
  - First-launch populates given N photos.
  - Incremental sync handles add / delete / mutate (changed `DATE_MODIFIED`, changed `BUCKET_ID`, changed `DATE_TAKEN`) — one test per mutation column.
  - Generation token fast-skip: equal token → no transaction begun.
  - Orphan reaper cleans favorites, album_members, and `customCoverMediaStoreId` for vanished IDs.
  - Date-fallback: null DATE_TAKEN → DATE_MODIFIED → null `dateTakenUtc` (rendered as "Date unknown").
  - Future-date clamp.
  - Process-kill-mid-batch during `populateIndex()` resumes correctly.
  - **Property-based test** (`Kotest.checkAll`, 100 iterations):
    - **Model:** a `MutableMap<Long, PhotoIndexRow>` maintained by the test in pure Kotlin.
    - **Op generator:** `Arb<Op>` over `sealed interface Op { data class Add; data class Delete; data class MutateDateModified; data class MutateBucket }` with `Arb.list(Arb.choice(...), 1..50)`.
    - **Shrinker:** uses Kotest's default list shrinking — minimizes the op sequence on failure to the shortest sequence still violating the invariant.
    - **Invariant after applying a sequence then a single `incrementalSync()`:** `room.indexAsMap()` is set-equal to the model map, both by key set and per-row `dateModified` value.
  - **Atomicity test:** a reader Flow collecting `photo_index.allAsSet()` during a sync MUST observe either the pre-sync set or the post-sync set, never a mixed set. **Mechanism:** the test injects a `TestDispatcher` that pauses execution at the `room.deleteByIds()` callsite (via a test-only debugging hook on the DAO); during the pause the test asserts the reader's currently-collected set still matches the pre-sync state; then it resumes the dispatcher and asserts the post-sync set is observed. Set equality, not cardinality — cardinality can match in a half-applied state.
  - **Coalescing test:** two ContentObserver pulses fired within the 2 s debounce → exactly one sync transaction commits.
  - **Cancellation test:** a sync coroutine cancelled mid-transaction must release the `Mutex`. Verified by issuing a second sync after cancellation and asserting it proceeds within 1 s.

Coverage targets: ≥ 95% branch on `data/indexer/`, 80%+ branch on the rest of `data/` and `feature/*/viewmodel/`. Compose UI coverage low is acceptable (covered by screenshots + semantic-tree tests).

### 10.2 Screenshot tests (Roborazzi — preferred — or Paparazzi)

**Tool choice:** evaluate Roborazzi (Robolectric-backed) before locking in Paparazzi. As of 2026 Roborazzi handles Compose 1.7+ shared-element transitions and `rememberAsyncImagePainter` more reliably than Paparazzi's LayoutLib path, at similar JVM speed. One-day spike at the start of implementation; pick the winner. Both APIs are nearly identical so the test source is portable.

One shot per interesting state. Dual themes (light + dark) only for surfaces with theme-aware tokens (chips, banners, permission gate, viewer chrome). Single theme for layout-only states where dark/light differ only in background fill.

- Grid: empty · loaded · multi-select active · partial-access chip (both themes) · indexer banner at 40%.
- Calendar: month-with-photos · month-empty · "Date unknown" bucket.
- Viewer: chrome shown (both themes) · chrome hidden · loading · error.
- Permission gate (both themes): never-granted · denied-twice · partial-with-zero-selected.
- Album list: empty · mixed system+manual.
- Trash: empty · populated with banner (both themes).

PR-comment diff images on failure.

### 10.3 Accessibility — Compose semantic-tree assertions (`src/test/`)

Runs in JVM via Roborazzi/Robolectric. Catches missing `contentDescription`, merged semantics, and incorrect role labeling between releases — the manual TalkBack pass in §10.4 catches release-blocking regressions but not gradual drift.

- Each grid item has a `contentDescription` (formatted from DISPLAY_NAME + date).
- Multi-select state is communicated via `Modifier.semantics { selected = ... }`.
- Viewer's favorite-star toggles `toggleableState`.
- Sticky date headers are not focusable (decorative), but date-cells in Calendar are focusable with a date-formatted contentDescription.
- All actionable icons have `contentDescription` (no decorative-only icons in primary actions).

### 10.4 Instrumented (`src/androidTest/`)

Only what can't be honestly faked:

- **Real MediaStore round-trip:** write a JPEG via the test app's own `ContentResolver.insert`, assert it appears in our PagingSource within 1 s, trash via `createTrashRequest`, assert it leaves grid and enters Trash, restore, assert it's back.
- **Genuinely external-process delete:** a second `ContentResolver` instance from the same UID does NOT prove cross-process behavior — same dispatch path, same observer fan-out. To exercise the real path: use `UiAutomation.executeShellCommand("content delete --uri content://media/external/images/media/<id>")` (runs in the shell UID, hits MediaStore via Binder from outside our process). Then assert `PagingSource.invalidate()` fires within the debounce window and the next `load()` returns the new size. Catches the "deleted photo lingers in grid" failure mode that the same-UID test would silently pass.
- **External in-place mutation:** update a row's `DATE_TAKEN` and `DATE_MODIFIED` via `ContentResolver.update`, assert calendar moves the photo to the new day after sync.
- **Permission revocation while resumed:** toggle in Settings via `UiAutomator`, assert app shows `PermissionGateScreen` on resume.
- **No-INTERNET assertion:** `manifest_has_no_internet_permission` (see §8.4) — fails the suite, hence the release, if a dep ever introduces it.
- **First-launch indexing on a 1000-photo seeded device:** completes within 10 s on the CI emulator class.

**Deliberately NOT instrumented (faked instead):** `createDeleteRequest` / `createTrashRequest` system-confirm sheets — UiAutomator text-matching flakes across OEM skins and API levels. The repository test fakes the `IntentSender` and asserts the correct URIs are passed; one manual checklist step covers the real flow.

**Test photo cleanup:** every test that calls `ContentResolver.insert` MUST `@After` delete the inserted URIs. Pattern: store inserted URIs in an `@AfterEach` rule, walk the list issuing `ContentResolver.delete(uri)` with `IS_PENDING` set first to avoid trash-folder pollution. CI emulator state is reset per-run; real dev devices need this to avoid leaving test JPEGs in the user's photo library.

**Honest CI wall-time:** with the expanded suite (external-process delete via shell, atomicity test, property-based indexer, semantic-tree a11y, no-INTERNET assertion across variants), the realistic envelope is **13–16 minutes** for API 30 + API 36 pair. Property tests (100 iters × indexer setup) alone add ~60 s; shell-out delete tests add ~30 s. Options: (a) accept the wall time on every PR; (b) run a single API on PR (default to 36) and the pair nightly; (c) shard the suite into parallel CI jobs. Decision deferred to writing-plans phase.

### 10.5 Manual / pre-release checklist (`docs/release-checklist.md`)

1. Real device with 20k+ photos: scroll grid top → bottom uninterrupted; watch frame rate via Profile HUD.
2. Pinch-densify while scrolling.
3. Force-stop app during indexer banner; relaunch; index resumes.
4. Airplane mode for the full session (sanity check on no-network).
5. Battery saver + low-RAM device (Pixel 4a class).
6. RTL locale (Arabic) — fast-scroller mirrors correctly.
7. TalkBack pass on grid → viewer → trash (manual a11y check on top of §10.3 automation).
8. Tablet / foldable inner display — bottom nav becomes navigation rail.
9. `createDeleteRequest` / `createTrashRequest` system sheets actually appear and behave correctly on at least two OEM skins (Pixel + Samsung).

### 10.6 Explicit non-testing

- Espresso E2E — covered by screenshots + instrumented MediaStore at 10× the speed.
- UiAutomator-driven system delete/trash confirm sheets — faked at the `IntentSender` boundary; manual checklist covers real flow.

### 10.7 Performance gates (release blockers)

The §1 success criteria are not testable as written — "60 fps on 20k photos" needs a baseline. v1 release is blocked until these numeric gates are met, measured via Macrobenchmark on the CI emulator + a single physical Pixel 4a class device. Macrobenchmark is NOT deferred — without it the success criteria are aspirational.

| # | Gate | Method | Threshold |
|---|---|---|---|
| G1 | Cold-start time to first interactive frame (TTID) | Macrobenchmark `StartupTimingMetric` over the cold-start journey, 10 iterations, median | ≤ 1000 ms on flagship class, ≤ 1500 ms on Pixel 4a class |
| G2 | Default grid scroll frame timing, 20k-photo library | Macrobenchmark `FrameTimingMetric` over a programmatic fling sequence, 10 iterations | P50 frame ≤ 16.6 ms, P95 ≤ 33 ms (≤ 1 frame skip per 30 frames) |
| G3 | Calendar scroll frame timing | Same instrument, 10 iterations | P50 ≤ 16.6 ms, P95 ≤ 33 ms |
| G4 | Viewer swipe between pages, 20k-photo library | `FrameTimingMetric` over `HorizontalPager` swipes | P50 ≤ 16.6 ms, P95 ≤ 33 ms |
| G5 | First-launch indexer wall time | Instrumented test, 20k seeded photos on Pixel 4a class emulator | ≤ 30 s end to end (matches §1 success criterion) |
| G6 | First-launch indexer checkpoint | Same | ≤ 10 s at 5k photos (ensures linear-ish progress, not back-loaded) |
| G7 | Sync wall time (steady state) | Instrumented test with 50k photo_index rows + 100 ContentObserver pulses | Each sync ≤ 200 ms wall time |
| G8 | Bitmap memory peak in viewer | Macrobenchmark `MemoryUsageMetric` while pager swipes | Peak ≤ 80 MB |
| G9 | APK size (release, R8-shrunk) | `assembleRelease` output | ≤ 10 MB |
| G10 | Clean build time | `./gradlew clean assembleDebug` on developer hardware spec (M-class laptop) | ≤ 180 s |

These are explicit blockers, not informational. Implementation plan must produce passing Macrobenchmark runs before the Play Store internal-testing track is opened.

---

## 11. Phase 2 (Deferred — Not in v1)

- **Map view** — fifth bottom-nav slot is reserved. Phase 2 ships:
  - Manifest: add `ACCESS_MEDIA_LOCATION` (declared **and** runtime-requested, with rationale screen).
  - Projection: re-add `LATITUDE` / `LONGITUDE` to `MediaStorePhotoSource`.
  - Room migration: add `lat`/`lng` columns to `photo_index`.
  - One-time backfill: indexer re-scans MediaStore once the permission is granted to populate the new columns. Re-scan is gated on user-visible "Building map index — N%" banner inside Map view; other features remain unaffected.
  - Storage consideration: location is sensitive — Phase 2 should also evaluate SQLCipher for `gallery.db` before location is persisted.
- **Search** (text · date range · place name) — reuses `photo_index` once location is populated; text search uses MediaStore `DISPLAY_NAME`.
- **On-device face / object clustering** (ML Kit) — heavy; Phase 3 candidate.
- **App-lock** (biometric / PIN).
- **Hidden / secure album.**
- **EXIF stripping on share** — toggle in share sheet ("Send without location"). v1 share leaks EXIF; documented in privacy policy.

---

## 12. Open Risks

| Risk | Mitigation |
|---|---|
| MediaStore ContentObserver dropping events on some OEMs | `onResume` debounced `incrementalSync()`; observer is `ProcessLifecycleOwner`-STARTED-scoped (re-registered each foreground) |
| MediaStore in-place edits (Google Photos) silently shifting photos to wrong calendar day | `incrementalSync()` compares `DATE_MODIFIED` per row + uses `MediaStore.getGeneration()` fast-skip; mutation detection has explicit unit + property tests |
| Indexer build time on very large libraries (100k+) | Expedited WorkManager job, bulk inserts in batches of 500 inside per-batch Room transactions, grid usable throughout |
| Compose shared-element transitions on older minSdk-30 devices | Requires Compose 1.7+; tested on emulator API 30; fallback to no-transition cross-fade if rendering issue surfaces |
| Play Store reviewers questioning the broad media permission | Privacy policy + explainer card + Data Safety form aligned and unambiguous; manifest has no `INTERNET` and no `ACCESS_MEDIA_LOCATION` in v1 |
| Transitive dependency silently introducing `INTERNET` via manifest merger | Gradle merged-manifest check fails the build; instrumented `manifest_has_no_internet_permission` test fails CI (§8.4) |
| Sync transaction visible mid-state to a concurrent Flow reader | Sync MediaStore cursor walk runs OUTSIDE the write transaction; diff-and-apply runs inside `withTransaction { }`; atomicity assertion uses set-equality not cardinality (§10.1) |
| Pinch-to-densify causing visible jank mid-gesture | Density change applies on gesture release, not during drag; visual scale via `Modifier.graphicsLayer` during pinch (§7.1) |
| Viewer OOM at 4096px × 3 pages | Tile-based subsampling is default-on; only current page goes to full resolution; neighbor pages capped at 1024px (§7.3) |
| ContentObserver storm under Google Photos batch import | 2-second trailing-edge debounce + `invalidate()` only when row set changed (§5.3) |
| Coil disk cache leaking via Auto Backup or D2D transfer | `allowBackup="false"` + explicit `dataExtractionRules` with BOTH `<cloud-backup>` and `<device-transfer>` rule sets (§8.1) |
| Cast / WearOS / external display mirroring leaking photos | `FLAG_SECURE` on the viewer window (§7.3) |
| Share recipient retaining persistable URI grant after reboot | Share intent uses `FLAG_GRANT_READ_URI_PERMISSION` only; persistable flag explicitly forbidden (§7.3) |
| Stale photo paths leaked via Coil exception messages in crash log | Positive-whitelist redaction with active `Throwable.message` / cause-chain scrubber (§8.3) |
| 60 fps claim untested | Macrobenchmark gates G1–G8 in §10.7 are release blockers |

---

## 13. Next Step

Invoke the writing-plans skill to produce a phased implementation plan from this spec. Items in §14 are explicit inputs to that plan — they are unresolved by design.

---

## 14. Implementation-time decisions (resolve during planning, not by speccing them more)

A two-pass review surfaced these as genuine decision points where extra spec text wouldn't help — they need to be resolved by code or a brief decision memo during the implementation plan. Listed here so writing-plans treats them as first-class plan tasks rather than buried prose.

### 14.1 Security / privacy

- **D1 — Tapjacking protection** on in-app destructive dialogs (e.g., "Delete permanently"): `filterTouchesWhenObscured = true` on the confirm button. Plan task: audit every destructive Compose dialog at implementation time.
- **D2 — SQLCipher boundary.** Album names ("Therapy", "Custody handoff") are intimate metadata in v1. Decide between (a) encrypt `gallery.db` now via SQLCipher, (b) defer encryption to Phase 2 alongside location, (c) accept on-device-at-rest exposure as in-scope and document. Recommended: (b), but the decision belongs in the plan.
- **D3 — Trash 30-day expiry UX.** §7.6 promises "30 days" but `DATE_EXPIRES` is set by MediaStore and not user-extendable. Plan task: display per-photo expiry date (not "30 days" global), refresh `DATE_EXPIRES` on every Trash screen load, show a one-time warning for entries within 24 h of expiry, handle "expired during user's tap" gracefully.

### 14.2 Data layer

- **D4 — `incrementalSync()` scope-by-window optimization.** Current sync does two full cursor walks. After first launch, the cursor walk could filter by `DATE_MODIFIED > lastSyncTimestamp` for arrivals/mutations, but departures still require a full ID scan. Plan task: benchmark whether the optimization is worth the complexity at 50k+ photos.
- **D5 — `populateIndex()` transaction granularity.** Per-batch (~40 fsyncs for 20k photos) vs single transaction (one fsync, larger WAL). Benchmark during implementation.
- **D6 — Calendar month list eagerness.** `dailyBucketsForMonth` currently returns per-month; the month list itself in §7.2 is "vertical scrolling list of months" — must be paged with `LazyColumn`, not eagerly resolved. Plan task: define the month paging shape (Paging 3 over a synthetic `MonthSource`, or `LazyColumn` items computing their own `Flow<DayBucket>` lazily).
- **D7 — `Photo.isFavorite` JOIN cost.** Per-row JOIN against `favorites` table at paging emit is expensive at 20k photos. Plan task: batched-decorate (load page, bulk-fetch favorite IDs into a `Set<Long>`, decorate) vs per-row LEFT JOIN.

### 14.3 Testing infrastructure

- **D8 — Lint deny-list self-test.** §8.4 #4 bans `okhttp3.*` etc., but no test verifies the rule fires. Plan task: add a Gradle test that creates a fixture file importing a banned API and asserts `./gradlew lint` fails with the expected violation.
- **D9 — A11y golden values.** §10.3 says contentDescription "exists"; needs explicit golden-string assertion per state ("Photo from January 14, 2026", not just non-null). Plan task: enumerate golden strings per a11y test in a resource bundle.
- **D10 — LeakCanary integration.** Spec is silent on memory-leak detection. Plan task: add LeakCanary to the debug build type; gate PRs on no new leaks.
- **D11 — ContentObserver rotation re-registration test.** ProcessLifecycleOwner scoping handles process-level lifecycle, but composables registering observers can multiply on rotation. Plan task: add an instrumented test asserting observer count is stable across 10 rotations.
- **D12 — Selection-mode rotation persistence.** `SavedStateHandle` round-trip claimed in §7.1, no test. Plan task: add a Compose UI test for the multi-select state crossing a rotation.
- **D13 — WorkManager retry policy.** Indexer first-launch can hit exceptions on batch N of N+1. Plan task: define retry policy (linear backoff, max-attempts), test it.
- **D14 — Phase 2 migration test (`MigrationTestHelper`).** When Phase 2 adds lat/lng columns, the migration must be testable. Plan task: bake `MigrationTestHelper` infrastructure into v1's test setup so Phase 2 inherits it.

### 14.4 UI / UX

- **D15 — Sticky date header snap behavior** (visual test only catches static cases). Plan task: a Compose UI test driving `performScrollToIndex` across month boundaries, asserting header text updates synchronously with scroll.
- **D16 — Coil disk cache size cap.** Default ~250 MB on first install. Plan task: pin to a sensible cap (50–100 MB) explicitly, with `DiskCache.Builder(...).maxSizeBytes(...)`.
- **D17 — Coil low-storage / IOException path.** What does a thumbnail load do when the disk cache write fails (low storage)? Plan task: surface a one-time toast, fall back to memory-only, document the recovery path.
- **D18 — Cold-start eager init audit.** Hilt + Room + DataStore + WorkManager + Coil all wire through Application's `@Inject` graph. Plan task: audit what's actually required for first frame vs deferrable, hit the G1 gate (≤ 1500 ms on Pixel 4a class).

### 14.5 Release infrastructure

- **D19 — CI sharding decision.** §10.4 lists three options for the 13–16 min wall time. Plan task: pick one and configure.
- **D20 — Roborazzi vs Paparazzi spike.** Stated as a one-day spike at implementation start. Plan task: time-box and decide; pin in `libs.versions.toml`.

Each `D#` becomes a discrete plan task with acceptance criteria. Writing-plans should treat them as such, not as background prose to be discovered while building.
