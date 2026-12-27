package com.zerokoo.gallery.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.core.ui.glass.rememberBackdrop
import com.zerokoo.gallery.support.screenRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ActionBarTest {
    @get:Rule
    val compose = screenRule()

    /** 접고 펼 때 창이 새 크기를 받기 전에 너비 0 으로 한 번 놓인다. */
    @Test
    fun `the buttons survive a moment without any width`() {
        var width by mutableStateOf(0.dp)
        compose.setContent {
            GalleryTheme {
                Box(Modifier.width(width)) {
                    PhotoActionBar(
                        backdrop = rememberBackdrop(),
                        isFavorite = false,
                        onShare = {},
                        onSetFavorite = {},
                        onAddToAlbum = {},
                        onEditTags = {},
                        onTrash = {},
                    )
                }
            }
        }
        compose.waitForIdle()

        width = 320.dp

        compose.onNodeWithContentDescription("Add to album").assertIsDisplayed()
    }
}
