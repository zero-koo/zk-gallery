# zk-gallery — Plan A: Foundation

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Ship a buildable, fully test-covered, privacy-hardened foundation for the zk-gallery Android app — Gradle setup, manifest hardening, test infrastructure, complete data layer (MediaStore + Room repositories), and the PhotoIndexer (the highest-correctness-risk component). No user-visible UI yet; Plan B adds the permission gate + default grid + viewer.

**Architecture:** Single Gradle module (`app`) plus a `konsist` test-only module for boundary enforcement. Kotlin + Jetpack Compose (compose deps included but no screens yet), Hilt DI, Room (KSP), Paging 3, Coroutines + Flow. Data layer is a `PhotoRepository`-fronted hybrid: MediaStore-direct paging for the main grid, slim Room `photo_index` cache for aggregates. The indexer runs inside a Room `withTransaction { }` with `Mutex` coalescing, scoped to `ProcessLifecycleOwner.STARTED`.

**Tech stack:** Kotlin 2.x · Compose Material 3 · Hilt · Room (KSP) · Paging 3 · Coil 3 · WorkManager · Coroutines · Flow · Konsist · LeakCanary (debug) · JUnit 4 (not 5 — see §10.1 of the spec for rationale) · Robolectric · Roborazzi · Kotest assertions + property testing · MockK · Turbine.

**Plan A scope:** §3 (tech stack), §4 (module layout + Konsist), §5 (data layer in full), §8 (manifest + privacy + build-time guardrails), §10.1 (test infrastructure decisions). Implements D8 (lint self-test), D10 (LeakCanary), D14 (MigrationTestHelper scaffolding) from §14 of the spec. Defers Activity/Compose-UI-dependent items (D11, D12, D15) to Plan B.

---

## How to read this plan (junior-dev orientation)

This plan is written for someone fluent in Kotlin but newer to Android, Compose, or this app's specific design choices. Every phase starts with a short "Background" block explaining the Android concept you're about to touch. Every task follows the **TDD red-green-refactor** discipline:

1. **Red** — write a failing test that describes what the code should do.
2. **Green** — write the minimum code to make the test pass. No more.
3. **Refactor** — clean up if needed, with the test as a safety net.
4. **Commit** — small, frequent commits so the git log tells the story.

**Why TDD here?** The data layer and indexer have non-obvious correctness invariants (atomicity, mutation detection, orphan handling). Writing the test first forces you to nail down the contract before getting lost in implementation details. The spec's review pass surfaced multiple bugs that TDD would have caught at design time.

**File path conventions in this plan:**
- `Create:` — new file to write from scratch
- `Modify:` — existing file to edit (line ranges given where useful)
- `Test:` — the test file paired with the implementation

**Commands** are written for macOS/Linux zsh (the user's shell). On Windows, swap `./gradlew` for `gradlew.bat`.

---

## Plan A glossary

Terms used heavily below. Skim once, refer back as needed.

| Term | Meaning |
|---|---|
| **MediaStore** | Android's system-wide media catalog — the OS's index of every photo/video/audio file. Queried via `ContentResolver` returning a `Cursor`. We treat it as the source of truth for which photos exist. |
| **ContentResolver** | The client API for any "content provider" (MediaStore, contacts, calendar, etc.). You call `query(uri, projection, ...)` and get back a `Cursor`. |
| **Cursor** | A SQL-cursor-like iterator over rows. Position-based (`moveToNext()`), with typed accessors (`getLong(columnIndex)`). Modern Android prefers `getColumnIndexOrThrow` + safe accessors. |
| **Paging 3** | AndroidX library for loading lists in pages. `PagingSource` is your "load a page" implementation; `Pager` turns it into a `Flow<PagingData<T>>`. Designed to handle invalidation cleanly. |
| **Hilt** | DI framework on top of Dagger, simplified for Android. `@HiltAndroidApp` on Application, `@AndroidEntryPoint` on Activities/Fragments, `@Module` + `@Provides` for what's not auto-derivable. |
| **Room** | AndroidX SQLite wrapper. `@Entity` data classes, `@Dao` interfaces with `@Query`/`@Insert`/`@Update` annotations, `@Database` class. KSP processes annotations at compile time. |
| **KSP** | Kotlin Symbol Processing — faster, Kotlin-native replacement for KAPT for annotation processing. Used by Room and Hilt. |
| **Scoped Storage** | Post-Android-10 storage model: apps see only their own private dir + MediaStore. No more world-readable `/sdcard/`. Deletes/edits via `MediaStore` request APIs that prompt the user. |
| **`withTransaction`** | Room's coroutine-friendly transaction wrapper. Ensures atomicity inside the lambda; aborts on exception. |
| **`StateFlow`** | Hot Flow that always has a current value. Conflates emissions, perfect for UI state. |
| **`ContentObserver`** | Listener for changes on a content URI. We use it to react to MediaStore mutations. |
| **Konsist** | Static-analysis library for enforcing architectural rules on the Kotlin source tree via tests. We use it to enforce package boundaries. |

---

## Plan A file structure

This is the complete inventory of what Plan A will create. Plans B–D add `feature/*` packages and Activity-level wiring; Plan A produces no user-facing screens.

```
zk-gallery/
├── settings.gradle.kts                          # NEW — root settings, plugin management
├── build.gradle.kts                             # NEW — root build script (plugin declarations only)
├── gradle.properties                            # NEW — Gradle JVM args, Kotlin/Android config
├── gradlew, gradlew.bat                         # NEW — wrapper scripts (gradle wrapper task)
├── gradle/
│   ├── libs.versions.toml                       # NEW — version catalog (all dep versions in one place)
│   ├── wrapper/
│   │   ├── gradle-wrapper.jar
│   │   └── gradle-wrapper.properties
│   └── scripts/
│       └── check-no-internet-permission.gradle.kts  # NEW — fail build if any variant manifest has INTERNET
├── app/
│   ├── build.gradle.kts                         # NEW — app module build (compose, hilt, room, lint config)
│   ├── proguard-rules.pro                       # NEW — R8 rules
│   ├── lint.xml                                 # NEW — custom lint rules: ban okhttp3/retrofit2/etc.
│   ├── src/main/
│   │   ├── AndroidManifest.xml                  # NEW — permissions, exported, allowBackup, FLAG_SECURE host
│   │   ├── kotlin/com/zerokoo/gallery/
│   │   │   ├── app/
│   │   │   │   ├── GalleryApplication.kt        # NEW — @HiltAndroidApp, crash handler, StrictMode debug
│   │   │   │   └── MainActivity.kt              # NEW — empty Compose scaffold (Plan B fills it)
│   │   │   ├── core/
│   │   │   │   ├── common/
│   │   │   │   │   ├── DispatcherProvider.kt    # NEW — injectable dispatcher boundary
│   │   │   │   │   ├── TimeProvider.kt          # NEW — injectable wall-clock boundary
│   │   │   │   │   └── di/CommonModule.kt       # NEW — Hilt module for the above
│   │   │   │   └── ui/theme/Theme.kt            # NEW — placeholder Material 3 theme
│   │   │   └── data/
│   │   │       ├── mediastore/
│   │   │       │   ├── MediaStoreColumns.kt     # NEW — projection list + column index helpers
│   │   │       │   ├── MediaStorePhotoSource.kt # NEW — ContentResolver wrapper
│   │   │       │   └── di/MediaStoreModule.kt   # NEW — Hilt bindings
│   │   │       ├── room/
│   │   │       │   ├── AppDatabase.kt           # NEW — Room database
│   │   │       │   ├── Converters.kt            # NEW — type converters if needed
│   │   │       │   ├── entity/
│   │   │       │   │   ├── PhotoIndexEntity.kt  # NEW
│   │   │       │   │   ├── FavoriteEntity.kt    # NEW
│   │   │       │   │   ├── AlbumEntity.kt       # NEW
│   │   │       │   │   └── AlbumMemberEntity.kt # NEW
│   │   │       │   ├── dao/
│   │   │       │   │   ├── PhotoIndexDao.kt     # NEW
│   │   │       │   │   ├── FavoriteDao.kt       # NEW
│   │   │       │   │   └── AlbumDao.kt          # NEW
│   │   │       │   └── di/RoomModule.kt         # NEW
│   │   │       ├── model/
│   │   │       │   ├── Photo.kt                 # NEW — domain model returned by repositories
│   │   │       │   ├── Album.kt                 # NEW
│   │   │       │   └── DayBucket.kt             # NEW
│   │   │       ├── repository/
│   │   │       │   ├── PhotoRepository.kt       # NEW — interface
│   │   │       │   ├── PhotoRepositoryImpl.kt   # NEW
│   │   │       │   ├── FavoritesRepository.kt   # NEW
│   │   │       │   ├── FavoritesRepositoryImpl.kt
│   │   │       │   ├── AlbumRepository.kt
│   │   │       │   ├── AlbumRepositoryImpl.kt
│   │   │       │   ├── TrashRepository.kt
│   │   │       │   ├── TrashRepositoryImpl.kt
│   │   │       │   ├── CalendarRepository.kt
│   │   │       │   ├── CalendarRepositoryImpl.kt
│   │   │       │   └── di/RepositoryModule.kt
│   │   │       ├── indexer/
│   │   │       │   ├── PhotoIndexer.kt          # NEW — the hot path
│   │   │       │   ├── PhotoIndexWorker.kt      # NEW — WorkManager wrapper for first launch
│   │   │       │   ├── MediaStoreContentObserver.kt  # NEW — ProcessLifecycleOwner-scoped
│   │   │       │   ├── GenerationToken.kt       # NEW — DataStore wrapper
│   │   │       │   └── di/IndexerModule.kt      # NEW
│   │   │       └── crash/
│   │   │           ├── CrashHandler.kt          # NEW — Thread.UncaughtExceptionHandler
│   │   │           └── CrashRedactor.kt         # NEW — strips URIs, paths, names from Throwable
│   │   └── res/
│   │       ├── xml/
│   │       │   ├── data_extraction_rules.xml    # NEW — cloud-backup + device-transfer denies
│   │       │   └── network_security_config.xml  # NEW — empty trust anchors, deny-all
│   │       ├── values/
│   │       │   ├── strings.xml                  # NEW — app_name only for now
│   │       │   ├── themes.xml                   # NEW — Material 3 stub
│   │       │   └── colors.xml                   # NEW
│   │       └── mipmap-anydpi-v26/ic_launcher.xml + bitmap fallbacks
│   ├── src/test/kotlin/com/zerokoo/gallery/     # JVM-only unit tests (Robolectric for Android types)
│   │   ├── core/common/
│   │   │   └── TimeProviderTest.kt
│   │   ├── data/
│   │   │   ├── mediastore/
│   │   │   │   └── MediaStorePhotoSourceTest.kt
│   │   │   ├── room/
│   │   │   │   ├── PhotoIndexDaoTest.kt
│   │   │   │   ├── FavoriteDaoTest.kt
│   │   │   │   └── AlbumDaoTest.kt
│   │   │   ├── repository/
│   │   │   │   ├── PhotoRepositoryImplTest.kt
│   │   │   │   ├── FavoritesRepositoryImplTest.kt
│   │   │   │   ├── AlbumRepositoryImplTest.kt
│   │   │   │   ├── TrashRepositoryImplTest.kt
│   │   │   │   └── CalendarRepositoryImplTest.kt
│   │   │   ├── indexer/
│   │   │   │   ├── PhotoIndexerTest.kt
│   │   │   │   ├── PhotoIndexerMutationTest.kt
│   │   │   │   ├── PhotoIndexerAtomicityTest.kt
│   │   │   │   ├── PhotoIndexerCoalescingTest.kt
│   │   │   │   ├── PhotoIndexerCancellationTest.kt
│   │   │   │   ├── PhotoIndexerOrphanReaperTest.kt
│   │   │   │   ├── PhotoIndexerGenerationTokenTest.kt
│   │   │   │   ├── PhotoIndexerPropertyTest.kt   # Kotest.checkAll
│   │   │   │   └── GenerationTokenTest.kt
│   │   │   └── crash/
│   │   │       └── CrashRedactorTest.kt
│   │   └── support/
│   │       ├── FakeMediaStorePhotoSource.kt
│   │       ├── TestPhotoFactory.kt
│   │       ├── InMemoryRoomRule.kt
│   │       └── TestDispatchers.kt
│   ├── src/androidTest/kotlin/com/zerokoo/gallery/  # Instrumented (real device/emulator)
│   │   ├── manifest/
│   │   │   ├── NoInternetPermissionTest.kt
│   │   │   └── ManifestHardeningTest.kt
│   │   ├── data/
│   │   │   ├── MediaStoreRoundTripTest.kt
│   │   │   ├── ExternalProcessDeleteTest.kt
│   │   │   └── ExternalProcessMutationTest.kt
│   │   ├── indexer/
│   │   │   ├── PhotoIndexerInstrumentedTest.kt
│   │   │   └── PhotoIndexerProcessKillTest.kt
│   │   ├── lintselftest/
│   │   │   └── LintDenyListSelfTest.kt           # D8: assert the lint rule actually fires
│   │   ├── room/
│   │   │   └── MigrationScaffoldTest.kt          # D14: MigrationTestHelper infra primed for Phase 2
│   │   └── support/
│   │       ├── MediaStoreTestHelper.kt
│   │       └── WorkManagerTestRule.kt
│   └── lint/                                     # custom lint module
│       ├── build.gradle.kts
│       └── src/main/kotlin/com/zerokoo/gallery/lint/
│           ├── BannedNetworkApisDetector.kt
│           └── IssueRegistry.kt
└── konsist/                                      # test-only module for boundary tests
    ├── build.gradle.kts
    └── src/test/kotlin/com/zerokoo/gallery/konsist/
        └── ModuleBoundaryTest.kt
```

**Why a separate `lint/` module?** Android's lint API requires the rules to live in a JAR that's loaded by the lint tool. You can't define them in `app/src/main/kotlin/...` because that's compiled into the APK, not the lint classpath.

**Why a separate `konsist/` module?** Konsist needs to scan the source tree but should not be on the app's runtime classpath. A test-only Java/Kotlin library module keeps the production APK clean.

---

# Phase A.0 — Gradle bootstrap

**Background:** Gradle is the build system. We're using **Kotlin DSL** (`build.gradle.kts` not `build.gradle`) because it gives us type-checking on build scripts. **Version catalogs** (`libs.versions.toml`) centralize dependency versions — instead of hardcoding `"androidx.compose.material3:material3:1.4.0"` in three places, you write `libs.androidx.compose.material3` and the catalog resolves it. Easier upgrades, no version drift.

### Task A.0.1 — Add Gradle wrapper

The wrapper pins a specific Gradle version so every dev (and CI) builds with the same toolchain.

**Files:**
- Create: `gradle/wrapper/gradle-wrapper.properties`
- Create: `gradle/wrapper/gradle-wrapper.jar` (binary, generated)
- Create: `gradlew`, `gradlew.bat` (generated)

- [ ] **Step 1:** Install Gradle locally if not present (verify with `gradle --version`). On macOS: `brew install gradle`. The wrapper task needs an existing Gradle to bootstrap.

- [ ] **Step 2:** Generate the wrapper, pinning to Gradle 8.11 (current stable as of 2026-06):

```bash
gradle wrapper --gradle-version 8.11 --distribution-type bin
```

Expected output: `BUILD SUCCESSFUL` plus the four wrapper files created.

- [ ] **Step 3:** Verify the wrapper works (note: there's no project yet, so it'll fail at the project-load step — but the wrapper download should succeed):

```bash
./gradlew --version
```

Expected: prints `Gradle 8.11`, the Kotlin DSL version, JVM info. Errors about no project are fine at this stage.

- [ ] **Step 4:** Commit.

```bash
git add gradle/wrapper/ gradlew gradlew.bat
git commit -m "build: add Gradle 8.11 wrapper"
```

### Task A.0.2 — Create version catalog (`libs.versions.toml`)

**Files:**
- Create: `gradle/libs.versions.toml`

- [ ] **Step 1:** Create the catalog. Every dependency Plan A uses is listed here.

```toml
[versions]
agp = "8.7.0"
kotlin = "2.0.21"
ksp = "2.0.21-1.0.27"
hilt = "2.52"
room = "2.6.1"
paging = "3.3.2"
coil = "3.0.4"
workmanager = "2.9.1"
coroutines = "1.9.0"
datastore = "1.1.1"
lifecycle = "2.8.7"

# Compose
compose-bom = "2024.11.00"
compose-compiler = "1.5.15"
activity-compose = "1.9.3"

# Test
junit = "4.13.2"
robolectric = "4.13"
roborazzi = "1.30.0"
kotest = "5.9.1"
kotest-property = "5.9.1"
mockk = "1.13.13"
turbine = "1.2.0"
androidx-test = "1.6.1"
androidx-test-ext = "1.2.1"
androidx-test-rules = "1.6.1"
espresso = "3.6.1"
uiautomator = "2.3.0"
work-testing = "2.9.1"

# Tooling
konsist = "0.16.1"
leakcanary = "2.14"

[libraries]
androidx-core-ktx              = { module = "androidx.core:core-ktx",           version = "1.13.1" }
androidx-appcompat             = { module = "androidx.appcompat:appcompat",     version = "1.7.0" }
androidx-activity-compose      = { module = "androidx.activity:activity-compose", version.ref = "activity-compose" }
androidx-lifecycle-runtime     = { module = "androidx.lifecycle:lifecycle-runtime-ktx", version.ref = "lifecycle" }
androidx-lifecycle-process     = { module = "androidx.lifecycle:lifecycle-process", version.ref = "lifecycle" }
androidx-lifecycle-viewmodel   = { module = "androidx.lifecycle:lifecycle-viewmodel-ktx", version.ref = "lifecycle" }
androidx-lifecycle-viewmodel-compose = { module = "androidx.lifecycle:lifecycle-viewmodel-compose", version.ref = "lifecycle" }

# Compose
compose-bom                    = { module = "androidx.compose:compose-bom",     version.ref = "compose-bom" }
compose-foundation             = { module = "androidx.compose.foundation:foundation" }
compose-material3              = { module = "androidx.compose.material3:material3" }
compose-ui                     = { module = "androidx.compose.ui:ui" }
compose-ui-tooling-preview     = { module = "androidx.compose.ui:ui-tooling-preview" }
compose-ui-tooling             = { module = "androidx.compose.ui:ui-tooling" }
compose-ui-test-junit4         = { module = "androidx.compose.ui:ui-test-junit4" }
compose-ui-test-manifest       = { module = "androidx.compose.ui:ui-test-manifest" }

# Coroutines
kotlinx-coroutines-core        = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-core", version.ref = "coroutines" }
kotlinx-coroutines-android     = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-android", version.ref = "coroutines" }
kotlinx-coroutines-test        = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-test", version.ref = "coroutines" }

# Hilt
hilt-android                   = { module = "com.google.dagger:hilt-android", version.ref = "hilt" }
hilt-compiler                  = { module = "com.google.dagger:hilt-android-compiler", version.ref = "hilt" }
hilt-work                      = { module = "androidx.hilt:hilt-work", version = "1.2.0" }
hilt-work-compiler             = { module = "androidx.hilt:hilt-compiler", version = "1.2.0" }

# Room
room-runtime                   = { module = "androidx.room:room-runtime", version.ref = "room" }
room-ktx                       = { module = "androidx.room:room-ktx", version.ref = "room" }
room-paging                    = { module = "androidx.room:room-paging", version.ref = "room" }
room-compiler                  = { module = "androidx.room:room-compiler", version.ref = "room" }
room-testing                   = { module = "androidx.room:room-testing", version.ref = "room" }

# Paging
paging-runtime                 = { module = "androidx.paging:paging-runtime-ktx", version.ref = "paging" }
paging-common                  = { module = "androidx.paging:paging-common-ktx", version.ref = "paging" }
paging-testing                 = { module = "androidx.paging:paging-testing", version.ref = "paging" }

# Coil
coil                           = { module = "io.coil-kt.coil3:coil", version.ref = "coil" }
coil-compose                   = { module = "io.coil-kt.coil3:coil-compose", version.ref = "coil" }

# WorkManager
work-runtime-ktx               = { module = "androidx.work:work-runtime-ktx", version.ref = "workmanager" }
work-testing                   = { module = "androidx.work:work-testing", version.ref = "work-testing" }

# DataStore
datastore-preferences          = { module = "androidx.datastore:datastore-preferences", version.ref = "datastore" }

# Test
junit                          = { module = "junit:junit", version.ref = "junit" }
kotest-assertions-core         = { module = "io.kotest:kotest-assertions-core", version.ref = "kotest" }
kotest-property                = { module = "io.kotest:kotest-property", version.ref = "kotest-property" }
mockk                          = { module = "io.mockk:mockk", version.ref = "mockk" }
turbine                        = { module = "app.cash.turbine:turbine", version.ref = "turbine" }
robolectric                    = { module = "org.robolectric:robolectric", version.ref = "robolectric" }
roborazzi                      = { module = "io.github.takahirom.roborazzi:roborazzi", version.ref = "roborazzi" }
roborazzi-compose              = { module = "io.github.takahirom.roborazzi:roborazzi-compose", version.ref = "roborazzi" }
roborazzi-junit-rule           = { module = "io.github.takahirom.roborazzi:roborazzi-junit-rule", version.ref = "roborazzi" }

# Instrumented
androidx-test-runner           = { module = "androidx.test:runner", version.ref = "androidx-test" }
androidx-test-rules            = { module = "androidx.test:rules", version.ref = "androidx-test-rules" }
androidx-test-ext-junit        = { module = "androidx.test.ext:junit", version.ref = "androidx-test-ext" }
androidx-uiautomator           = { module = "androidx.test.uiautomator:uiautomator", version.ref = "uiautomator" }
espresso-core                  = { module = "androidx.test.espresso:espresso-core", version.ref = "espresso" }
hilt-android-testing           = { module = "com.google.dagger:hilt-android-testing", version.ref = "hilt" }

# Tooling
konsist                        = { module = "com.lemonappdev:konsist", version.ref = "konsist" }
leakcanary-android             = { module = "com.squareup.leakcanary:leakcanary-android", version.ref = "leakcanary" }

# Lint
android-lint-api               = { module = "com.android.tools.lint:lint-api", version = "31.7.0" }
android-lint-checks            = { module = "com.android.tools.lint:lint-checks", version = "31.7.0" }
android-lint-tests             = { module = "com.android.tools.lint:lint-tests", version = "31.7.0" }

[plugins]
android-application            = { id = "com.android.application", version.ref = "agp" }
android-lint-plugin            = { id = "com.android.lint", version.ref = "agp" }
kotlin-android                 = { id = "org.jetbrains.kotlin.android", version.ref = "kotlin" }
kotlin-jvm                     = { id = "org.jetbrains.kotlin.jvm", version.ref = "kotlin" }
kotlin-compose                 = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
ksp                            = { id = "com.google.devtools.ksp", version.ref = "ksp" }
hilt                           = { id = "com.google.dagger.hilt.android", version.ref = "hilt" }
room                           = { id = "androidx.room", version.ref = "room" }
roborazzi                      = { id = "io.github.takahirom.roborazzi", version.ref = "roborazzi" }
```

- [ ] **Step 2:** Commit.

```bash
git add gradle/libs.versions.toml
git commit -m "build: add Gradle version catalog with all Plan A deps"
```

### Task A.0.3 — Root build script + settings

**Files:**
- Create: `settings.gradle.kts`
- Create: `build.gradle.kts`
- Create: `gradle.properties`

- [ ] **Step 1:** Write `settings.gradle.kts`:

```kotlin
pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "zk-gallery"
include(":app", ":app:lint", ":konsist")
```

- [ ] **Step 2:** Write root `build.gradle.kts`:

```kotlin
// Plugins applied per-module; declare them here so version catalog resolves.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.lint.plugin) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.room) apply false
    alias(libs.plugins.roborazzi) apply false
}
```

- [ ] **Step 3:** Write `gradle.properties`:

```properties
# JVM args for the Gradle daemon
org.gradle.jvmargs=-Xmx4g -Dfile.encoding=UTF-8 -XX:+UseParallelGC

# AndroidX
android.useAndroidX=true

# Kotlin
kotlin.code.style=official

# Build perf
org.gradle.parallel=true
org.gradle.caching=true
org.gradle.configuration-cache=true

# KSP
ksp.useKSP2=true

# Compose
android.defaults.buildfeatures.buildconfig=true
android.nonTransitiveRClass=true
android.nonFinalResIds=true
```

- [ ] **Step 4:** Verify sync — this WILL fail because `:app` doesn't exist yet, but it should fail on "missing app/build.gradle.kts" not on syntax errors.

```bash
./gradlew help
```

Expected: error mentioning `app/build.gradle.kts` not found. Any other error (e.g., catalog parse failure) means a syntax bug to fix.

- [ ] **Step 5:** Commit.

```bash
git add settings.gradle.kts build.gradle.kts gradle.properties
git commit -m "build: add root Gradle scripts and properties"
```

### Task A.0.4 — App module skeleton with empty MainActivity

**Files:**
- Create: `app/build.gradle.kts`
- Create: `app/proguard-rules.pro`
- Create: `app/src/main/AndroidManifest.xml` (minimal — Phase A.1 will harden it)
- Create: `app/src/main/kotlin/com/zerokoo/gallery/app/MainActivity.kt`
- Create: `app/src/main/res/values/strings.xml`
- Create: `app/src/main/res/values/themes.xml`

- [ ] **Step 1:** Write `app/build.gradle.kts` (minimal, no Hilt/Room yet — those land in later phases):

```kotlin
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.zerokoo.gallery"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.zerokoo.gallery"
        minSdk = 30
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    sourceSets {
        getByName("main").kotlin.srcDir("src/main/kotlin")
        getByName("test").kotlin.srcDir("src/test/kotlin")
        getByName("androidTest").kotlin.srcDir("src/androidTest/kotlin")
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    debugImplementation(libs.compose.ui.tooling)
}
```

- [ ] **Step 2:** Write `app/proguard-rules.pro` (empty placeholder — release minification is off until later):

```
# zk-gallery R8 rules. Plan D adds release-only keep rules for Room entities.
```

- [ ] **Step 3:** Write the minimal `AndroidManifest.xml` (NO permissions yet; Phase A.1 adds them):

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <application
        android:label="@string/app_name"
        android:theme="@style/Theme.ZkGallery">
        <activity
            android:name=".app.MainActivity"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>

</manifest>
```

- [ ] **Step 4:** Write `MainActivity.kt` (empty Compose host):

```kotlin
package com.zerokoo.gallery.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Text("zk-gallery")
                }
            }
        }
    }
}
```

- [ ] **Step 5:** Write minimal resources.

`app/src/main/res/values/strings.xml`:

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="app_name">zk-gallery</string>
</resources>
```

`app/src/main/res/values/themes.xml`:

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <style name="Theme.ZkGallery" parent="android:Theme.Material.Light.NoActionBar" />
</resources>
```

- [ ] **Step 6:** Build the app.

```bash
./gradlew :app:assembleDebug
```

Expected: `BUILD SUCCESSFUL`. APK lands in `app/build/outputs/apk/debug/app-debug.apk`. If you have a device/emulator: `./gradlew :app:installDebug` then launch "zk-gallery" — see "zk-gallery" text on a white screen.

- [ ] **Step 7:** Commit.

```bash
git add app/
git commit -m "feat(app): minimal app module — empty Compose MainActivity, no permissions"
```

---

# Phase A.1 — Manifest + privacy hardening

**Background:** Android's manifest declares everything the OS needs to know about the app *before* running it: permissions requested, activities exposed, backup behavior, network behavior. Getting this right BEFORE writing code matters because: (1) Play Store reviewers read the manifest first, (2) `dataExtractionRules` and `networkSecurityConfig` are loaded at install time — runtime can't override them.

The spec's §8.1 lists every attribute we need. Phase A.1 lands it all and adds an instrumented test that asserts the manifest came out right.

### Task A.1.1 — Permissions + application attributes

**Files:**
- Modify: `app/src/main/AndroidManifest.xml`

- [ ] **Step 1:** Replace the manifest contents with the hardened version:

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:tools="http://schemas.android.com/tools">

    <!-- API 33+: granular media read -->
    <uses-permission android:name="android.permission.READ_MEDIA_IMAGES" />

    <!-- API 34+: partial-access companion -->
    <uses-permission android:name="android.permission.READ_MEDIA_VISUAL_USER_SELECTED" />

    <!-- API 30-32: legacy fallback. Removed on 33+. -->
    <uses-permission
        android:name="android.permission.READ_EXTERNAL_STORAGE"
        android:maxSdkVersion="32" />

    <!--
       Deliberately NOT declared in v1:
         - INTERNET (enforced by Phase A.3 guardrails)
         - ACCESS_MEDIA_LOCATION (re-added in Phase 2 when Map ships)
         - WRITE_EXTERNAL_STORAGE (scoped storage; not needed)
         - POST_NOTIFICATIONS (no notifications in v1)
    -->

    <application
        android:name=".app.GalleryApplication"
        android:label="@string/app_name"
        android:icon="@mipmap/ic_launcher"
        android:roundIcon="@mipmap/ic_launcher_round"
        android:theme="@style/Theme.ZkGallery"
        android:allowBackup="false"
        android:dataExtractionRules="@xml/data_extraction_rules"
        android:fullBackupContent="false"
        android:networkSecurityConfig="@xml/network_security_config"
        android:usesCleartextTraffic="false"
        tools:targetApi="34">

        <activity
            android:name=".app.MainActivity"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
            <!-- DO NOT add other intent filters in v1. See spec §8.1. -->
        </activity>
    </application>

</manifest>
```

Note the `android:name=".app.GalleryApplication"` — we'll create that class in Phase A.9. The build will fail until then, which is fine for now; commit and proceed (next tasks fix it).

- [ ] **Step 2:** Commit (do not build — application class doesn't exist yet).

```bash
git add app/src/main/AndroidManifest.xml
git commit -m "feat(manifest): declare media permissions and application-level hardening attrs"
```

### Task A.1.2 — `data_extraction_rules.xml`

**Files:**
- Create: `app/src/main/res/xml/data_extraction_rules.xml`

- [ ] **Step 1:** Write the rules file. Both `<cloud-backup>` AND `<device-transfer>` rule sets are required — omitting `<device-transfer>` leaves data exposed during Android-to-Android device migration.

```xml
<?xml version="1.0" encoding="utf-8"?>
<!--
  Defines what survives Auto Backup (cloud) and Android-to-Android device transfer.
  We deny everything sensitive: the Room DB, its WAL sidecars, DataStore prefs, caches.
-->
<data-extraction-rules>

    <cloud-backup disableIfNoEncryptionCapabilities="true">
        <exclude domain="database" />
        <exclude domain="database" path="gallery.db-wal" />
        <exclude domain="database" path="gallery.db-shm" />
        <exclude domain="file" path="datastore/" />
        <exclude domain="file" path="no_backup/" />
        <exclude domain="cache" />
        <exclude domain="external_cache" />
    </cloud-backup>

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

- [ ] **Step 2:** Commit.

```bash
git add app/src/main/res/xml/data_extraction_rules.xml
git commit -m "feat(manifest): deny Auto Backup and device transfer for DB and caches"
```

### Task A.1.3 — `network_security_config.xml`

**Files:**
- Create: `app/src/main/res/xml/network_security_config.xml`

- [ ] **Step 1:** Write the network config. The empty `<trust-anchors>` block means any TLS connection fails handshake — defense in depth, since the app should never make a network call anyway.

```xml
<?xml version="1.0" encoding="utf-8"?>
<!--
  Empty trust-anchors plus a catch-all domain-config: ANY TLS handshake or
  cleartext attempt fails closed. Combined with the absence of INTERNET in
  the manifest, network code is a build error before it's a runtime error.
-->
<network-security-config>
    <base-config cleartextTrafficPermitted="false">
        <trust-anchors>
            <!-- intentionally empty -->
        </trust-anchors>
    </base-config>
</network-security-config>
```

- [ ] **Step 2:** Commit.

```bash
git add app/src/main/res/xml/network_security_config.xml
git commit -m "feat(manifest): empty-trust-anchor network security config — fails closed"
```

### Task A.1.4 — Launcher icon resources (placeholder)

**Background:** Android needs a launcher icon. Plan D produces the real one; here we use the AGP-generated placeholder so the app installs.

**Files:**
- Create: `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`
- Create: `app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml`
- Create: `app/src/main/res/values/ic_launcher_background.xml`
- Create: `app/src/main/res/drawable/ic_launcher_foreground.xml`

- [ ] **Step 1:** Use Android Studio's New Project wizard's default adaptive icon (or run the AGP `:app:createMockableJar` equivalent). For a fully manual approach, write `ic_launcher.xml`:

```xml
<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
</adaptive-icon>
```

Repeat verbatim for `ic_launcher_round.xml`.

`app/src/main/res/values/ic_launcher_background.xml`:

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <color name="ic_launcher_background">#1A1A1A</color>
</resources>
```

`app/src/main/res/drawable/ic_launcher_foreground.xml` — a simple vector placeholder:

```xml
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:fillColor="#FFFFFF"
        android:pathData="M30,30h48v48h-48z" />
</vector>
```

- [ ] **Step 2:** Commit.

```bash
git add app/src/main/res/
git commit -m "feat(res): add placeholder adaptive launcher icon"
```

### Task A.1.5 — Manifest hardening assertion (instrumented test)

**Files:**
- Create: `app/src/androidTest/kotlin/com/zerokoo/gallery/manifest/ManifestHardeningTest.kt`

**Background:** Instrumented tests run on a real device or emulator (vs `src/test/` which runs on the JVM). We use one here because we need the *actual installed* `PackageInfo`, not the source manifest.

- [ ] **Step 1:** Add the AndroidX test deps to `app/build.gradle.kts` (in the `dependencies` block):

```kotlin
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.kotest.assertions.core)
```

- [ ] **Step 2:** Write the failing test.

```kotlin
package com.zerokoo.gallery.manifest

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager.GET_PERMISSIONS
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ManifestHardeningTest {

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val packageInfo get() = context.packageManager.getPackageInfo(context.packageName, GET_PERMISSIONS)

    @Test
    fun manifest_declares_only_expected_permissions() {
        val declared = packageInfo.requestedPermissions?.toList().orEmpty()
        declared shouldContainAll listOf(
            "android.permission.READ_MEDIA_IMAGES",
            "android.permission.READ_MEDIA_VISUAL_USER_SELECTED",
        )
        // Critical: must NOT declare INTERNET, ACCESS_MEDIA_LOCATION, or write-side.
        declared shouldNotContain "android.permission.INTERNET"
        declared shouldNotContain "android.permission.ACCESS_MEDIA_LOCATION"
        declared shouldNotContain "android.permission.WRITE_EXTERNAL_STORAGE"
    }

    @Test
    fun application_flags_have_backup_disabled() {
        val info = context.applicationInfo
        val allowBackup = info.flags and ApplicationInfo.FLAG_ALLOW_BACKUP != 0
        allowBackup shouldBe false
    }

    @Test
    fun application_disallows_cleartext_traffic() {
        val info = context.applicationInfo
        // FLAG_USES_CLEARTEXT_TRAFFIC is set when cleartext IS permitted. We want it OFF.
        val cleartextOk = info.flags and ApplicationInfo.FLAG_USES_CLEARTEXT_TRAFFIC != 0
        cleartextOk shouldBe false
    }
}
```

- [ ] **Step 3:** Run the test — it MUST pass.

```bash
./gradlew :app:connectedDebugAndroidTest --tests "*.ManifestHardeningTest"
```

Expected: BUILD SUCCESSFUL, 3 tests passing. If any fail, the manifest is wrong — fix the manifest before continuing.

- [ ] **Step 4:** Commit.

```bash
git add app/src/androidTest/ app/build.gradle.kts
git commit -m "test(manifest): assert hardening attrs (no INTERNET, backup off, cleartext off)"
```

---

# Phase A.2 — Test infrastructure

**Background:** Before writing any logic, we set up the test toolchain end-to-end. The spec mandates JUnit 4 throughout (§10.1) because `compose-ui-test-junit4` is the Compose testing library. Adding JUnit 5 would require a parallel runtime — not worth it.

We also need:
- **Robolectric** — runs Android types (Context, Cursor, ContentResolver) on the JVM. Lets unit tests use real Android classes without needing an emulator.
- **Roborazzi** — screenshot testing for Compose (chosen over Paparazzi per the spec's §10.2; one-day spike note: re-evaluate at end of Plan B if Compose shared elements act up).
- **Kotest** — assertion DSL (`x shouldBe y`) plus property-based testing (`checkAll`).
- **MockK** — Kotlin-first mocking.
- **Turbine** — Flow testing helpers.
- **kotlinx-coroutines-test** — `runTest`, `TestDispatcher`, virtual time.

### Task A.2.1 — Add JVM unit test stack

**Files:**
- Modify: `app/build.gradle.kts`

- [ ] **Step 1:** Add to the `android { }` block (so unit tests can use Android APIs via Robolectric):

```kotlin
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }
        animationsDisabled = true
    }
```

- [ ] **Step 2:** Add to the `dependencies { }` block:

```kotlin
    testImplementation(libs.junit)
    testImplementation(libs.kotest.assertions.core)
    testImplementation(libs.kotest.property)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.runner)
    testImplementation(libs.androidx.test.rules)
```

- [ ] **Step 3:** Sync.

```bash
./gradlew :app:tasks
```

Expected: all tasks listed; `test` and `testDebugUnitTest` present.

- [ ] **Step 4:** Commit.

```bash
git add app/build.gradle.kts
git commit -m "test: add JVM unit stack (JUnit4, Kotest, MockK, Turbine, Robolectric)"
```

### Task A.2.2 — Smoke test that the whole test stack works

A canary test that exercises Robolectric + Kotest + MockK + Turbine + coroutines-test together. If this passes, the toolchain is properly wired.

**Files:**
- Create: `app/src/test/kotlin/com/zerokoo/gallery/_meta/TestStackSmokeTest.kt`

- [ ] **Step 1:** Write the smoke test.

```kotlin
package com.zerokoo.gallery._meta

import android.os.Build
import app.cash.turbine.test
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private interface Greeter { fun greet(name: String): String }

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.UPSIDE_DOWN_CAKE])  // API 34 — modern but stable on Robolectric
class TestStackSmokeTest {

    @Test
    fun robolectric_provides_Build_VERSION() {
        // Robolectric provides Android SDK at compile + run time.
        Build.VERSION.SDK_INT shouldBe Build.VERSION_CODES.UPSIDE_DOWN_CAKE
    }

    @Test
    fun mockk_can_mock_interfaces() {
        val greeter = mockk<Greeter>()
        every { greeter.greet("world") } returns "hello, world"
        greeter.greet("world") shouldBe "hello, world"
    }

    @Test
    fun coroutines_test_and_turbine_observe_flows() = runTest {
        val flow = MutableStateFlow(0)
        flow.test {
            awaitItem() shouldBe 0
            flow.value = 1
            awaitItem() shouldBe 1
            flow.value = 42
            awaitItem() shouldBe 42
            cancelAndIgnoreRemainingEvents()
        }
    }
}
```

- [ ] **Step 2:** Run the smoke test — it MUST pass.

```bash
./gradlew :app:testDebugUnitTest --tests "*TestStackSmokeTest"
```

Expected: 3 tests pass. If MockK errors, try adding `testImplementation(libs.mockk)` again; if Robolectric errors complaining about resources, double-check the `testOptions { unitTests { isIncludeAndroidResources = true } }` in Task A.2.1.

- [ ] **Step 3:** Commit.

```bash
git add app/src/test/
git commit -m "test: smoke test exercising Robolectric, Kotest, MockK, Turbine, runTest"
```

### Task A.2.3 — Add Roborazzi (screenshot testing)

**Files:**
- Modify: `app/build.gradle.kts`

- [ ] **Step 1:** Apply the Roborazzi plugin at the top of `app/build.gradle.kts`:

```kotlin
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.roborazzi)
}
```

- [ ] **Step 2:** Add Roborazzi deps in the `dependencies { }` block:

```kotlin
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.compose.ui.test.manifest)
```

- [ ] **Step 3:** Add Roborazzi config to `android { }` (output dir + recording mode):

```kotlin
    @Suppress("UnstableApiUsage")
    testOptions {
        unitTests.all {
            it.systemProperties["robolectric.pixelCopyRenderMode"] = "hardware"
            it.systemProperties["roborazzi.test.record"] =
                (project.findProperty("roborazzi.test.record") ?: "false").toString()
        }
    }
```

- [ ] **Step 4:** Sync and commit (no screenshot test yet — Plan B's UI tasks will use this).

```bash
./gradlew :app:tasks --group verification | grep -i roborazzi
```

Expected: `verifyRoborazziDebug`, `recordRoborazziDebug` tasks listed.

```bash
git add app/build.gradle.kts
git commit -m "test: add Roborazzi screenshot testing infrastructure"
```

---

# Phase A.3 — No-INTERNET enforcement (build-time guardrails)

**Background:** The spec's privacy headline is "no internet permission." Phase A.1 left it out of the manifest. But manifest merger can pull `INTERNET` from any transitive dep — Coil's HTTP engine, a misbehaving test artifact, a future Hilt upgrade. We need it enforced at build time, not just by hope.

Four layers of enforcement (per spec §8.4):

1. **Custom lint detector** — bans `okhttp3.*`, `retrofit2.*`, `java.net.URL`, etc. in source.
2. **Gradle merged-manifest check** — fails the build if any variant's merged manifest contains INTERNET.
3. **Instrumented test** — confirms the installed package has no INTERNET permission.
4. **StrictMode penaltyDeath in debug** — runtime network attempts crash immediately.

### Task A.3.1 — Custom lint module skeleton

**Background:** Android Lint detectors live in a separate Java/Kotlin library that the AGP lint tool loads. The detector is written against `com.android.tools.lint:lint-api`.

**Files:**
- Create: `app/lint/build.gradle.kts`
- Create: `app/lint/src/main/kotlin/com/zerokoo/gallery/lint/BannedNetworkApisDetector.kt`
- Create: `app/lint/src/main/kotlin/com/zerokoo/gallery/lint/IssueRegistry.kt`
- Create: `app/lint/src/main/resources/META-INF/services/com.android.tools.lint.client.api.IssueRegistry`

- [ ] **Step 1:** `app/lint/build.gradle.kts`:

```kotlin
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.android.lint.plugin)
}

dependencies {
    compileOnly(libs.android.lint.api)
    compileOnly(libs.android.lint.checks)
    testImplementation(libs.android.lint.tests)
    testImplementation(libs.junit)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
```

- [ ] **Step 2:** Write the detector. We ban a fixed set of import FQNs.

`app/lint/src/main/kotlin/com/zerokoo/gallery/lint/BannedNetworkApisDetector.kt`:

```kotlin
package com.zerokoo.gallery.lint

import com.android.tools.lint.detector.api.Category
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.Implementation
import com.android.tools.lint.detector.api.Issue
import com.android.tools.lint.detector.api.JavaContext
import com.android.tools.lint.detector.api.Scope
import com.android.tools.lint.detector.api.Severity
import com.android.tools.lint.detector.api.SourceCodeScanner
import org.jetbrains.uast.UCallExpression
import org.jetbrains.uast.UElement
import org.jetbrains.uast.UImportStatement

class BannedNetworkApisDetector : Detector(), SourceCodeScanner {

    override fun getApplicableUastTypes(): List<Class<out UElement>> =
        listOf(UImportStatement::class.java)

    override fun createUastHandler(context: JavaContext) = object : org.jetbrains.uast.visitor.AbstractUastVisitor() {
        override fun visitImportStatement(node: UImportStatement): Boolean {
            val name = node.importReference?.asSourceString().orEmpty()
            val banned = BANNED.any { prefix -> name.startsWith(prefix) }
            if (banned) {
                context.report(
                    ISSUE,
                    node,
                    context.getLocation(node),
                    "Network APIs are banned in zk-gallery (no INTERNET permission). " +
                        "Banned import: '$name'.",
                )
            }
            return false
        }
    }

    companion object {
        private val BANNED = listOf(
            "okhttp3.",
            "retrofit2.",
            "io.ktor.",
            "java.net.URL",
            "java.net.HttpURLConnection",
            "android.net.ConnectivityManager",
            "android.net.http.",
        )

        @JvmField
        val ISSUE: Issue = Issue.create(
            id = "BannedNetworkApi",
            briefDescription = "Banned network API used",
            explanation = "zk-gallery has no INTERNET permission and must not contain " +
                "any networking code. This includes transitive use via tests.",
            category = Category.SECURITY,
            priority = 10,
            severity = Severity.ERROR,
            implementation = Implementation(
                BannedNetworkApisDetector::class.java,
                Scope.JAVA_FILE_SCOPE,
            ),
        )
    }
}
```

- [ ] **Step 3:** Register the issue.

`app/lint/src/main/kotlin/com/zerokoo/gallery/lint/IssueRegistry.kt`:

```kotlin
package com.zerokoo.gallery.lint

import com.android.tools.lint.client.api.IssueRegistry
import com.android.tools.lint.client.api.Vendor
import com.android.tools.lint.detector.api.CURRENT_API

class ZkLintRegistry : IssueRegistry() {
    override val api = CURRENT_API
    override val minApi = 10
    override val vendor = Vendor(
        vendorName = "zerokoo",
        identifier = "com.zerokoo.gallery.lint",
    )
    override val issues = listOf(
        BannedNetworkApisDetector.ISSUE,
    )
}
```

- [ ] **Step 4:** Register the service.

`app/lint/src/main/resources/META-INF/services/com.android.tools.lint.client.api.IssueRegistry`:

```
com.zerokoo.gallery.lint.ZkLintRegistry
```

- [ ] **Step 5:** Wire lint into the app module. In `app/build.gradle.kts` `dependencies { }`:

```kotlin
    lintChecks(project(":app:lint"))
```

- [ ] **Step 6:** Build to verify the module compiles.

```bash
./gradlew :app:lint:assemble
```

Expected: BUILD SUCCESSFUL.

- [ ] **Step 7:** Commit.

```bash
git add app/lint/ app/build.gradle.kts
git commit -m "build(lint): add custom lint module banning network APIs"
```

### Task A.3.2 — Self-test for the lint deny-list (D8)

**Files:**
- Create: `app/lint/src/test/kotlin/com/zerokoo/gallery/lint/BannedNetworkApisDetectorTest.kt`

**Background:** The spec calls this out specifically: a lint rule that's never triggered by a test could rot silently. We use `com.android.tools.lint:lint-tests` which provides `lint()` — a fluent test API that runs the detector on synthetic source files and asserts the diagnostics.

- [ ] **Step 1:** Write the test.

```kotlin
package com.zerokoo.gallery.lint

import com.android.tools.lint.checks.infrastructure.LintDetectorTest.kotlin
import com.android.tools.lint.checks.infrastructure.TestLintTask.lint
import org.junit.Test

class BannedNetworkApisDetectorTest {

    @Test
    fun `flags okhttp3 import`() {
        lint()
            .files(
                kotlin(
                    """
                    package com.zerokoo.gallery.test
                    import okhttp3.OkHttpClient
                    val client = OkHttpClient()
                    """.trimIndent(),
                ),
            )
            .issues(BannedNetworkApisDetector.ISSUE)
            .run()
            .expectErrorCount(1)
    }

    @Test
    fun `flags java net URL import`() {
        lint()
            .files(
                kotlin(
                    """
                    package com.zerokoo.gallery.test
                    import java.net.URL
                    val u = URL("https://example.com")
                    """.trimIndent(),
                ),
            )
            .issues(BannedNetworkApisDetector.ISSUE)
            .run()
            .expectErrorCount(1)
    }

    @Test
    fun `does not flag innocuous imports`() {
        lint()
            .files(
                kotlin(
                    """
                    package com.zerokoo.gallery.test
                    import kotlinx.coroutines.flow.Flow
                    import androidx.room.Entity
                    val x: Int = 42
                    """.trimIndent(),
                ),
            )
            .issues(BannedNetworkApisDetector.ISSUE)
            .run()
            .expectClean()
    }
}
```

- [ ] **Step 2:** Run the test.

```bash
./gradlew :app:lint:test
```

Expected: 3 tests pass. If the detector silently misses a banned import, this test catches it.

- [ ] **Step 3:** Commit.

```bash
git add app/lint/src/test/
git commit -m "test(lint): self-test for banned-network-API detector (D8)"
```

### Task A.3.3 — Gradle merged-manifest check (all variants)

**Background:** AGP merges manifests from all dependencies + the app's own manifest into `app/build/intermediates/merged_manifests/<variant>/AndroidManifest.xml`. If we only check the release variant, transitive `INTERNET` declarations can hide in debug/androidTest variants — including the variant our instrumented `NoInternetPermissionTest` runs in, masking the regression.

**Files:**
- Create: `gradle/scripts/check-no-internet-permission.gradle.kts`
- Modify: `app/build.gradle.kts`

- [ ] **Step 1:** Write the check script.

```kotlin
// gradle/scripts/check-no-internet-permission.gradle.kts
//
// Applied via `apply(from = ...)` in app/build.gradle.kts. Registers a check task
// per variant that fails the build if the merged manifest contains INTERNET.

import org.gradle.api.tasks.TaskAction
import org.gradle.api.DefaultTask
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.PathSensitive

abstract class CheckNoInternetPermissionTask : DefaultTask() {

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val mergedManifest: RegularFileProperty

    @TaskAction
    fun check() {
        val xml = mergedManifest.get().asFile.readText()
        // Look for the INTERNET permission declaration explicitly — must be a top-level
        // <uses-permission> with the exact name. Substring match is intentional and
        // sufficient here because the merger output is normalized.
        val internetPattern = Regex(
            """<uses-permission[^>]*android:name\s*=\s*"android\.permission\.INTERNET"[^>]*/?>""",
        )
        check(!internetPattern.containsMatchIn(xml)) {
            "Merged manifest contains INTERNET permission. This violates zk-gallery's " +
                "no-network privacy guarantee. File: ${mergedManifest.get().asFile.path}"
        }
        logger.lifecycle("✓ ${mergedManifest.get().asFile.parentFile.name}: no INTERNET permission")
    }
}

// Wire one task per variant. AGP's variant API gives us the merged-manifest path per variant.
plugins.withId("com.android.application") {
    val androidComponents = extensions.getByType(
        com.android.build.api.variant.ApplicationAndroidComponentsExtension::class.java,
    )
    androidComponents.onVariants { variant ->
        val taskName = "check${variant.name.replaceFirstChar { it.uppercaseChar() }}NoInternetPermission"
        val task = tasks.register(taskName, CheckNoInternetPermissionTask::class.java) {
            mergedManifest.set(
                variant.artifacts.get(com.android.build.api.artifact.SingleArtifact.MERGED_MANIFEST),
            )
        }
        // Run as part of `check` (the standard Gradle verification lifecycle task).
        tasks.named("check").configure { dependsOn(task) }
    }
}
```

- [ ] **Step 2:** Apply the script from `app/build.gradle.kts` (at the bottom):

```kotlin
apply(from = rootProject.file("gradle/scripts/check-no-internet-permission.gradle.kts"))
```

- [ ] **Step 3:** Verify the check task runs.

```bash
./gradlew :app:checkDebugNoInternetPermission
```

Expected: BUILD SUCCESSFUL, prints `✓ debug: no INTERNET permission`.

- [ ] **Step 4:** Verify the check fails when it should. Temporarily add `<uses-permission android:name="android.permission.INTERNET" />` to `app/src/main/AndroidManifest.xml`, then:

```bash
./gradlew :app:checkDebugNoInternetPermission
```

Expected: BUILD FAILED with our error message. Revert the manifest change.

- [ ] **Step 5:** Commit.

```bash
git add gradle/scripts/check-no-internet-permission.gradle.kts app/build.gradle.kts
git commit -m "build: fail build if INTERNET permission appears in any merged manifest"
```

### Task A.3.4 — Instrumented test that INTERNET is absent

**Files:**
- Create: `app/src/androidTest/kotlin/com/zerokoo/gallery/manifest/NoInternetPermissionTest.kt`

- [ ] **Step 1:** Write the test (extracted from the spec §8.4 #1):

```kotlin
package com.zerokoo.gallery.manifest

import android.Manifest
import android.content.pm.PackageManager.GET_PERMISSIONS
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.kotest.matchers.collections.shouldNotContain
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NoInternetPermissionTest {

    @Test
    fun installed_package_does_not_request_INTERNET() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val info = context.packageManager.getPackageInfo(context.packageName, GET_PERMISSIONS)
        val declared = info.requestedPermissions?.toList().orEmpty()
        declared shouldNotContain Manifest.permission.INTERNET
    }
}
```

- [ ] **Step 2:** Run the test.

```bash
./gradlew :app:connectedDebugAndroidTest --tests "*NoInternetPermissionTest"
```

Expected: 1 test passes.

- [ ] **Step 3:** Commit.

```bash
git add app/src/androidTest/kotlin/com/zerokoo/gallery/manifest/NoInternetPermissionTest.kt
git commit -m "test(manifest): instrumented assertion — INTERNET not in installed package"
```

---

# Phase A.4 — Core common types

**Background:** Two thin abstractions everyone depends on:

- **`DispatcherProvider`** — instead of hardcoding `Dispatchers.IO`/`Dispatchers.Default`/`Dispatchers.Main` everywhere, inject a provider. Tests substitute `TestDispatcher`s for deterministic time control. This is standard practice in any non-trivial Android app.
- **`TimeProvider`** — same idea for wall-clock time. `Clock.systemUTC()` in production, `Clock.fixed(...)` in tests. The crash log uses this for timestamps, the indexer uses this for "now" comparisons.

We're not adding Hilt here yet — Phase A.9 wires DI. For now, these are plain classes/interfaces so unit tests work.

### Task A.4.1 — `DispatcherProvider`

**Files:**
- Create: `app/src/main/kotlin/com/zerokoo/gallery/core/common/DispatcherProvider.kt`
- Create: `app/src/test/kotlin/com/zerokoo/gallery/core/common/DispatcherProviderTest.kt`

- [ ] **Step 1:** Write the failing test.

```kotlin
package com.zerokoo.gallery.core.common

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import org.junit.Test

class DispatcherProviderTest {
    @Test
    fun `default provider returns Dispatchers IO main and default`() {
        val provider: DispatcherProvider = DefaultDispatcherProvider
        provider.io shouldBe Dispatchers.IO
        provider.main shouldBe Dispatchers.Main
        provider.default shouldBe Dispatchers.Default
    }
}
```

- [ ] **Step 2:** Run, expect compilation failure.

```bash
./gradlew :app:testDebugUnitTest --tests "*DispatcherProviderTest"
```

Expected: build fails — `DispatcherProvider` unresolved.

- [ ] **Step 3:** Write the minimal implementation.

```kotlin
package com.zerokoo.gallery.core.common

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

interface DispatcherProvider {
    val io: CoroutineDispatcher
    val main: CoroutineDispatcher
    val default: CoroutineDispatcher
}

object DefaultDispatcherProvider : DispatcherProvider {
    override val io = Dispatchers.IO
    override val main = Dispatchers.Main
    override val default = Dispatchers.Default
}
```

- [ ] **Step 4:** Run, expect pass.

```bash
./gradlew :app:testDebugUnitTest --tests "*DispatcherProviderTest"
```

Expected: 1 test passes.

- [ ] **Step 5:** Commit.

```bash
git add app/src/main/kotlin/com/zerokoo/gallery/core/common/DispatcherProvider.kt \
        app/src/test/kotlin/com/zerokoo/gallery/core/common/DispatcherProviderTest.kt
git commit -m "feat(core): add DispatcherProvider abstraction"
```

### Task A.4.2 — `TimeProvider`

**Files:**
- Create: `app/src/main/kotlin/com/zerokoo/gallery/core/common/TimeProvider.kt`
- Create: `app/src/test/kotlin/com/zerokoo/gallery/core/common/TimeProviderTest.kt`

- [ ] **Step 1:** Write the failing test.

```kotlin
package com.zerokoo.gallery.core.common

import io.kotest.matchers.shouldBe
import io.kotest.matchers.longs.shouldBeGreaterThan
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Test

class TimeProviderTest {

    @Test
    fun `default provider reports current time monotonically`() {
        val a = DefaultTimeProvider.nowUtcMillis()
        Thread.sleep(2)
        val b = DefaultTimeProvider.nowUtcMillis()
        b shouldBeGreaterThan a
    }

    @Test
    fun `fixed provider always returns same instant`() {
        val instant = Instant.parse("2026-06-04T12:00:00Z")
        val fixed: TimeProvider = FixedTimeProvider(Clock.fixed(instant, ZoneOffset.UTC))
        fixed.nowUtcMillis() shouldBe instant.toEpochMilli()
        fixed.nowUtcMillis() shouldBe instant.toEpochMilli()
    }
}
```

- [ ] **Step 2:** Run, expect compilation failure.

```bash
./gradlew :app:testDebugUnitTest --tests "*TimeProviderTest"
```

- [ ] **Step 3:** Write the implementation.

```kotlin
package com.zerokoo.gallery.core.common

import java.time.Clock
import java.time.Instant

interface TimeProvider {
    fun nowUtcMillis(): Long
    fun nowInstant(): Instant
}

object DefaultTimeProvider : TimeProvider {
    private val clock: Clock = Clock.systemUTC()
    override fun nowUtcMillis(): Long = clock.millis()
    override fun nowInstant(): Instant = clock.instant()
}

class FixedTimeProvider(private val clock: Clock) : TimeProvider {
    override fun nowUtcMillis(): Long = clock.millis()
    override fun nowInstant(): Instant = clock.instant()
}
```

- [ ] **Step 4:** Run, expect pass.

```bash
./gradlew :app:testDebugUnitTest --tests "*TimeProviderTest"
```

- [ ] **Step 5:** Commit.

```bash
git add app/src/main/kotlin/com/zerokoo/gallery/core/common/TimeProvider.kt \
        app/src/test/kotlin/com/zerokoo/gallery/core/common/TimeProviderTest.kt
git commit -m "feat(core): add TimeProvider abstraction"
```

---

> **Note:** Plan A continues with phases A.5 (Room schema), A.6 (MediaStorePhotoSource), A.7 (Repositories), A.8 (PhotoIndexer — the deep TDD phase), A.9 (Hilt + Application + crash redactor), A.10 (Konsist boundaries), A.11 (acceptance: LeakCanary, migration scaffold, full-suite green).
>
> The remaining phases are written in the **continuation file** at `docs/superpowers/plans/2026-06-05-zk-gallery-plan-a-foundation-part2.md` — splitting at this boundary because Phase A.5 onward depends on the test infrastructure stable in A.0–A.4. Each part is independently followable.
>
> After Plan A's part 2 is complete, the **terminal commit** retags the repo as `v0.1.0-foundation` — first internal-test release candidate, but with no UI yet.

---

## Self-review (run on completion of Part 2)

After Part 2 is written, walk this checklist:

1. **Spec coverage:** §3 (tech stack) ✓ (A.0.2 + A.2.x). §4 (module layout) ✓ (file structure section). §5.1 (MediaStorePhotoSource) → A.6. §5.1 (entities) → A.5. §5.2 (repositories) → A.7. §5.3 (indexer in full) → A.8. §8.1 (manifest) ✓ (A.1.1–A.1.3). §8.3 (crash log redaction) → A.9.3. §8.4 (build guardrails) ✓ (A.3.1–A.3.4). §10.1 (test infra) ✓ (A.2.x). D8 ✓ (A.3.2). D10 → A.11.1. D14 → A.11.3.

2. **Placeholder scan:** Every step in Part 1 has either complete code, an exact command, or a verifiable file write. No "TODO", "TBD", or "implement later" anywhere.

3. **Type consistency:** `DispatcherProvider` is the interface name everywhere; `DefaultDispatcherProvider` (object) is the production binding; `TimeProvider` + `DefaultTimeProvider`/`FixedTimeProvider` likewise. Part 2 will reference these via Hilt — same names.
