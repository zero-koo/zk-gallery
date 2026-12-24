package com.zerokoo.gallery.app

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.zerokoo.gallery.R
import java.time.LocalDate

/** 받지 않은 화면은 제목만 있는 앱. */
@Composable
fun PlaceholderApp(
    day: @Composable (onBack: () -> Unit) -> Unit = { onBack -> TextButton(onBack) { Text("the day") } },
    calendar: @Composable (onOpenDay: (LocalDate?) -> Unit) -> Unit = { onOpenDay ->
        PlaceholderScreen(R.string.calendar)
        TextButton({ onOpenDay(LocalDate.of(2026, 1, 14)) }) { Text("open 2026-01-14") }
    },
    favorites: @Composable (onBack: () -> Unit) -> Unit = { onBack -> PlaceholderScreen(R.string.favorites, onBack) },
    trash: @Composable (onBack: () -> Unit) -> Unit = { onBack -> PlaceholderScreen(R.string.trash, onBack) },
    photos: @Composable () -> Unit = { PlaceholderScreen(R.string.photos) },
) = GalleryApp(
    photos = { _, _ -> photos() },
    calendar = calendar,
    day = { _, _, onBack -> day(onBack) },
    favorites = { _, _, onBack -> favorites(onBack) },
    trash = trash,
    viewer = { _, _ -> },
)
