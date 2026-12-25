package com.zerokoo.gallery.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import com.zerokoo.gallery.core.common.ScreenWidth
import com.zerokoo.gallery.data.model.Densities
import com.zerokoo.gallery.data.model.Density
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.job
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

class GridSettingsRepositoryImplTest {
    @get:Rule val folder = TemporaryFolder()

    /** 앱을 한 번 켰다 끄는 것과 같다. */
    private suspend fun <T> oneRun(use: suspend (GridSettingsRepository) -> T): T {
        val scope = CoroutineScope(Dispatchers.IO + Job())
        val store = PreferenceDataStoreFactory.create(scope = scope) { folder.root.resolve("prefs.preferences_pb") }
        return use(GridSettingsRepositoryImpl(store)).also { scope.coroutineContext.job.cancelAndJoin() }
    }

    @Test fun `좁은 화면과 넓은 화면의 열 수를 따로 기억하고, 다음에 켜도 남는다`() =
        runTest {
            oneRun { it.densities.first() } shouldBe Densities(narrow = Density.Three, wide = Density.Six)
            oneRun { it.setDensity(ScreenWidth.Narrow, Density.Four) }
            oneRun { it.densities.first() } shouldBe Densities(narrow = Density.Four, wide = Density.Six)
            oneRun { it.setDensity(ScreenWidth.Wide, Density.Eight) }
            oneRun { it.densities.first() } shouldBe Densities(narrow = Density.Four, wide = Density.Eight)
        }

    @Test fun `열 수를 하나만 기억하던 때에 고른 것은 그 너비에서 새로 고를 때까지 남는다`() =
        runTest {
            val scope = CoroutineScope(Dispatchers.IO + Job())
            PreferenceDataStoreFactory
                .create(scope = scope) { folder.root.resolve("prefs.preferences_pb") }
                .edit { it[intPreferencesKey("grid_columns")] = 2 }
            scope.coroutineContext.job.cancelAndJoin()

            oneRun { it.densities.first() } shouldBe Densities(narrow = Density.Two, wide = Density.Two)
            oneRun { it.setDensity(ScreenWidth.Wide, Density.Eight) }
            oneRun { it.densities.first() } shouldBe Densities(narrow = Density.Two, wide = Density.Eight)
        }

    @Test fun `저장한 것이 깨져 있으면 처음 열 수다`() =
        runTest {
            folder.root.resolve("prefs.preferences_pb").writeText("깨진 파일")
            oneRun { it.densities.first() } shouldBe Densities()
        }

    @Test fun `저장하지 못해도 고른 열 수는 앱이 떠 있는 동안 남는다`() =
        runTest {
            val full =
                object : DataStore<Preferences> {
                    override val data = flowOf(emptyPreferences())

                    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
                        throw IOException("ENOSPC")
                }
            val settings = GridSettingsRepositoryImpl(full)
            settings.setDensity(ScreenWidth.Narrow, Density.Six)
            settings.setDensity(ScreenWidth.Wide, Density.Eight)
            // 다른 메뉴에 갔다 오면 다시 읽는다.
            repeat(2) { settings.densities.first() shouldBe Densities(narrow = Density.Six, wide = Density.Eight) }
        }
}
