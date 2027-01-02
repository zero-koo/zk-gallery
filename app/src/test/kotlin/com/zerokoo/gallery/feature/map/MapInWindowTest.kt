package com.zerokoo.gallery.feature.map

import android.content.Context
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** 지도를 유리에 비춰도 되는지를 지도 안의 부품으로 가린다. */
@RunWith(RobolectricTestRunner::class)
class MapInWindowTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun mapWith(part: View): FrameLayout {
        val inner = FrameLayout(context).apply { addView(part) }
        return FrameLayout(context).apply { addView(inner) }
    }

    @Test fun `a map on a texture is drawn in the window`() {
        mapWith(TextureView(context)).drawsInWindow() shouldBe true
    }

    @Test fun `a map on a surface is not`() {
        mapWith(SurfaceView(context)).drawsInWindow() shouldBe false
    }

    @Test fun `a map without either is not`() {
        mapWith(View(context)).drawsInWindow() shouldBe false
    }
}
