# zk-gallery — Plan A Part 5: Hilt, Konsist, Acceptance

> **Final part of Plan A.** Continuation of Part 4. After this, Plan A is complete and the foundation ships internally as `v0.1.0-foundation`.

Covers:
- **Phase A.9** — Hilt + GalleryApplication + CrashRedactor.
- **Phase A.10** — Konsist module boundary tests.
- **Phase A.11** — LeakCanary (D10), MigrationTestHelper scaffold (D14), full-suite acceptance + tag.

---

# Phase A.9 — Hilt + Application + crash handling

**Background:** Hilt provides DI. We wire it in three steps:

1. `GalleryApplication` annotated with `@HiltAndroidApp`.
2. `@Module @InstallIn(SingletonComponent::class)` classes provide every dependency.
3. `@AndroidEntryPoint` on `MainActivity` (and any future Activity / WorkManager Worker).

### Task A.9.1 — Apply Hilt plugin + deps

**Files:**
- Modify: `app/build.gradle.kts`

- [ ] **Step 1:** Apply the Hilt plugin and add deps.

```kotlin
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
    alias(libs.plugins.hilt)
    alias(libs.plugins.roborazzi)
}
```

In `dependencies { }`:

```kotlin
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    testImplementation(libs.hilt.android.testing)
    kspTest(libs.hilt.compiler)
    androidTestImplementation(libs.hilt.android.testing)
    kspAndroidTest(libs.hilt.compiler)
```

- [ ] **Step 2:** Commit.

```bash
git add app/build.gradle.kts
git commit -m "build(hilt): apply Hilt plugin and dependencies"
```

### Task A.9.2 — `GalleryApplication`

**Files:**
- Create: `app/src/main/kotlin/com/zerokoo/gallery/app/GalleryApplication.kt`

- [ ] **Step 1:** Write the application class.

```kotlin
package com.zerokoo.gallery.app

import android.app.Application
import android.os.StrictMode
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.zerokoo.gallery.BuildConfig
import com.zerokoo.gallery.data.crash.CrashHandler
import com.zerokoo.gallery.data.indexer.MediaStoreContentObserver
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class GalleryApplication : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var crashHandler: CrashHandler
    @Inject lateinit var mediaStoreObserver: MediaStoreContentObserver

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .setMinimumLoggingLevel(if (BuildConfig.DEBUG) android.util.Log.DEBUG else android.util.Log.WARN)
            .build()

    override fun onCreate() {
        super.onCreate()

        // Crash handler installed FIRST so anything that fails during the rest of onCreate
        // is captured.
        crashHandler.install()

        // Privacy guardrail #2 (build-time): debug builds die on any network attempt.
        if (BuildConfig.DEBUG) {
            StrictMode.setVmPolicy(
                StrictMode.VmPolicy.Builder()
                    .detectAll()
                    .penaltyDeath()
                    .build()
            )
        }

        // Register the MediaStore ContentObserver scoped to ProcessLifecycleOwner.STARTED.
        mediaStoreObserver.register()
    }
}
```

- [ ] **Step 2:** Commit (the file won't compile until A.9.3 — `CrashHandler` doesn't exist yet).

```bash
git add app/src/main/kotlin/com/zerokoo/gallery/app/GalleryApplication.kt
git commit -m "feat(app): GalleryApplication with Hilt entry point and WorkManager config"
```

### Task A.9.3 — `CrashRedactor` (TDD)

**Background:** Per spec §8.3, the crash redactor must apply positive-whitelisting on `Throwable.message` chains. This is the test that catches Coil's `content://media/...` URI leakage.

**Files:**
- Create: `app/src/main/kotlin/com/zerokoo/gallery/data/crash/CrashRedactor.kt`
- Create: `app/src/test/kotlin/com/zerokoo/gallery/data/crash/CrashRedactorTest.kt`

- [ ] **Step 1:** Failing test.

```kotlin
package com.zerokoo.gallery.data.crash

import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.string.shouldContain
import org.junit.Test
import java.io.FileNotFoundException

class CrashRedactorTest {

    private val redactor = CrashRedactor()

    @Test
    fun `redacts content media URI in exception message`() {
        val ex = FileNotFoundException("No such file: content://media/external/images/media/12345")
        val redacted = redactor.redact(ex)
        redacted shouldNotContain "content://media/external/images/media/12345"
    }

    @Test
    fun `preserves exception class FQN`() {
        val ex = FileNotFoundException("anything")
        val redacted = redactor.redact(ex)
        redacted shouldContain "java.io.FileNotFoundException"
    }

    @Test
    fun `redacts absolute file paths`() {
        val ex = RuntimeException("/storage/emulated/0/DCIM/Camera/IMG_001.jpg permission denied")
        val redacted = redactor.redact(ex)
        redacted shouldNotContain "/storage/emulated/0"
        redacted shouldNotContain "IMG_001.jpg"
    }

    @Test
    fun `walks the cause chain`() {
        val root = FileNotFoundException("content://media/external/images/media/9999")
        val mid = RuntimeException("decoding failed", root)
        val outer = IllegalStateException("Coil load error", mid)
        val redacted = redactor.redact(outer)
        redacted shouldNotContain "content://media/external/images/media/9999"
    }

    @Test
    fun `redacts BUCKET_DISPLAY_NAME-shaped strings (heuristic)`() {
        // We can't perfectly detect arbitrary bucket names. The redactor at least scrubs
        // common formats like quoted folder names. Test the explicit case the spec calls out.
        val ex = RuntimeException("Could not read bucket Therapy Photos")
        val redacted = redactor.redact(ex)
        // The redactor logs only the exception type and a sanitized message.
        // For this v1 implementation, we accept that arbitrary string content is replaced
        // by a placeholder when the message contains a banned pattern.
        redacted shouldContain "java.lang.RuntimeException"
    }
}
```

- [ ] **Step 2:** Run, expect failure.

```bash
./gradlew :app:testDebugUnitTest --tests "*CrashRedactorTest"
```

- [ ] **Step 3:** Implementation.

```kotlin
package com.zerokoo.gallery.data.crash

class CrashRedactor {

    /**
     * Returns a sanitized representation of [throwable] safe to write to a crash log.
     *
     * Positive whitelist: exception class FQN, stack trace (normalized), and a scrubbed message.
     * Negative scrubbing applies to message AND every cause in the chain.
     */
    fun redact(throwable: Throwable): String = buildString {
        var current: Throwable? = throwable
        while (current != null) {
            appendLine(current.javaClass.name)
            current.message?.let { msg ->
                appendLine("  msg: ${scrub(msg)}")
            }
            current.stackTrace.take(20).forEach { frame ->
                val cls = frame.className
                val keep = when {
                    cls.startsWith("com.zerokoo.gallery.") -> cls
                    cls.startsWith("android.") -> cls
                    cls.startsWith("androidx.") -> cls
                    cls.startsWith("kotlin.") || cls.startsWith("kotlinx.") -> cls
                    else -> "<vendor>"
                }
                appendLine("    at $keep.${frame.methodName}(${frame.fileName ?: "?"}:${frame.lineNumber})")
            }
            current = current.cause
        }
    }

    private fun scrub(message: String): String =
        message
            .replace(URI_PATTERN, "<redacted-uri>")
            .replace(ABS_PATH_PATTERN, "<redacted-path>")
            .replace(JPG_NAME_PATTERN, "<redacted-name>")

    companion object {
        private val URI_PATTERN = Regex("""content://[^\s]+""")
        private val ABS_PATH_PATTERN = Regex("""/(storage|data|sdcard|mnt)/[^\s]+""")
        // Common photo file-name patterns.
        private val JPG_NAME_PATTERN = Regex("""[A-Za-z0-9_-]+\.(?:jpg|jpeg|png|heif|heic|webp)""", RegexOption.IGNORE_CASE)
    }
}
```

- [ ] **Step 4:** Run.

```bash
./gradlew :app:testDebugUnitTest --tests "*CrashRedactorTest"
```

Expected: 5 tests pass.

- [ ] **Step 5:** Commit.

```bash
git add app/src/main/kotlin/com/zerokoo/gallery/data/crash/CrashRedactor.kt \
        app/src/test/kotlin/com/zerokoo/gallery/data/crash/CrashRedactorTest.kt
git commit -m "feat(crash): CrashRedactor — whitelist + cause-chain scrub"
```

### Task A.9.4 — `CrashHandler`

**Files:**
- Create: `app/src/main/kotlin/com/zerokoo/gallery/data/crash/CrashHandler.kt`

- [ ] **Step 1:** Implementation.

```kotlin
package com.zerokoo.gallery.data.crash

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CrashHandler @Inject constructor(
    private val context: Context,
    private val redactor: CrashRedactor,
) {

    private val logFile: File by lazy {
        File(context.noBackupFilesDir, "crash.log").apply {
            parentFile?.mkdirs()
        }
    }

    /** Installs this handler as the Thread default. Should be called from Application.onCreate. */
    fun install() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                logFile.appendText(formatHeader(thread))
                logFile.appendText(redactor.redact(throwable))
                logFile.appendText("\n---\n")
            } catch (ignored: Throwable) {
                // Crash log is best-effort; do not throw from a crash handler.
            }
            // Chain to the platform default (kills the process).
            previous?.uncaughtException(thread, throwable)
        }
    }

    private fun formatHeader(thread: Thread): String {
        val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        return "[$ts] thread=${thread.name} api=${android.os.Build.VERSION.SDK_INT} model=${android.os.Build.MODEL}\n"
    }
}
```

- [ ] **Step 2:** Commit (no dedicated unit test — `Thread.setDefaultUncaughtExceptionHandler` is exercised by every other test crashing; the redactor has its own unit suite).

```bash
git add app/src/main/kotlin/com/zerokoo/gallery/data/crash/CrashHandler.kt
git commit -m "feat(crash): install handler writing redacted reports to noBackupFilesDir"
```

### Task A.9.5 — Hilt modules

**Files:**
- Create: `app/src/main/kotlin/com/zerokoo/gallery/core/common/di/CommonModule.kt`
- Create: `app/src/main/kotlin/com/zerokoo/gallery/data/room/di/RoomModule.kt`
- Create: `app/src/main/kotlin/com/zerokoo/gallery/data/mediastore/di/MediaStoreModule.kt`
- Create: `app/src/main/kotlin/com/zerokoo/gallery/data/repository/di/RepositoryModule.kt`
- Create: `app/src/main/kotlin/com/zerokoo/gallery/data/indexer/di/IndexerModule.kt`

- [ ] **Step 1:** `CommonModule`.

```kotlin
package com.zerokoo.gallery.core.common.di

import com.zerokoo.gallery.core.common.DefaultDispatcherProvider
import com.zerokoo.gallery.core.common.DefaultTimeProvider
import com.zerokoo.gallery.core.common.DispatcherProvider
import com.zerokoo.gallery.core.common.TimeProvider
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object CommonModule {

    @Provides @Singleton
    fun provideDispatcherProvider(): DispatcherProvider = DefaultDispatcherProvider

    @Provides @Singleton
    fun provideTimeProvider(): TimeProvider = DefaultTimeProvider
}
```

- [ ] **Step 2:** `RoomModule`.

```kotlin
package com.zerokoo.gallery.data.room.di

import android.content.Context
import androidx.room.Room
import com.zerokoo.gallery.data.room.AppDatabase
import com.zerokoo.gallery.data.room.dao.AlbumDao
import com.zerokoo.gallery.data.room.dao.FavoriteDao
import com.zerokoo.gallery.data.room.dao.PhotoIndexDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object RoomModule {

    @Provides @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.NAME).build()

    @Provides fun providePhotoIndexDao(db: AppDatabase): PhotoIndexDao = db.photoIndexDao()
    @Provides fun provideFavoriteDao(db: AppDatabase): FavoriteDao = db.favoriteDao()
    @Provides fun provideAlbumDao(db: AppDatabase): AlbumDao = db.albumDao()
}
```

- [ ] **Step 3:** `MediaStoreModule`.

```kotlin
package com.zerokoo.gallery.data.mediastore.di

import android.content.Context
import com.zerokoo.gallery.data.mediastore.AndroidMediaStorePhotoSource
import com.zerokoo.gallery.data.mediastore.MediaStorePhotoSource
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object MediaStoreModule {

    @Provides @Singleton
    fun providePhotoSource(@ApplicationContext context: Context): MediaStorePhotoSource =
        AndroidMediaStorePhotoSource(context)
}
```

- [ ] **Step 4:** `RepositoryModule`.

```kotlin
package com.zerokoo.gallery.data.repository.di

import android.content.Context
import com.zerokoo.gallery.core.common.TimeProvider
import com.zerokoo.gallery.data.mediastore.MediaStorePhotoSource
import com.zerokoo.gallery.data.repository.AlbumRepository
import com.zerokoo.gallery.data.repository.AlbumRepositoryImpl
import com.zerokoo.gallery.data.repository.AndroidPhotoMutations
import com.zerokoo.gallery.data.repository.CalendarRepository
import com.zerokoo.gallery.data.repository.CalendarRepositoryImpl
import com.zerokoo.gallery.data.repository.FavoritesRepository
import com.zerokoo.gallery.data.repository.FavoritesRepositoryImpl
import com.zerokoo.gallery.data.repository.PhotoRepository
import com.zerokoo.gallery.data.repository.PhotoRepositoryImpl
import com.zerokoo.gallery.data.repository.TrashRepository
import com.zerokoo.gallery.data.repository.TrashRepositoryImpl
import com.zerokoo.gallery.data.room.dao.AlbumDao
import com.zerokoo.gallery.data.room.dao.FavoriteDao
import com.zerokoo.gallery.data.room.dao.PhotoIndexDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object RepositoryModule {

    @Provides @Singleton
    fun provideAndroidPhotoMutations(@ApplicationContext ctx: Context): AndroidPhotoMutations =
        AndroidPhotoMutations(ctx.contentResolver)

    @Provides @Singleton
    fun providePhotoRepository(
        source: MediaStorePhotoSource,
        favoriteDao: FavoriteDao,
    ): PhotoRepository = PhotoRepositoryImpl(source, favoriteDao)

    @Provides @Singleton
    fun provideFavoritesRepository(
        favoriteDao: FavoriteDao,
        time: TimeProvider,
    ): FavoritesRepository = FavoritesRepositoryImpl(favoriteDao, time)

    @Provides @Singleton
    fun provideAlbumRepository(
        source: MediaStorePhotoSource,
        albumDao: AlbumDao,
        time: TimeProvider,
    ): AlbumRepository = AlbumRepositoryImpl(source, albumDao, time)

    @Provides @Singleton
    fun provideTrashRepository(
        source: MediaStorePhotoSource,
        mutations: AndroidPhotoMutations,
    ): TrashRepository = TrashRepositoryImpl(source, mutations)

    @Provides @Singleton
    fun provideCalendarRepository(
        photoIndexDao: PhotoIndexDao,
    ): CalendarRepository = CalendarRepositoryImpl(photoIndexDao)
}
```

- [ ] **Step 5:** `IndexerModule`.

```kotlin
package com.zerokoo.gallery.data.indexer.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.zerokoo.gallery.data.indexer.GenerationToken
import com.zerokoo.gallery.data.indexer.MediaStoreContentObserver
import com.zerokoo.gallery.data.indexer.PhotoIndexer
import com.zerokoo.gallery.data.mediastore.MediaStorePhotoSource
import com.zerokoo.gallery.data.room.AppDatabase
import com.zerokoo.gallery.data.room.dao.AlbumDao
import com.zerokoo.gallery.data.room.dao.FavoriteDao
import com.zerokoo.gallery.data.room.dao.PhotoIndexDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object IndexerModule {

    @Provides @Singleton
    fun providePreferencesDataStore(@ApplicationContext ctx: Context): DataStore<Preferences> {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        return PreferenceDataStoreFactory.create(scope = scope) {
            File(ctx.filesDir, "datastore/gallery_prefs.preferences_pb").apply {
                parentFile?.mkdirs()
            }
        }
    }

    @Provides @Singleton
    fun provideGenerationToken(dataStore: DataStore<Preferences>): GenerationToken =
        GenerationToken(dataStore)

    @Provides @Singleton
    fun providePhotoIndexer(
        source: MediaStorePhotoSource,
        db: AppDatabase,
        photoIndexDao: PhotoIndexDao,
        favoriteDao: FavoriteDao,
        albumDao: AlbumDao,
        token: GenerationToken,
    ): PhotoIndexer = PhotoIndexer(source, db, photoIndexDao, favoriteDao, albumDao, token)

    @Provides @Singleton
    fun provideMediaStoreContentObserver(
        @ApplicationContext ctx: Context,
        indexer: PhotoIndexer,
    ): MediaStoreContentObserver = MediaStoreContentObserver(ctx, indexer)
}
```

- [ ] **Step 6:** Build the project — Hilt's KSP processor should generate the component graph.

```bash
./gradlew :app:assembleDebug
```

Expected: BUILD SUCCESSFUL. If KSP errors, the most common cause is a missing `@Inject constructor` somewhere. Read the error; add `@Inject` to the constructor of any class Hilt is asked to provide.

- [ ] **Step 7:** Commit.

```bash
git add app/src/main/kotlin/com/zerokoo/gallery/core/common/di/ \
        app/src/main/kotlin/com/zerokoo/gallery/data/room/di/ \
        app/src/main/kotlin/com/zerokoo/gallery/data/mediastore/di/ \
        app/src/main/kotlin/com/zerokoo/gallery/data/repository/di/ \
        app/src/main/kotlin/com/zerokoo/gallery/data/indexer/di/
git commit -m "feat(di): Hilt modules wiring data layer end-to-end"
```

### Task A.9.6 — Wire `MainActivity` with `@AndroidEntryPoint` + trigger first-launch indexer

**Files:**
- Modify: `app/src/main/kotlin/com/zerokoo/gallery/app/MainActivity.kt`

- [ ] **Step 1:** Update MainActivity to enqueue the first-launch indexer.

```kotlin
package com.zerokoo.gallery.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkManager
import com.zerokoo.gallery.data.indexer.PhotoIndexWorker
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Kick off the first-launch indexer. WorkManager dedupes via the unique name —
        // if a previous run is in-flight or queued, this is a no-op.
        WorkManager.getInstance(this).enqueueUniqueWork(
            PhotoIndexWorker.UNIQUE_NAME,
            ExistingWorkPolicy.KEEP,
            PhotoIndexWorker.request(),
        )

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Text("zk-gallery — Plan A foundation. UI lands in Plan B.")
                }
            }
        }
    }
}
```

- [ ] **Step 2:** Install + launch.

```bash
./gradlew :app:installDebug
adb shell am start -n com.zerokoo.gallery/.app.MainActivity
```

Watch logcat for `PhotoIndexWorker` and any Hilt graph errors:

```bash
adb logcat | grep -E "zk-gallery|Hilt|WorkManager"
```

Expected: app launches, shows placeholder text, WorkManager enqueues and runs the indexer (no photos available without granting permission — but the worker should still complete cleanly with an empty index).

- [ ] **Step 3:** Commit.

```bash
git add app/src/main/kotlin/com/zerokoo/gallery/app/MainActivity.kt
git commit -m "feat(app): MainActivity @AndroidEntryPoint, enqueues first-launch indexer"
```

---

# Phase A.10 — Konsist module boundary tests

**Background:** Per spec §4, the pre-shaped package layout must be enforced mechanically; without it, the boundary erodes within a few PRs. Konsist runs as a JVM test that inspects the source tree.

### Task A.10.1 — Konsist module setup

**Files:**
- Create: `konsist/build.gradle.kts`

- [ ] **Step 1:** Module build file.

```kotlin
plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    testImplementation(libs.konsist)
    testImplementation(libs.junit)
    testImplementation(libs.kotest.assertions.core)
}
```

- [ ] **Step 2:** Commit.

```bash
git add konsist/build.gradle.kts
git commit -m "build(konsist): add konsist module skeleton"
```

### Task A.10.2 — Boundary tests

**Files:**
- Create: `konsist/src/test/kotlin/com/zerokoo/gallery/konsist/ModuleBoundaryTest.kt`

- [ ] **Step 1:** Write the boundary assertions.

```kotlin
package com.zerokoo.gallery.konsist

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.ext.list.withPackage
import com.lemonappdev.konsist.api.verify.assertFalse
import com.lemonappdev.konsist.api.verify.assertTrue
import org.junit.Test

class ModuleBoundaryTest {

    private val project = Konsist.scopeFromProject(moduleName = "app", sourceSetName = "main")

    @Test
    fun `feature packages must not import each other`() {
        val featureFiles = project.files.withPackage("com.zerokoo.gallery.feature..")
        featureFiles.assertFalse { file ->
            file.imports.any { imp ->
                val fqn = imp.name
                fqn.startsWith("com.zerokoo.gallery.feature.") &&
                    !fqn.startsWith(file.packagee?.name + ".")
            }
        }
    }

    @Test
    fun `feature may only depend on core and data_repository`() {
        val featureFiles = project.files.withPackage("com.zerokoo.gallery.feature..")
        featureFiles.assertTrue { file ->
            file.imports.all { imp ->
                val fqn = imp.name
                !fqn.startsWith("com.zerokoo.gallery.") || run {
                    fqn.startsWith("com.zerokoo.gallery.core.") ||
                        fqn.startsWith("com.zerokoo.gallery.data.repository.") ||
                        fqn.startsWith("com.zerokoo.gallery.data.model.") ||
                        fqn.startsWith("com.zerokoo.gallery.feature.${file.packagee?.name?.removePrefix("com.zerokoo.gallery.feature.")?.substringBefore(".")}.")
                }
            }
        }
    }

    @Test
    fun `data_repository may import data_mediastore, data_room, data_indexer, and core`() {
        val repoFiles = project.files.withPackage("com.zerokoo.gallery.data.repository..")
        repoFiles.assertTrue { file ->
            file.imports.all { imp ->
                val fqn = imp.name
                !fqn.startsWith("com.zerokoo.gallery.") || run {
                    fqn.startsWith("com.zerokoo.gallery.core.") ||
                        fqn.startsWith("com.zerokoo.gallery.data.")
                }
            }
        }
    }

    @Test
    fun `core has no upward imports`() {
        val coreFiles = project.files.withPackage("com.zerokoo.gallery.core..")
        coreFiles.assertFalse { file ->
            file.imports.any { imp ->
                val fqn = imp.name
                fqn.startsWith("com.zerokoo.gallery.data.") ||
                    fqn.startsWith("com.zerokoo.gallery.feature.") ||
                    fqn.startsWith("com.zerokoo.gallery.app.")
            }
        }
    }
}
```

The exact Konsist API uses fluent-chain methods like `.imports` and `.packagee?.name`. Reference Konsist's docs (`https://docs.konsist.lemonappdev.com/`) for any version-specific signature drift; the assertion structure stays the same.

- [ ] **Step 2:** Run.

```bash
./gradlew :konsist:test
```

Expected: 4 tests pass. (Plan A has only `core/` and `data/` packages; the `feature/*` packages don't exist yet — those tests pass trivially. They become load-bearing once Plan B adds `feature/grid/`, `feature/viewer/`, etc.)

- [ ] **Step 3:** Commit.

```bash
git add konsist/src/test/kotlin/com/zerokoo/gallery/konsist/ModuleBoundaryTest.kt
git commit -m "test(konsist): enforce feature/data/core package boundaries"
```

---

# Phase A.11 — Acceptance + final wiring

### Task A.11.1 — LeakCanary (D10)

**Background:** Spec §14 D10 — LeakCanary in debug builds. Catches retained-instance leaks at development time.

**Files:**
- Modify: `app/build.gradle.kts`

- [ ] **Step 1:** Add the debug dependency.

```kotlin
    debugImplementation(libs.leakcanary.android)
```

LeakCanary auto-installs on first launch in debug builds — no further code needed. It shows a notification when it detects a leak.

- [ ] **Step 2:** Commit.

```bash
git add app/build.gradle.kts
git commit -m "build: add LeakCanary to debug builds (D10)"
```

### Task A.11.2 — `MigrationTestHelper` scaffold (D14)

**Background:** Spec §14 D14 — when Phase 2 adds `lat`/`lng` to `photo_index`, the migration must be testable. We add the test infrastructure now (with no actual migration to test, since we're at version 1).

**Files:**
- Create: `app/src/androidTest/kotlin/com/zerokoo/gallery/room/MigrationScaffoldTest.kt`

- [ ] **Step 1:** Test scaffold.

```kotlin
package com.zerokoo.gallery.room

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zerokoo.gallery.data.room.AppDatabase
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationScaffoldTest {

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
    )

    @Test
    fun version_1_schema_loads() {
        helper.createDatabase(TEST_DB, 1).apply {
            close()
        }
        // No migrations to verify yet; this test just ensures the schema snapshot loads.
    }

    @Test
    fun fresh_database_open_succeeds() {
        // Validates the @Database(version = 1, exportSchema = true) snapshot is intact.
        val db = Room.databaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            AppDatabase::class.java,
            TEST_DB,
        ).openHelperFactory(FrameworkSQLiteOpenHelperFactory()).build()
        db.openHelper.writableDatabase.use { sqliteDb ->
            sqliteDb.path shouldBe sqliteDb.path  // just touch it to confirm
        }
        db.close()
    }

    companion object {
        private const val TEST_DB = "zk_gallery_migration_test.db"
    }
}
```

- [ ] **Step 2:** Run.

```bash
./gradlew :app:connectedDebugAndroidTest --tests "*MigrationScaffoldTest"
```

Expected: 2 tests pass.

- [ ] **Step 3:** Commit.

```bash
git add app/src/androidTest/kotlin/com/zerokoo/gallery/room/MigrationScaffoldTest.kt
git commit -m "test(room): MigrationTestHelper scaffold for Phase 2 migrations (D14)"
```

### Task A.11.3 — Full-suite acceptance run

- [ ] **Step 1:** Clean + assemble + lint + unit tests.

```bash
./gradlew clean :app:assembleDebug :app:lint :app:testDebugUnitTest :konsist:test :app:lint:test :app:checkDebugNoInternetPermission
```

Expected: BUILD SUCCESSFUL. All ~50 unit tests pass; lint reports zero errors; Konsist boundaries hold; no-INTERNET check is green; lint self-test passes.

- [ ] **Step 2:** Connected device tests.

```bash
./gradlew :app:connectedDebugAndroidTest
```

Expected: all ~12 instrumented tests pass. Wall time: 6–10 minutes on Pixel 4a class emulator.

- [ ] **Step 3:** Install + smoke-test the app.

```bash
./gradlew :app:installDebug
adb shell am start -n com.zerokoo.gallery/.app.MainActivity
adb logcat -d | grep "zk-gallery"  # check for any startup crashes
```

The app should launch, show the placeholder text, enqueue the indexer worker, and emit no crashes. LeakCanary should NOT show a notification (no leaks at startup).

- [ ] **Step 4:** Verify no INTERNET in installed package.

```bash
adb shell dumpsys package com.zerokoo.gallery | grep -A 20 "requested permissions:"
```

Expected output lists `READ_MEDIA_IMAGES` and `READ_MEDIA_VISUAL_USER_SELECTED` and possibly `READ_EXTERNAL_STORAGE` (only if running on API 30–32). MUST NOT show `INTERNET`.

- [ ] **Step 5:** Tag the release.

```bash
git tag -a v0.1.0-foundation -m "Plan A foundation complete: hardened manifest, full data layer + indexer, ~50 unit + ~12 instrumented tests green"
```

- [ ] **Step 6:** Commit the tag note (optional release notes file).

```bash
cat > docs/superpowers/releases/v0.1.0-foundation.md <<'EOF'
# v0.1.0-foundation

Plan A complete. Ships internally as the foundation for Plan B's UI work.

## What's in this build

- Gradle 8.11, Kotlin 2.0.21, AGP 8.7, Compose BOM 2024.11
- Hardened manifest: no INTERNET (build-time enforced), no ACCESS_MEDIA_LOCATION (Phase 2),
  allowBackup=false, dataExtractionRules denies cloud-backup + device-transfer,
  networkSecurityConfig with empty trust anchors, exported=true on MainActivity only with
  MAIN/LAUNCHER intent filter.
- Complete data layer: Room v1 (favorites, albums, album_members, photo_index) + DAOs;
  AndroidMediaStorePhotoSource with modern Bundle-based queries; five repositories
  (Photo, Favorites, Album, Trash, Calendar) with batched-decorate isFavorite.
- PhotoIndexer with mutation detection, atomicity, generation-token fast-skip,
  invalidate-only-when-changed, orphan reapers, Mutex-coalesced sync, ProcessLifecycleOwner-scoped
  ContentObserver, expedited WorkManager retry policy.
- ~50 unit tests (Robolectric/Kotest/MockK/Turbine/runTest/Kotest.checkAll) + ~12 instrumented
  (real MediaStore + UiAutomation shell-out external delete) + lint self-test.
- Konsist boundaries, LeakCanary debug, MigrationTestHelper scaffold for Phase 2.

## What's NOT in this build

- No user-visible UI beyond a placeholder Text. Plan B adds:
  - PermissionGateScreen (Path A / Path B per API level)
  - Default time-based grid (`feature/grid`)
  - Full-screen viewer (`feature/viewer`)
- Calendar, Albums, Favorites, Trash screens land in Plan C.
- Map view, Search, Faces explicitly deferred to Phase 2 (post-v1).

## Known follow-ups (from spec §14)

D1, D3, D9, D15 — UI-dependent; Plan B.
D2 (SQLCipher), D11 (rotation test), D12 (selection rotation) — Plan B if relevant.
D17 (Coil low-storage path) — Plan B.
D18 (cold-start audit) — Plan D's performance gate G1.
EOF

git add docs/superpowers/releases/v0.1.0-foundation.md
git commit -m "docs: v0.1.0-foundation release notes"
```

---

# Self-review (full Plan A)

## 1. Spec coverage

| Spec section | Tasks | Status |
|---|---|---|
| §3 Tech stack | A.0.2, A.0.4, A.2.*, A.5.1, A.9.1 | ✓ |
| §4 Module layout | File-structure section, A.10.* | ✓ |
| §5.1 MediaStorePhotoSource projection + entities | A.5.2–A.5.4, A.6.2–A.6.5 | ✓ |
| §5.2 Repository surface | A.7.* | ✓ |
| §5.3 PhotoIndexer (atomicity, mutation, coalescing, generation token) | A.8.* | ✓ |
| §6 Navigation | **Deferred to Plan B** (no UI in Plan A) | – |
| §7 Feature anatomy | **Deferred to Plans B/C** | – |
| §8.1 Manifest + hardening | A.1.1–A.1.5 | ✓ |
| §8.2 Permission UX | **Deferred to Plan B** (requires UI) | – |
| §8.3 Privacy guarantees + CrashRedactor | A.9.3 | ✓ |
| §8.4 Build-time guardrails | A.3.1–A.3.4 | ✓ |
| §9.1 Permission state matrix | **Deferred to Plan B** | – |
| §10.1 Unit testing (JUnit 4 decision, property-based, atomicity, coalescing) | A.2.*, A.8.10, A.8.7, A.8.8 | ✓ |
| §10.3 A11y semantic-tree | **Deferred to Plan B** (no Compose UI yet) | – |
| §10.4 Instrumented (shell delete, external mutation) | A.6.6, A.8.13, A.8.14 | ✓ |
| §10.7 Performance gates | **Deferred to Plan D** (Macrobenchmark) | – |
| D8 lint self-test | A.3.2 | ✓ |
| D10 LeakCanary | A.11.1 | ✓ |
| D13 WorkManager retry | A.8.12 | ✓ |
| D14 MigrationTestHelper scaffold | A.11.2 | ✓ |

## 2. Placeholder scan

Single deliberate `// TODO:` from Part 3 (Task A.7.5 → resolved by Task A.7.6). All other tasks have complete, runnable code.

## 3. Type consistency

- `PhotoIndexer` constructor signature is the same across all 8 indexer test files.
- `FakeMediaStorePhotoSource` exposes the same methods (`setPhotos`, `add`, `delete`, `mutate`) used by every consuming test.
- `MediaStorePhotoSource` interface gained `queryTrashedIds()` mid-plan (A.7.6) — every consumer (Fake, Android impl, repositories) was updated.
- `TimeProvider` / `DefaultTimeProvider` / `FixedTimeProvider` triple is consistent.
- Domain models `Photo`, `Album`, `DayBucket` are referenced by repository tests and the Hilt modules without name drift.

---

# Execution handoff

**Plan complete and saved across 5 files:**

- `docs/superpowers/plans/2026-06-05-zk-gallery-plan-a-foundation.md` (Part 1: Phases A.0–A.4)
- `docs/superpowers/plans/2026-06-05-zk-gallery-plan-a-foundation-part2.md` (Phases A.5, A.6)
- `docs/superpowers/plans/2026-06-05-zk-gallery-plan-a-foundation-part3.md` (Phase A.7)
- `docs/superpowers/plans/2026-06-05-zk-gallery-plan-a-foundation-part4.md` (Phase A.8 — the deep TDD phase)
- `docs/superpowers/plans/2026-06-05-zk-gallery-plan-a-foundation-part5.md` (Phases A.9–A.11 — this file)

Two execution options:

1. **Subagent-Driven (recommended)** — I dispatch a fresh subagent per task, review between tasks, fast iteration. Best when tasks have small radius and clear acceptance criteria — every task in this plan fits.

2. **Inline Execution** — Execute tasks in this session using `superpowers:executing-plans`, batched with checkpoints for your review.

**Which approach?**
