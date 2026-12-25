package com.zerokoo.gallery.app

import android.content.ContentResolver
import android.content.Intent
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.data.repository.OpenedPhoto
import com.zerokoo.gallery.data.repository.OpenedPhotos
import com.zerokoo.gallery.feature.albums.AddToAlbumSheet
import com.zerokoo.gallery.feature.viewer.BorrowedPhotoScreen
import com.zerokoo.gallery.feature.viewer.BorrowedRoute
import com.zerokoo.gallery.feature.viewer.UnopenablePhotoScreen
import com.zerokoo.gallery.feature.viewer.UnopenableRoute
import com.zerokoo.gallery.feature.viewer.ViewerRoute
import com.zerokoo.gallery.feature.viewer.ViewerScreen
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.serialization.Serializable
import javax.inject.Inject

/** 막 받은 주소. 무엇인지 가려내면 그 화면으로 바뀐다. 받을 수 없는 것이면 null 이다. */
@Serializable
internal data class AskedRoute(
    val address: String?,
)

/** 떠 있는 동안 새로 받은 주소. 화면을 그리기 전에 오거나, 받자마자 액티비티를 다시 만들기도 해서 그 밖에 둔다. */
class AskedAgain : ViewModel() {
    internal var route by mutableStateOf<AskedRoute?>(null)
}

/** 다른 앱에서 누른 사진을 전체 화면으로 연다. 받는 것과 막는 것은 docs/adr/0028 에 있다. */
@AndroidEntryPoint
class OpenPhotoActivity : ThemedActivity() {
    @Inject lateinit var openedPhotos: OpenedPhotos
    private val askedAgain: AskedAgain by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val asked = AskedRoute(intent.photoAddress())
        // Navigation 과 ViewModel 은 인텐트의 덤까지 읽는다. 다른 앱이 넣은 것이 닿지 않게 비운다.
        intent = Intent()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            GalleryTheme {
                val navController = rememberNavController()
                OpenedPhotoScreens(navController, asked)
                askedAgain.route?.let { route ->
                    LaunchedEffect(route) {
                        navController.replaceWith(route)
                        askedAgain.route = null
                    }
                }
            }
        }
    }

    /** singleTop 이라 이 화면이 떠 있을 때 다시 부르면 여기로 온다. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(Intent())
        askedAgain.route = AskedRoute(intent.photoAddress())
    }

    @Composable
    private fun OpenedPhotoScreens(
        navController: NavHostController,
        asked: AskedRoute,
    ) = NavHost(
        navController,
        startDestination = asked,
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
    ) {
        composable<AskedRoute> { entry ->
            LaunchedEffect(entry) {
                val found = entry.toRoute<AskedRoute>().address?.let { openedPhotos.find(it.toUri()) } ?: OpenedPhoto.Unopenable
                navController.replaceWith(
                    when (found) {
                        is OpenedPhoto.OnDevice -> ViewerRoute(found.id)
                        is OpenedPhoto.Borrowed -> BorrowedRoute("${found.uri}")
                        OpenedPhoto.Unopenable -> UnopenableRoute
                    },
                )
            }
        }
        composable<ViewerRoute> {
            ViewerScreen(onShow = {}, onBack = ::finish, pickAlbum = { photoIds, onClose -> AddToAlbumSheet(photoIds, onClose) })
        }
        composable<BorrowedRoute> { BorrowedPhotoScreen(onBack = ::finish) }
        composable<UnopenableRoute> { UnopenablePhotoScreen(onBack = ::finish) }
    }
}

/** 늘 한 화면만 둔다. 뒤로 가면 부른 앱이다. */
private fun NavHostController.replaceWith(route: Any) = navigate(route) { popUpTo(graph.id) { inclusive = true } }

/** 이름을 짚어 부르면 매니페스트의 필터를 거치지 않으므로 여기서 다시 본다. */
private fun Intent.photoAddress(): String? {
    val address = data?.takeIf { action in OPENS && it.scheme == ContentResolver.SCHEME_CONTENT }?.toString()
    return address?.takeIf { it.length <= MAX_ADDRESS }
}

private val OPENS = setOf(Intent.ACTION_VIEW, MediaStore.ACTION_REVIEW, "com.android.camera.action.REVIEW")

/** 주소는 화면의 상태와 함께 저장된다. 수십만 자면 시스템에 넘기지 못해 앱이 죽는다. */
private const val MAX_ADDRESS = 8_000
