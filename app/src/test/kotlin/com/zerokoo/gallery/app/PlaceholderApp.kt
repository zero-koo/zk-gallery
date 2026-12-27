package com.zerokoo.gallery.app

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.zerokoo.gallery.R
import com.zerokoo.gallery.data.model.AdFree
import com.zerokoo.gallery.data.model.AlbumKey
import com.zerokoo.gallery.data.model.AlbumKind
import com.zerokoo.gallery.data.model.PlaceKey
import com.zerokoo.gallery.data.model.Tag
import com.zerokoo.gallery.feature.grid.AlbumLinks
import com.zerokoo.gallery.feature.map.MapLinks
import com.zerokoo.gallery.feature.settings.SettingsPage
import com.zerokoo.gallery.support.FakeAd
import java.time.LocalDate

/** 받지 않은 화면은 제목만 있는 앱. */
@Composable
fun PlaceholderApp(
    day: @Composable (onBack: () -> Unit) -> Unit = { onBack -> TextButton(onBack) { Text("the day") } },
    calendar: @Composable (onOpenDay: (LocalDate?) -> Unit) -> Unit = { onOpenDay ->
        PlaceholderScreen(R.string.calendar)
        TextButton({ onOpenDay(LocalDate.of(2026, 1, 14)) }) { Text("open 2026-01-14") }
    },
    map: @Composable (MapLinks) -> Unit = { links ->
        PlaceholderScreen(R.string.map)
        TextButton({ links.onOpenPlace(PlaceKey(3L, 12)) }) { Text("open the place") }
    },
    place: @Composable (onBack: () -> Unit) -> Unit = { onBack -> TextButton(onBack) { Text("the place") } },
    favorites: @Composable (onBack: () -> Unit) -> Unit = { onBack -> PlaceholderScreen(R.string.favorites, onBack) },
    trash: @Composable (onBack: () -> Unit) -> Unit = { onBack -> PlaceholderScreen(R.string.trash, onBack) },
    albums: @Composable (onOpenAlbum: (AlbumKey, String?) -> Unit, onOpenTag: (Tag) -> Unit) -> Unit = { onOpenAlbum, _ ->
        PlaceholderScreen(R.string.albums)
        TextButton({ onOpenAlbum(AlbumKey(AlbumKind.Manual, 7L), "여행") }) { Text("open the trip") }
    },
    album: @Composable (AlbumLinks) -> Unit = { links ->
        Column {
            TextButton(links.onBack) { Text("the trip") }
            TextButton(links.onShowPhotos) { Text("show photos") }
            TextButton(links.onPickCover) { Text("pick a cover") }
        }
    },
    tag: @Composable (onBack: () -> Unit) -> Unit = { onBack -> TextButton(onBack) { Text("the tag") } },
    cover: @Composable (onBack: () -> Unit) -> Unit = { onBack -> TextButton(onBack) { Text("the cover") } },
    settings: @Composable (SettingsPage, (SettingsPage) -> Unit, onBack: () -> Unit) -> Unit = { page, _, onBack ->
        PlaceholderScreen(if (page == SettingsPage.About) R.string.about else R.string.settings, onBack)
    },
    adFree: AdFree = AdFree.NoAds,
    photos: @Composable () -> Unit = { PlaceholderScreen(R.string.photos) },
) = GalleryApp(
    photos = { _, _ -> photos() },
    calendar = calendar,
    day = { _, _, onBack -> day(onBack) },
    map = { _, links -> map(links) },
    place = { _, _, onBack -> place(onBack) },
    favorites = { _, _, onBack -> favorites(onBack) },
    trash = trash,
    albums = albums,
    album = { _, _, links -> album(links) },
    tag = { _, _, onBack -> tag(onBack) },
    cover = cover,
    settings = settings,
    viewer = { _, _ -> },
    moreCounts = { mapOf(MoreItem.Favorites to 48, MoreItem.Trash to 6) },
    adFree = adFree,
    ad = FakeAd,
)
