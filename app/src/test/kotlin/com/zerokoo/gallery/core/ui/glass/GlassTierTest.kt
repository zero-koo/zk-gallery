package com.zerokoo.gallery.core.ui.glass

import android.content.ContentResolver
import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.CompositionLocalProvider
import androidx.test.core.app.ApplicationProvider
import com.zerokoo.gallery.support.screenRule
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class GlassTierTest {
    @get:Rule
    val compose = screenRule()

    private val settings: ContentResolver = ApplicationProvider.getApplicationContext<Context>().contentResolver

    private fun tier(): GlassTier {
        lateinit var tier: GlassTier
        compose.setContent { tier = currentGlassTier() }
        compose.waitForIdle()
        return tier
    }

    @Test
    @Config(sdk = [30])
    fun `android 11 gets a plain panel`() {
        tier() shouldBe GlassTier.Translucent
    }

    @Test
    @Config(sdk = [33])
    fun `android 13 bends the photo`() {
        tier() shouldBe GlassTier.Refracting
    }

    @Test fun `android 12 only blurs`() {
        listOf(31, 32).map(::bestGlassTier) shouldBe listOf(GlassTier.Blurred, GlassTier.Blurred)
    }

    @Test
    @Config(sdk = [30])
    fun `a chosen tier is lowered to what the device can draw`() {
        lateinit var tier: GlassTier
        compose.setContent { CompositionLocalProvider(LocalGlassTier provides GlassTier.Refracting) { tier = currentGlassTier() } }
        compose.waitForIdle()
        tier shouldBe GlassTier.Translucent
    }

    @Test
    @Config(sdk = [34])
    fun `high contrast text makes the glass solid`() {
        Settings.Secure.putInt(settings, "high_text_contrast_enabled", 1)
        tier() shouldBe GlassTier.Solid
    }

    @Test
    @Config(sdk = [36])
    fun `reduced blur makes the glass solid`() {
        Settings.Global.putInt(settings, "disable_window_blurs", 1)
        tier() shouldBe GlassTier.Solid
    }

    @Test
    @Config(sdk = [36])
    fun `reduced transparency makes the glass solid`() {
        Settings.Global.putInt(settings, "accessibility_reduce_transparency", 1)
        tier() shouldBe GlassTier.Solid
    }
}
