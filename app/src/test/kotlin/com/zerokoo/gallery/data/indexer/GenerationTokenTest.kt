package com.zerokoo.gallery.data.indexer

import android.os.Build
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.UPSIDE_DOWN_CAKE])
class GenerationTokenTest {
    private val tmpFile =
        java.io.File
            .createTempFile("gen", ".preferences_pb")
            .apply { deleteOnExit() }
    private val testScope = TestScope(UnconfinedTestDispatcher())
    private val dataStore = PreferenceDataStoreFactory.create(scope = testScope) { tmpFile }
    private val token = GenerationToken(dataStore)

    @Test fun `last is null before first set`() =
        runTest {
            token.last() shouldBe null
        }

    @Test fun `set then last returns the persisted value`() =
        runTest {
            token.set("42")
            token.last() shouldBe "42"
        }

    @Test fun `overwriting set replaces the value`() =
        runTest {
            token.set("42")
            token.set("100")
            token.last() shouldBe "100"
        }

    @Test fun `setting null clears the value`() =
        runTest {
            token.set("42")
            token.set(null)
            token.last() shouldBe null
        }

    @Test fun `예전 규칙으로 담은 색인의 판은 쓰지 않는다`() =
        runTest {
            dataStore.edit { it[stringPreferencesKey("last_synced_token")] = "42" }
            token.last() shouldBe null
        }
}
