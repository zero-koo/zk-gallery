package com.zerokoo.gallery.app

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.core.ui.GiveMenuRoom
import com.zerokoo.gallery.core.ui.MenuRoom
import com.zerokoo.gallery.data.model.PlaceKey
import com.zerokoo.gallery.support.screenRule
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MenuRoomTest {
    @get:Rule
    val compose = screenRule()

    private var room by mutableStateOf(MenuRoom.Full)

    private val menu get() = compose.onNode(hasText("Map") and isSelectable())

    @Before
    fun openMap() {
        compose.setContent {
            GalleryTheme {
                PlaceholderApp(
                    map = { links ->
                        GiveMenuRoom(room)
                        Column { TextButton({ links.onOpenPlace(PlaceKey(3L, 12)) }) { Text("open the place") } }
                    },
                )
            }
        }
        menu.performClick()
    }

    @Test
    fun `the room a screen gives up holds only while that screen is shown`() {
        room = MenuRoom.None
        menu.assertDoesNotExist()

        compose.onNodeWithText("open the place").performClick()
        menu.assertExists()

        compose.onNodeWithText("the place").performClick()
        menu.assertDoesNotExist()
    }

    @Test
    fun `an open more panel closes when the menu gives up its place`() {
        compose.onNode(hasContentDescription("More") and isSelectable()).performClick()
        compose.onNodeWithText("Trash").assertExists()

        room = MenuRoom.None
        compose.onNodeWithText("open the place").assertExists()

        room = MenuRoom.Full
        menu.assertExists()
        compose.onNodeWithText("Trash").assertDoesNotExist()
    }
}
