package com.zerokoo.gallery.app

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.zerokoo.gallery.R
import kotlinx.serialization.Serializable

sealed interface Route

/** 메뉴가 있는 화면을 모두 담는 자리. 전체 화면은 이 밖에 있다. */
@Serializable data object MenuRoute

@Serializable data object PhotosRoute : Route

/** 달력과 거기서 연 그날의 격자. 메뉴는 이 안에 있는 동안 달력을 고른 것으로 보인다. */
@Serializable data object CalendarRoutes : Route

@Serializable data object CalendarRoute : Route

/** 지도와 거기서 연 묶음의 격자. 메뉴는 이 안에 있는 동안 지도를 고른 것으로 보인다. */
@Serializable data object MapRoutes : Route

@Serializable data object MapRoute : Route

/** 앨범과 태그의 목록과 거기서 연 것. 메뉴는 이 안에 있는 동안 앨범을 고른 것으로 보인다. */
@Serializable data object AlbumRoutes : Route

@Serializable data object AlbumsRoute : Route

/** 더보기에서 여는 화면을 모두 담는 묶음. 메뉴는 이 안에 있는 동안 더보기를 고른 것으로 보인다. */
@Serializable data object MoreRoutes : Route

@Serializable data object FavoritesRoute : Route

@Serializable data object TrashRoute : Route

@Serializable data object SettingsRoute : Route

@Serializable data object AboutRoute : Route

/** 설정과 앱 정보에서 여는 화면. 뒤로 가면 연 곳으로 돌아간다. */
@Serializable data object CrashLogRoute : Route

@Serializable data object PrivacyRoute : Route

@Serializable data object LibrariesRoute : Route

@Serializable data object LicenseRoute : Route

/** 메뉴에서 바로 가는 자리. [start] 는 그 자리의 첫 화면이다. 더보기는 화면이 아니라 판이라서 여기에 없다. */
enum class Tab(
    val route: Route,
    val start: Route,
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
    @param:DrawableRes val selectedIcon: Int,
) {
    Photos(PhotosRoute, PhotosRoute, R.string.photos, R.drawable.ic_photos, R.drawable.ic_photos_selected),
    Calendar(CalendarRoutes, CalendarRoute, R.string.calendar, R.drawable.ic_calendar, R.drawable.ic_calendar_selected),
    Map(MapRoutes, MapRoute, R.string.map, R.drawable.ic_map, R.drawable.ic_map_selected),
    Albums(AlbumRoutes, AlbumsRoute, R.string.albums, R.drawable.ic_albums, R.drawable.ic_albums_selected),
}

enum class MoreItem(
    val route: Route,
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
) {
    Favorites(FavoritesRoute, R.string.favorites, R.drawable.ic_favorites),
    Trash(TrashRoute, R.string.trash, R.drawable.ic_trash),
    Settings(SettingsRoute, R.string.settings, R.drawable.ic_settings),
    About(AboutRoute, R.string.about, R.drawable.ic_about),
}
