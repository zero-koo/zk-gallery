package com.zerokoo.gallery.app

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.LifecycleOwner
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.zerokoo.gallery.core.ads.AdBanner
import com.zerokoo.gallery.core.ads.AdCanvas
import com.zerokoo.gallery.core.ads.AdSlot
import com.zerokoo.gallery.core.ads.BelowAd
import com.zerokoo.gallery.core.ads.currentAdSlot
import com.zerokoo.gallery.core.ui.LocalMenuSpace
import com.zerokoo.gallery.core.ui.LocalOnMenuRoom
import com.zerokoo.gallery.core.ui.LocalPhotoTransition
import com.zerokoo.gallery.core.ui.MenuRoom
import com.zerokoo.gallery.core.ui.glass.LocalPassingPictures
import com.zerokoo.gallery.core.ui.glass.PassingPictures
import com.zerokoo.gallery.core.ui.glass.backdropSource
import com.zerokoo.gallery.core.ui.glass.rememberBackdrop
import com.zerokoo.gallery.core.ui.glass.rememberMapBackdrop
import com.zerokoo.gallery.core.ui.photoTransition
import com.zerokoo.gallery.core.ui.showTagsToOtherApps
import com.zerokoo.gallery.data.model.AdFree
import com.zerokoo.gallery.data.model.AlbumKey
import com.zerokoo.gallery.data.model.PlaceKey
import com.zerokoo.gallery.data.model.Tag
import com.zerokoo.gallery.feature.grid.AlbumLinks
import com.zerokoo.gallery.feature.grid.AlbumRoute
import com.zerokoo.gallery.feature.grid.CoverRoute
import com.zerokoo.gallery.feature.grid.DayRoute
import com.zerokoo.gallery.feature.grid.PlaceRoute
import com.zerokoo.gallery.feature.grid.TagRoute
import com.zerokoo.gallery.feature.map.MapLinks
import com.zerokoo.gallery.feature.settings.SettingsPage
import com.zerokoo.gallery.feature.viewer.OpenedFrom
import com.zerokoo.gallery.feature.viewer.ViewerRoute
import java.time.LocalDate

/**
 * 메뉴가 있는 화면들과, 메뉴 밖의 전체 화면. 사진이 있는 화면은 밖에서 받는다.
 * [calendar] 는 누른 날을 알린다. null 이면 「날짜 모름」이다. [day] 는 그날의 격자다.
 * [map] 은 지도이고 [place] 는 거기서 고른 묶음의 격자다.
 * [albums] 는 연 앨범이나 태그를, [album] 과 [tag] 는 그 격자, [cover] 는 앨범의 표지를 고르는 격자다.
 * [settings] 는 설정과 앱 정보, 거기서 여는 화면이다. [moreCounts] 는 더보기의 이름 옆에 적을 장수이고, 판이 열려 있을 때만 부른다.
 * [adFree] 가 광고를 없앤 것도 광고가 없는 앱도 아니면 사진, 달력, 앨범의 위에 광고의 자리를 비우고, 사지 않은 것을 안 뒤에만 [ad] 를 둔다.
 * 마지막에 본 사진을 기억했다가 격자에 주어, 돌아올 때 그 칸으로 작아지게 한다.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun GalleryApp(
    photos: @Composable (viewedId: Long?, onOpen: (photoId: Long) -> Unit) -> Unit,
    calendar: @Composable (onOpenDay: (LocalDate?) -> Unit) -> Unit,
    day: @Composable (viewedId: Long?, onOpen: (photoId: Long) -> Unit, onBack: () -> Unit) -> Unit,
    map: @Composable (viewedId: Long?, MapLinks) -> Unit,
    place: @Composable (viewedId: Long?, onOpen: (photoId: Long) -> Unit, onBack: () -> Unit) -> Unit,
    favorites: @Composable (viewedId: Long?, onOpen: (photoId: Long) -> Unit, onBack: () -> Unit) -> Unit,
    trash: @Composable (onBack: () -> Unit) -> Unit,
    albums: @Composable (onOpenAlbum: (AlbumKey, name: String?) -> Unit, onOpenTag: (Tag) -> Unit) -> Unit,
    album: @Composable (viewedId: Long?, onOpen: (photoId: Long) -> Unit, AlbumLinks) -> Unit,
    tag: @Composable (viewedId: Long?, onOpen: (photoId: Long) -> Unit, onBack: () -> Unit) -> Unit,
    cover: @Composable (onBack: () -> Unit) -> Unit,
    settings: @Composable (SettingsPage, onOpen: (SettingsPage) -> Unit, onBack: () -> Unit) -> Unit,
    viewer: @Composable (onShow: (photoId: Long) -> Unit, onBack: () -> Unit) -> Unit,
    moreCounts: @Composable () -> Map<MoreItem, Int> = { emptyMap() },
    adFree: AdFree = AdFree.NoAds,
    ad: AdCanvas = { _, _, _ -> },
) {
    val navController = rememberNavController()
    var viewedId by rememberSaveable { mutableStateOf<Long?>(null) }
    val open = { route: ViewerRoute ->
        viewedId = route.photoId
        navController.navigate(route) { launchSingleTop = true }
    }

    val menuSlot = remember { KeptSlot() }
    val topScreen = remember { FocusRequester() }
    SharedTransitionLayout(Modifier.showTagsToOtherApps()) {
        val passing = remember { PassingPictures { isTransitionActive } }
        NavHost(
            navController = navController,
            modifier = Modifier.focusRequester(topScreen),
            startDestination = MenuRoute,
            // 전체 화면이 격자 위에서 나타나고 사라진다. 격자는 그동안 뒤에 그대로 있다.
            enterTransition = { fadeIn() },
            // 이름이 같은 확장은 이 파일에 들여오지 않았다. 멤버를 부른다.
            //noinspection MemberExtensionConflict
            exitTransition = { ExitTransition.KeepUntilTransitionsFinished },
            popEnterTransition = { EnterTransition.None },
            popExitTransition = { fadeOut() },
        ) {
            screen<MenuRoute>(navController) { entry -> menuSlot.Hold(this, entry) }
            screen<ViewerRoute>(navController) {
                CompositionLocalProvider(LocalPhotoTransition provides photoTransition(this), LocalPassingPictures provides passing) {
                    viewer({ viewedId = it }, { navController.popBackStack<ViewerRoute>(inclusive = true) })
                }
            }
        }
        KeptUnder(menuSlot, navController, topScreen) { scope ->
            // 전체 화면을 넘길 때마다 뒤의 격자를 다시 만들지 않게, 돌아올 때 알린다.
            val lastId = heldWhileCovered(viewedId)
            CompositionLocalProvider(LocalPhotoTransition provides photoTransition(scope), LocalPassingPictures provides passing) {
                MenuScreens(
                    photos = { photos(lastId) { open(ViewerRoute(it)) } },
                    calendar = calendar,
                    day = { route, onBack -> day(lastId, { open(ViewerRoute(it, OpenedFrom.Day, route.day)) }, onBack) },
                    map = { onOpenPlace ->
                        map(lastId, MapLinks({ photoId, key -> open(ViewerRoute.ofPlace(photoId, key)) }, onOpenPlace))
                    },
                    place = { route, onBack -> place(lastId, { open(ViewerRoute.ofPlace(it, route.key)) }, onBack) },
                    favorites = { onBack -> favorites(lastId, { open(ViewerRoute(it, OpenedFrom.Favorites)) }, onBack) },
                    trash = trash,
                    albums = albums,
                    album = { route, links -> album(lastId, { open(ViewerRoute.ofAlbum(it, route.kind, route.id)) }, links) },
                    tag = { route, onBack -> tag(lastId, { open(ViewerRoute(it, OpenedFrom.Tag, "${route.id}")) }, onBack) },
                    cover = cover,
                    settings = settings,
                    moreCounts = moreCounts,
                    adFree = adFree,
                    ad = ad,
                )
            }
        }
    }
}

@Composable
private fun MenuScreens(
    photos: @Composable () -> Unit,
    calendar: @Composable (onOpenDay: (LocalDate?) -> Unit) -> Unit,
    day: @Composable (DayRoute, onBack: () -> Unit) -> Unit,
    map: @Composable (onOpenPlace: (PlaceKey) -> Unit) -> Unit,
    place: @Composable (PlaceRoute, onBack: () -> Unit) -> Unit,
    favorites: @Composable (onBack: () -> Unit) -> Unit,
    trash: @Composable (onBack: () -> Unit) -> Unit,
    albums: @Composable (onOpenAlbum: (AlbumKey, name: String?) -> Unit, onOpenTag: (Tag) -> Unit) -> Unit,
    album: @Composable (AlbumRoute, AlbumLinks) -> Unit,
    tag: @Composable (TagRoute, onBack: () -> Unit) -> Unit,
    cover: @Composable (onBack: () -> Unit) -> Unit,
    settings: @Composable (SettingsPage, onOpen: (SettingsPage) -> Unit, onBack: () -> Unit) -> Unit,
    moreCounts: @Composable () -> Map<MoreItem, Int>,
    adFree: AdFree,
    ad: AdCanvas,
) {
    val navController = rememberNavController()
    val entry by navController.currentBackStackEntryAsState()
    val current = entry?.destination
    var moreOpen by rememberSaveable { mutableStateOf(false) }

    // 자리를 바꾸는 동안에는 두 화면이 함께 있다. 떠나는 화면이 내준 자리는 쓰지 않는다.
    var given by rememberSaveable { mutableStateOf<Pair<String, MenuRoom>?>(null) }
    val onRoom =
        remember {
            { screen: LifecycleOwner, room: MenuRoom ->
                val id = (screen as NavBackStackEntry).id
                if (room != MenuRoom.Full) {
                    given = id to room
                } else if (given?.first == id) {
                    given = null
                }
            }
        }
    val room = given?.takeIf { it.first == entry?.id }?.second ?: MenuRoom.Full
    // 판을 연 채 접어 메뉴가 사라지면, 보이지 않는 판이 화면을 낭독기에서 가린다.
    LaunchedEffect(room) { if (room == MenuRoom.None) moreOpen = false }
    val onMap = current?.hasRoute<MapRoute>() == true
    val backdrop = if (onMap) rememberMapBackdrop() else rememberBackdrop()

    val adSlot = currentAdSlot().takeIf { adFree.leavesAdSpace }

    Box(Modifier.fillMaxSize()) {
        // 자리를 바꾸는 동안 비치는 것이 비지 않게 바탕까지 담는다. 판이 열려 있으면 낭독기는 판만 읽는다.
        Box(
            Modifier
                .fillMaxSize()
                .then(if (moreOpen) Modifier.clearAndSetSemantics {} else Modifier)
                .backdropSource(backdrop)
                .background(MaterialTheme.colorScheme.surface),
        ) {
            CompositionLocalProvider(LocalMenuSpace provides menuSpace, LocalOnMenuRoom provides onRoom) {
                GalleryNavHost(
                    navController,
                    photos,
                    calendar,
                    day,
                    map,
                    place,
                    favorites,
                    trash,
                    albums,
                    album,
                    tag,
                    cover,
                    settings,
                    adSlot,
                )
            }
        }
        if (adSlot != null && adFree != AdFree.Unchecked) {
            AdBanner(
                slot = adSlot,
                shown = AdRoutes.any { current.isWithin(it) } && room == MenuRoom.Full,
                canvas = ad,
                modifier = Modifier.align(Alignment.TopCenter).then(if (moreOpen) Modifier.clearAndSetSemantics {} else Modifier),
            )
        }
        GlassMenu(
            backdrop = backdrop,
            room = room,
            selectedTab = Tab.entries.find { current.isWithin(it.route) },
            onTab = { if (current.isWithin(it.route)) navController.returnToStart(it) else navController.switchTo(it) },
            selectedMore = MoreItem.entries.find { current.isWithin(it.route) },
            isMoreSelected = current.isWithin(MoreRoutes),
            moreOpen = moreOpen,
            onMoreOpen = { moreOpen = it },
            onMore = navController::open,
            counts = moreCounts,
        )
    }
}

@Suppress("ContentSlotReused") // 경로마다 다른 설정 화면이라 이어서 쓸 상태가 없다.
@Composable
private fun GalleryNavHost(
    navController: NavHostController,
    photos: @Composable () -> Unit,
    calendar: @Composable (onOpenDay: (LocalDate?) -> Unit) -> Unit,
    day: @Composable (DayRoute, onBack: () -> Unit) -> Unit,
    map: @Composable (onOpenPlace: (PlaceKey) -> Unit) -> Unit,
    place: @Composable (PlaceRoute, onBack: () -> Unit) -> Unit,
    favorites: @Composable (onBack: () -> Unit) -> Unit,
    trash: @Composable (onBack: () -> Unit) -> Unit,
    albums: @Composable (onOpenAlbum: (AlbumKey, name: String?) -> Unit, onOpenTag: (Tag) -> Unit) -> Unit,
    album: @Composable (AlbumRoute, AlbumLinks) -> Unit,
    tag: @Composable (TagRoute, onBack: () -> Unit) -> Unit,
    cover: @Composable (onBack: () -> Unit) -> Unit,
    settings: @Composable (SettingsPage, onOpen: (SettingsPage) -> Unit, onBack: () -> Unit) -> Unit,
    adSlot: AdSlot?,
) {
    NavHost(
        navController = navController,
        startDestination = PhotosRoute,
        // 자리가 바뀔 뿐 앞뒤가 없으므로 밀지 않고 흐리게 바꾼다.
        enterTransition = { fadeIn(tween(durationMillis = 210, delayMillis = 90)) },
        exitTransition = { fadeOut(tween(durationMillis = 90)) },
    ) {
        screen<PhotosRoute>(navController) { BelowAd(adSlot) { photos() } }
        navigation<CalendarRoutes>(startDestination = Tab.Calendar.start) {
            screen<CalendarRoute>(navController) {
                BelowAd(adSlot) { calendar { date -> navController.navigate(DayRoute(date?.toString())) { launchSingleTop = true } } }
            }
            screen<DayRoute>(navController) { day(it.toRoute()) { navController.popBackStack<DayRoute>(inclusive = true) } }
        }
        navigation<MapRoutes>(startDestination = Tab.Map.start) {
            screen<MapRoute>(navController) { map { key -> navController.navigate(PlaceRoute(key)) { launchSingleTop = true } } }
            screen<PlaceRoute>(navController) { place(it.toRoute()) { navController.popBackStack<PlaceRoute>(inclusive = true) } }
        }
        navigation<AlbumRoutes>(startDestination = Tab.Albums.start) {
            screen<AlbumsRoute>(navController) { entry ->
                BelowAd(adSlot) {
                    albums(
                        { (kind, id), name ->
                            // 새 앨범을 저장하는 사이에 다른 곳을 열었으면 그 위에 열지 않는다.
                            if (navController.currentBackStackEntry?.id == entry.id) navController.navigate(AlbumRoute(kind, id, name))
                        },
                        { tag -> navController.navigate(TagRoute(tag.id, tag.path.text)) { launchSingleTop = true } },
                    )
                }
            }
            screen<AlbumRoute>(navController) { entry ->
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
            screen<TagRoute>(navController) { tag(it.toRoute()) { navController.popBackStack<TagRoute>(inclusive = true) } }
            screen<CoverRoute>(navController) { cover { navController.popBackStack<CoverRoute>(inclusive = true) } }
        }
        navigation<MoreRoutes>(startDestination = FavoritesRoute) {
            screen<FavoritesRoute>(navController) { favorites(navController::leaveMore) }
            screen<TrashRoute>(navController) { trash(navController::leaveMore) }
            screen<SettingsRoute>(navController) { settings(SettingsPage.Settings, navController::open, navController::leaveMore) }
            screen<CrashLogRoute>(navController) {
                settings(SettingsPage.CrashLog, navController::open) { navController.popBackStack<CrashLogRoute>(inclusive = true) }
            }
            screen<AboutRoute>(navController) { settings(SettingsPage.About, navController::open, navController::leaveMore) }
            screen<PrivacyRoute>(navController) {
                settings(SettingsPage.Privacy, navController::open) { navController.popBackStack<PrivacyRoute>(inclusive = true) }
            }
            screen<LibrariesRoute>(navController) {
                settings(SettingsPage.Libraries, navController::open) { navController.popBackStack<LibrariesRoute>(inclusive = true) }
            }
            screen<LicenseRoute>(navController) {
                settings(SettingsPage.License, navController::open) { navController.popBackStack<LicenseRoute>(inclusive = true) }
            }
        }
    }
}

/** 위에 광고를 두는 화면. 여기서 [BelowAd] 로 자리를 비운다. */
private val AdRoutes = listOf(PhotosRoute, CalendarRoute, AlbumsRoute)

private fun NavDestination?.isWithin(route: Route): Boolean = this?.hierarchy?.any { it.hasRoute(route::class) } == true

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
    val route =
        when (page) {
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
