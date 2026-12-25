package com.zerokoo.gallery.app

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteItem
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.ui.LocalPhotoTransition
import com.zerokoo.gallery.core.ui.PhotoTransition
import com.zerokoo.gallery.data.model.AlbumKey
import com.zerokoo.gallery.feature.grid.AlbumLinks
import com.zerokoo.gallery.feature.grid.AlbumRoute
import com.zerokoo.gallery.feature.grid.CoverRoute
import com.zerokoo.gallery.feature.grid.DayRoute
import com.zerokoo.gallery.feature.viewer.OpenedFrom
import com.zerokoo.gallery.feature.viewer.ViewerRoute
import com.zerokoo.gallery.feature.settings.SettingsPage
import java.time.LocalDate

/** Material 의 중간 너비. 여기부터 아래 메뉴가 옆 메뉴로 바뀐다. */
private val RailMinWidth = 600.dp

/**
 * 메뉴가 있는 화면들과, 메뉴 밖의 전체 화면. 사진이 있는 화면은 밖에서 받는다.
 * [calendar] 는 누른 날을 알린다. null 이면 「날짜 모름」이다. [day] 는 그날의 격자다.
 * [albums] 는 연 앨범을, [album] 은 그 앨범의 격자, [cover] 는 그 앨범의 표지를 고르는 격자다.
 * [settings] 는 설정과 앱 정보, 거기서 여는 화면이다.
 * 마지막에 본 사진을 기억했다가 격자에 주어, 돌아올 때 그 칸으로 작아지게 한다.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun GalleryApp(
    photos: @Composable (viewedId: Long?, onOpen: (photoId: Long) -> Unit) -> Unit,
    calendar: @Composable (onOpenDay: (LocalDate?) -> Unit) -> Unit,
    day: @Composable (viewedId: Long?, onOpen: (photoId: Long) -> Unit, onBack: () -> Unit) -> Unit,
    favorites: @Composable (viewedId: Long?, onOpen: (photoId: Long) -> Unit, onBack: () -> Unit) -> Unit,
    trash: @Composable (onBack: () -> Unit) -> Unit,
    albums: @Composable (onOpenAlbum: (AlbumKey, name: String?) -> Unit) -> Unit,
    album: @Composable (viewedId: Long?, onOpen: (photoId: Long) -> Unit, AlbumLinks) -> Unit,
    cover: @Composable (onBack: () -> Unit) -> Unit,
    settings: @Composable (SettingsPage, onOpen: (SettingsPage) -> Unit, onBack: () -> Unit) -> Unit,
    viewer: @Composable (onShow: (photoId: Long) -> Unit, onBack: () -> Unit) -> Unit,
) {
    val navController = rememberNavController()
    var viewedId by rememberSaveable { mutableStateOf<Long?>(null) }
    val open = { viewer: ViewerRoute ->
        viewedId = viewer.photoId
        navController.navigate(viewer) { launchSingleTop = true }
    }

    SharedTransitionLayout {
        NavHost(
            navController = navController,
            startDestination = MenuRoute,
            // 전체 화면이 격자 위에서 나타나고 사라진다. 격자는 그동안 뒤에 그대로 있다.
            enterTransition = { fadeIn() },
            exitTransition = { ExitTransition.KeepUntilTransitionsFinished },
            popEnterTransition = { EnterTransition.None },
            popExitTransition = { fadeOut() },
        ) {
            composable<MenuRoute> {
                CompositionLocalProvider(LocalPhotoTransition provides PhotoTransition(this@SharedTransitionLayout, this)) {
                    MenuScreens(
                        photos = { photos(viewedId) { open(ViewerRoute(it)) } },
                        calendar = calendar,
                        day = { route, onBack -> day(viewedId, { open(ViewerRoute(it, OpenedFrom.Day, route.day)) }, onBack) },
                        favorites = { onBack -> favorites(viewedId, { open(ViewerRoute(it, OpenedFrom.Favorites)) }, onBack) },
                        trash = trash,
                        albums = albums,
                        album = { route, links -> album(viewedId, { open(ViewerRoute.ofAlbum(it, route.kind, route.id)) }, links) },
                        cover = cover,
                        settings = settings,
                    )
                }
            }
            composable<ViewerRoute> {
                CompositionLocalProvider(LocalPhotoTransition provides PhotoTransition(this@SharedTransitionLayout, this)) {
                    viewer({ viewedId = it }, { navController.popBackStack<ViewerRoute>(inclusive = true) })
                }
            }
        }
    }
}

@Composable
private fun MenuScreens(
    photos: @Composable () -> Unit,
    calendar: @Composable (onOpenDay: (LocalDate?) -> Unit) -> Unit,
    day: @Composable (DayRoute, onBack: () -> Unit) -> Unit,
    favorites: @Composable (onBack: () -> Unit) -> Unit,
    trash: @Composable (onBack: () -> Unit) -> Unit,
    albums: @Composable (onOpenAlbum: (AlbumKey, name: String?) -> Unit) -> Unit,
    album: @Composable (AlbumRoute, AlbumLinks) -> Unit,
    cover: @Composable (onBack: () -> Unit) -> Unit,
    settings: @Composable (SettingsPage, onOpen: (SettingsPage) -> Unit, onBack: () -> Unit) -> Unit,
) {
    val navController = rememberNavController()
    val current = navController.currentBackStackEntryAsState().value?.destination
    var moreOpen by rememberSaveable { mutableStateOf(false) }

    val menuType = if (LocalWindowInfo.current.containerDpSize.width < RailMinWidth) {
        NavigationSuiteType.ShortNavigationBarCompact
    } else {
        NavigationSuiteType.NavigationRail
    }

    NavigationSuiteScaffold(
        navigationItems = {
            Tab.entries.forEach { tab ->
                val selected = current.isWithin(tab.route)
                MenuItem(
                    type = menuType,
                    selected = selected,
                    label = tab.label,
                    icon = if (selected) tab.selectedIcon else tab.icon,
                    onClick = { if (selected) navController.returnToStart(tab) else navController.switchTo(tab) },
                )
            }
            MenuItem(
                type = menuType,
                selected = current.isWithin(MoreRoutes),
                label = R.string.more,
                icon = R.drawable.ic_more,
                onClick = { moreOpen = true },
            )
        },
        navigationSuiteType = menuType,
        navigationSuiteColors = NavigationSuiteDefaults.colors(
            shortNavigationBarContainerColor = MaterialTheme.colorScheme.surface,
            navigationRailContainerColor = MaterialTheme.colorScheme.surface,
        ),
        navigationItemVerticalArrangement = Arrangement.Center,
    ) {
        GalleryNavHost(navController, photos, calendar, day, favorites, trash, albums, album, cover, settings)
    }

    if (moreOpen) {
        MoreSheet(
            onSelect = navController::open,
            onDismiss = { moreOpen = false },
        )
    }
}

@Composable
private fun MenuItem(
    type: NavigationSuiteType,
    selected: Boolean,
    @StringRes label: Int,
    @DrawableRes icon: Int,
    onClick: () -> Unit,
) {
    NavigationSuiteItem(
        navigationSuiteType = type,
        selected = selected,
        onClick = onClick,
        icon = { Icon(painterResource(icon), contentDescription = null) },
        label = {
            // 기기의 글자를 크게 하면 좁은 자리에서 낱말이 끊긴다. 들어갈 때까지만 줄인다.
            val style = LocalTextStyle.current
            Text(
                text = stringResource(label),
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = style.fontSize),
            )
        },
    )
}

@Composable
private fun GalleryNavHost(
    navController: NavHostController,
    photos: @Composable () -> Unit,
    calendar: @Composable (onOpenDay: (LocalDate?) -> Unit) -> Unit,
    day: @Composable (DayRoute, onBack: () -> Unit) -> Unit,
    favorites: @Composable (onBack: () -> Unit) -> Unit,
    trash: @Composable (onBack: () -> Unit) -> Unit,
    albums: @Composable (onOpenAlbum: (AlbumKey, name: String?) -> Unit) -> Unit,
    album: @Composable (AlbumRoute, AlbumLinks) -> Unit,
    cover: @Composable (onBack: () -> Unit) -> Unit,
    settings: @Composable (SettingsPage, onOpen: (SettingsPage) -> Unit, onBack: () -> Unit) -> Unit,
) {
    NavHost(
        navController = navController,
        startDestination = PhotosRoute,
        // 자리가 바뀔 뿐 앞뒤가 없으므로 밀지 않고 흐리게 바꾼다.
        enterTransition = { fadeIn(tween(durationMillis = 210, delayMillis = 90)) },
        exitTransition = { fadeOut(tween(durationMillis = 90)) },
    ) {
        composable<PhotosRoute> { photos() }
        navigation<CalendarRoutes>(startDestination = Tab.Calendar.start) {
            composable<CalendarRoute> {
                calendar { date -> navController.navigate(DayRoute(date?.toString())) { launchSingleTop = true } }
            }
            composable<DayRoute> { day(it.toRoute()) { navController.popBackStack<DayRoute>(inclusive = true) } }
        }
        navigation<AlbumRoutes>(startDestination = Tab.Albums.start) {
            composable<AlbumsRoute> { entry ->
                albums { (kind, id), name ->
                    // 새 앨범을 저장하는 사이에 다른 곳을 열었으면 그 위에 열지 않는다.
                    if (navController.currentBackStackEntry?.id == entry.id) navController.navigate(AlbumRoute(kind, id, name))
                }
            }
            composable<AlbumRoute> { entry ->
                val route = entry.toRoute<AlbumRoute>()
                album(
                    route,
                    AlbumLinks(
                        onBack = { navController.popBackStack<AlbumRoute>(inclusive = true) },
                        onShowPhotos = { navController.switchTo(Tab.Photos) },
                        onPickCover = { navController.navigate(CoverRoute(route.id)) { launchSingleTop = true } },
                    ),
                )
            }
            composable<CoverRoute> { cover { navController.popBackStack<CoverRoute>(inclusive = true) } }
        }
        navigation<MoreRoutes>(startDestination = FavoritesRoute) {
            composable<FavoritesRoute> { favorites(navController::leaveMore) }
            composable<TrashRoute> { trash(navController::leaveMore) }
            composable<SettingsRoute> { settings(SettingsPage.Settings, navController::open, navController::leaveMore) }
            composable<CrashLogRoute> { settings(SettingsPage.CrashLog, navController::open) { navController.popBackStack<CrashLogRoute>(inclusive = true) } }
            composable<AboutRoute> { settings(SettingsPage.About, navController::open, navController::leaveMore) }
            composable<PrivacyRoute> { settings(SettingsPage.Privacy, navController::open) { navController.popBackStack<PrivacyRoute>(inclusive = true) } }
            composable<LibrariesRoute> { settings(SettingsPage.Libraries, navController::open) { navController.popBackStack<LibrariesRoute>(inclusive = true) } }
            composable<LicenseRoute> { settings(SettingsPage.License, navController::open) { navController.popBackStack<LicenseRoute>(inclusive = true) } }
        }
    }
}

private fun NavDestination?.isWithin(route: Route): Boolean =
    this?.hierarchy?.any { it.hasRoute(route::class) } == true

/** 자리마다 보던 상태를 남긴다. 자리의 첫 화면에서 뒤로 가면 사진이고, 거기서 한 번 더 가면 앱을 나간다. */
private fun NavHostController.switchTo(tab: Tab) {
    // 더보기의 화면은 자리의 상태에 섞이면 안 된다. 섞이면 달력을 눌렀을 때 즐겨찾기가 돌아온다.
    leaveMore()
    navigate(tab.route) {
        popUpTo<PhotosRoute> { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

private fun NavHostController.returnToStart(tab: Tab) {
    popBackStack(tab.start, inclusive = false)
}

/** 더보기의 화면은 한 번에 하나만 쌓인다. 뒤로 가면 더보기를 열었던 자리다. */
private fun NavHostController.open(item: MoreItem) {
    leaveMore()
    navigate(item.route)
}

private fun NavHostController.open(page: SettingsPage) {
    val route = when (page) {
        SettingsPage.Settings -> SettingsRoute
        SettingsPage.CrashLog -> CrashLogRoute
        SettingsPage.About -> AboutRoute
        SettingsPage.Privacy -> PrivacyRoute
        SettingsPage.Libraries -> LibrariesRoute
        SettingsPage.License -> LicenseRoute
    }
    navigate(route) { launchSingleTop = true }
}

private fun NavHostController.leaveMore() {
    popBackStack<MoreRoutes>(inclusive = true)
}
