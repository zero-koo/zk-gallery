package com.zerokoo.gallery.app

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.zerokoo.gallery.R
import kotlinx.serialization.Serializable

@Serializable data object PhotosRoute
@Serializable data object CalendarRoute
@Serializable data object AlbumsRoute

/** 더보기에서 여는 화면을 모두 담는 묶음. 메뉴는 이 안에 있는 동안 더보기를 고른 것으로 보인다. */
@Serializable data object MoreRoutes
@Serializable data object FavoritesRoute
@Serializable data object TrashRoute
@Serializable data object SettingsRoute
@Serializable data object AboutRoute

/** 메뉴에서 바로 가는 자리. 더보기는 화면이 아니라 판이라서 여기에 없다. */
enum class Tab(
    val route: Any,
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
    @param:DrawableRes val selectedIcon: Int,
) {
    Photos(PhotosRoute, R.string.photos, R.drawable.ic_photos, R.drawable.ic_photos_selected),
    Calendar(CalendarRoute, R.string.calendar, R.drawable.ic_calendar, R.drawable.ic_calendar_selected),
    Albums(AlbumsRoute, R.string.albums, R.drawable.ic_albums, R.drawable.ic_albums_selected),
}

enum class MoreItem(
    val route: Any,
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
) {
    Favorites(FavoritesRoute, R.string.favorites, R.drawable.ic_favorites),
    Trash(TrashRoute, R.string.trash, R.drawable.ic_trash),
    Settings(SettingsRoute, R.string.settings, R.drawable.ic_settings),
    About(AboutRoute, R.string.about, R.drawable.ic_about),
}
