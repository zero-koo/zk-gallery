package com.zerokoo.gallery.feature.map

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Point
import android.graphics.Rect
import android.os.Bundle
import android.view.MotionEvent
import android.view.SurfaceView
import android.view.TextureView
import android.view.ViewGroup
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.descendants
import androidx.core.view.doOnLayout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.GoogleMap.OnCameraMoveStartedListener.REASON_GESTURE
import com.google.android.gms.maps.GoogleMapOptions
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.MapColorScheme
import com.google.android.gms.maps.model.MapStyleOptions
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.ui.LocalIsCovered
import com.zerokoo.gallery.core.ui.glass.LocalMapSight
import com.zerokoo.gallery.data.model.MapArea
import com.zerokoo.gallery.data.model.PlaceCluster
import com.zerokoo.gallery.data.model.PlaceClusters
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.pow

/** 핀을 더 찾아 둘 화면 밖의 둘레. 핀 하나의 높이다. */
private val Around = 120.dp

/** 처음 보일 때 핀과 화면 끝 사이. */
private val StartMargin = 64.dp

/** 핀은 가리키는 곳의 위로 선다. 맨 위의 핀이 이름표에 가리지 않게 [StartMargin] 에 이만큼 더 비운다. */
private val PinRise = 56.dp

/** 보이는 자리가 좁으면 [StartMargin] 대신 그 너비를 이것으로 나눈 만큼만 둔다. */
private const val START_MARGIN_AT_MOST = 4

/** 한곳에서만 찍었어도 이보다 가까이에서 시작하지 않는다. 동네가 보이는 크기다. */
private const val START_MAX_ZOOM = 15f

/** 이만큼 기다려도 지도의 그림을 다 받지 못하면 알린다. */
private const val SLOW_MILLIS = 6_000L

/** 지도와 핀을 그리는 데 드는 것. */
class MapDrawing(
    val pins: Pins?,
    val selected: PlaceCluster?,
    /** 처음에 보일 영역. 찍은 곳을 읽는 동안 넓어지면, 사용자가 지도를 움직이기 전까지는 다시 맞춘다. */
    val start: MapArea,
    /** 메뉴와 판이 가리는 둘레. 구글의 로고가 이만큼 비켜선다. */
    val covered: PaddingValues,
    val words: PinWords,
    val events: MapEvents,
)

/** 핀에 적는 장수와, 낭독기가 핀에서 읽는 글. */
class PinWords(
    val label: (count: Int) -> String,
    val describe: (PlaceCluster) -> String,
)

/** 지도가 알리는 것. */
class MapEvents(
    val onMove: (Viewport) -> Unit,
    val onPick: (PlaceCluster) -> Unit,
    val onPickNothing: () -> Unit,
    /** 지도의 그림을 다 받았는지. 인터넷이 없으면 얼마 뒤에 거짓이 온다. */
    val onDrawn: (Boolean) -> Unit,
)

/** 지도를 그리는 부품. 시험에서는 구글 지도 대신 가짜를 둔다. */
typealias MapCanvas = @Composable (MapDrawing, Modifier) -> Unit

/** 구글 지도. 이 부품을 두는 순간부터 구글과 연결된다. */
@Composable
fun GoogleMapCanvas(
    drawing: MapDrawing,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val direction = LocalLayoutDirection.current
    val now by rememberUpdatedState(drawing)
    // 사용자가 움직인 뒤의 자리. 전체 화면을 보고 돌아오거나 화면이 다시 만들어지면 여기서 이어 본다.
    var moved by rememberSaveable { mutableStateOf<CameraPosition?>(null) }
    // 전체 화면 뒤에 지도를 쥐고 있지 않는다.
    if (LocalIsCovered.current) return
    val view = remember(context) { TouchedMapView(context, mapOptions(context, moved, dark)) }
    KeepInStep(view)
    AndroidView({ view }, modifier)
    val sight = LocalMapSight.current
    LaunchedEffect(view) {
        val map = view.awaitMap()
        sight.isSeen = view.drawsInWindow()
        map.setMapStyle(MapStyleOptions.loadRawResourceStyle(context, if (dark) R.raw.map_dark else R.raw.map_light))
        MapOnScreen(view, map, direction, now = { now }, resumedAt = moved?.target) { moved = it }.run()
    }
}

/** 손이 닿은 자리를 지도보다 먼저 알린다. */
@SuppressLint("ViewConstructor") // XML 에서 쓰지 않고 코드로만 만든다.
private class TouchedMapView(
    context: Context,
    options: GoogleMapOptions,
) : MapView(context, options) {
    var onTouch: (x: Int, y: Int) -> Unit = { _, _ -> }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) onTouch(event.x.toInt(), event.y.toInt())
        return super.dispatchTouchEvent(event)
    }
}

private fun mapOptions(
    context: Context,
    camera: CameraPosition?,
    dark: Boolean,
) = GoogleMapOptions()
    .camera(camera ?: CameraPosition.fromLatLngZoom(LatLng(0.0, 0.0), 0f))
    // 다크는 우리의 스타일로 그린다. 두 번 어두워지지 않게 늘 밝은 쪽을 고른다.
    .mapColorScheme(MapColorScheme.LIGHT)
    .backgroundColor(context.getColor(if (dark) R.color.map_background_dark else R.color.map_background_light))
    .mapToolbarEnabled(false)
    // 핀은 늘 아래를 가리키고, 보이는 영역은 늘 네모다.
    .rotateGesturesEnabled(false)
    .tiltGesturesEnabled(false)

/** 메뉴와 판이 바뀌어도 보이는 곳의 가운데에 둘 것. */
private sealed interface Aim {
    /** 아직 사용자가 움직이지 않았다. 모든 핀을 보인다. */
    data object Everywhere : Aim

    /** 전에 보던 자리에서 이어 본다. 판이 조금 늦게 열려도 이 자리를 지킨다. */
    data class Resumed(
        val place: LatLng,
    ) : Aim

    /** 방금 고른 핀. 판이 열려 보이는 자리가 줄거나, 확대가 바뀌던 중이라 묶음이 나뉘고 합쳐지면 그 가운데로 옮긴다. */
    data object Picked : Aim

    /** 사용자가 지도를 움직였다. 보던 그림을 그대로 둔다. */
    data object Free : Aim
}

private class MapOnScreen(
    private val view: TouchedMapView,
    private val map: GoogleMap,
    private val direction: LayoutDirection,
    private val now: () -> MapDrawing,
    resumedAt: LatLng?,
    private val onTouched: (CameraPosition) -> Unit,
) {
    private val density = Density(view.context)
    private val stops = Channel<Unit>(Channel.CONFLATED)

    private var aim = resumedAt?.let(Aim::Resumed) ?: Aim.Everywhere
    private var hadPick = false
    private var lastCovered = Rect()

    suspend fun run() =
        coroutineScope {
            map.isIndoorEnabled = false
            val words = now().words
            val pictures = PinPictures(view.context, words.label)
            val pins = MarkerPins(map, pictures, this, words.describe, ::pick) { now().events.onPickNothing() }
            listen(pins)
            launch { snapshotFlow { now().covered.toRect() }.collect(::makeRoom) }
            launch { snapshotFlow { now().selected?.position }.collect { if (aim == Aim.Picked) goToSelected() } }
            launch { snapshotFlow { now().start }.collect { if (aim == Aim.Everywhere) showAll(it) } }
            // 인터넷이 없으면 한 번도 멈췄다고 알리지 않을 수 있어, 열자마자 한 번 본다.
            stops.trySend(Unit)
            launch { stops.receiveAsFlow().collectLatest { watchDrawing() } }

            try {
                snapshotFlow { now().pins to now().selected?.cover?.mediaStoreId }.conflate().collect { (shown, selected) ->
                    if (shown != null) pins.show(shown, selected)
                }
            } finally {
                pins.stop()
            }
        }

    private fun listen(pins: MarkerPins) {
        view.onTouch = pins::touch
        map.setOnCameraMoveStartedListener { reason ->
            if (reason == REASON_GESTURE) {
                aim = Aim.Free
                pins.forgetTouch()
            }
        }
        map.setOnCameraMoveListener { tellMove() }
        map.setOnCameraIdleListener {
            tellMove()
            if (aim != Aim.Everywhere) {
                val center = (aim as? Aim.Resumed)?.place ?: map.projection.fromScreenLocation(centerOf(lastCovered))
                onTouched(CameraPosition.fromLatLngZoom(center, map.cameraPosition.zoom))
            }
            stops.trySend(Unit)
        }
    }

    private fun pick(cluster: PlaceCluster) {
        aim = Aim.Picked
        now().events.onPick(cluster)
        // 이미 고른 핀이면 보이는 자리도 고른 묶음도 바뀌지 않는다.
        if (cluster == now().selected) goToSelected()
    }

    private fun tellMove() = now().events.onMove(viewport())

    private fun viewport(): Viewport {
        val zoom = map.cameraPosition.zoom
        val around = with(density) { Around.roundToPx() }
        val topLeft = map.projection.fromScreenLocation(Point(-around, -around))
        val bottomRight = map.projection.fromScreenLocation(Point(view.width + around, view.height + around))
        // 온 세계가 화면보다 좁으면 양 끝의 경도로는 영역을 알 수 없다.
        val worldPx = PlaceClusters.WORLD_DP * density.density * 2.0.pow(zoom.toDouble())
        val wholeWorld = view.width + around * 2 >= worldPx
        return Viewport(
            MapArea(
                south = bottomRight.latitude,
                west = if (wholeWorld) -180.0 else topLeft.longitude,
                north = topLeft.latitude,
                east = if (wholeWorld) 180.0 else bottomRight.longitude,
            ),
            PlaceClusters.levelOf(zoom),
        )
    }

    private fun showAll(area: MapArea) {
        val covered = now().covered.toRect()
        val rise = with(density) { PinRise.roundToPx() }
        val room = minOf(view.width - covered.left - covered.right, view.height - covered.top - covered.bottom - rise)
        val margin = minOf(with(density) { StartMargin.roundToPx() }, room / START_MARGIN_AT_MOST).coerceAtLeast(0)
        val bounds = LatLngBounds(LatLng(area.south, area.west), LatLng(area.north, area.east))
        map.setPadding(covered.left, covered.top + rise, covered.right, covered.bottom)
        map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, margin))
        if (map.cameraPosition.zoom > START_MAX_ZOOM) map.moveCamera(CameraUpdateFactory.zoomTo(START_MAX_ZOOM))
        coverInPlace(covered)
        tellMove()
    }

    private fun goToSelected() {
        val place = now().selected?.position ?: return
        // 옮겨 가는 도중에 접거나 전체 화면을 열어도 돌아오면 고른 핀이 가운데다.
        onTouched(CameraPosition.fromLatLngZoom(place, map.cameraPosition.zoom))
        map.animateCamera(CameraUpdateFactory.newLatLng(place))
    }

    /** 메뉴와 판이 바뀔 때. */
    private fun makeRoom(covered: Rect) {
        val hasPick = now().selected != null
        if (hadPick && !hasPick) aim = Aim.Free
        hadPick = hasPick
        when (val aim = aim) {
            is Aim.Resumed -> {
                cover(covered)
                moveToCenter(aim.place)
            }

            Aim.Picked -> {
                coverInPlace(covered)
                goToSelected()
            }

            Aim.Everywhere, Aim.Free -> {
                coverInPlace(covered)
            }
        }
    }

    /** 보던 그림을 그대로 두고 가린 둘레만 바꾼다. */
    private fun coverInPlace(covered: Rect) {
        val under = map.projection.fromScreenLocation(centerOf(covered))
        cover(covered)
        moveToCenter(under)
    }

    /** Play 서비스가 옛것이면 가린 둘레를 바꾼 뒤 카메라가 움직일 때 그림이 따라온다. 같은 자리로는 움직이지 않으므로 한 픽셀 밀었다 온다. */
    private fun moveToCenter(place: LatLng) {
        map.moveCamera(CameraUpdateFactory.scrollBy(1f, 0f))
        map.moveCamera(CameraUpdateFactory.newLatLng(place))
    }

    private fun centerOf(covered: Rect) =
        Point((covered.left + view.width - covered.right) / 2, (covered.top + view.height - covered.bottom) / 2)

    private fun cover(covered: Rect) {
        lastCovered = covered
        map.setPadding(covered.left, covered.top, covered.right, covered.bottom)
    }

    private suspend fun watchDrawing() {
        val drawn = CompletableDeferred<Unit>()
        map.setOnMapLoadedCallback { drawn.complete(Unit) }
        if (withTimeoutOrNull(SLOW_MILLIS) { drawn.await() } == null) {
            now().events.onDrawn(false)
            drawn.await()
        }
        now().events.onDrawn(true)
    }

    private fun PaddingValues.toRect() =
        with(density) {
            Rect(
                calculateLeftPadding(direction).roundToPx(),
                calculateTopPadding().roundToPx(),
                calculateRightPadding(direction).roundToPx(),
                calculateBottomPadding().roundToPx(),
            )
        }
}

/** 크기가 정해진 뒤의 지도. */
private suspend fun MapView.awaitMap(): GoogleMap {
    val map = suspendCancellableCoroutine { waiting -> getMapAsync { if (waiting.isActive) waiting.resume(it) } }
    suspendCancellableCoroutine { waiting -> doOnLayout { if (waiting.isActive) waiting.resume(Unit) } }
    return map
}

/** 지도가 앱의 창에 그려지는지. `SurfaceView` 는 창 뒤의 다른 층에 그려서 앱이 담으면 비어 있다. */
internal fun ViewGroup.drawsInWindow() = descendants.any { it is TextureView } && descendants.none { it is SurfaceView }

/** [MapView] 는 화면이 뜨고 멈추는 것을 스스로 알지 못한다. 화면에서 빠질 때 끝까지 닫지 않으면 액티비티를 붙잡는다. */
@Composable
private fun KeepInStep(view: MapView) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(view, lifecycle) {
        var at = Lifecycle.State.INITIALIZED
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_CREATE -> view.onCreate(Bundle())
                    Lifecycle.Event.ON_START -> view.onStart()
                    Lifecycle.Event.ON_RESUME -> view.onResume()
                    Lifecycle.Event.ON_PAUSE -> view.onPause()
                    Lifecycle.Event.ON_STOP -> view.onStop()
                    Lifecycle.Event.ON_DESTROY -> view.onDestroy()
                    Lifecycle.Event.ON_ANY -> Unit
                }
                at = event.targetState
            }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (at == Lifecycle.State.RESUMED) view.onPause()
            if (at >= Lifecycle.State.STARTED) view.onStop()
            if (at >= Lifecycle.State.CREATED) view.onDestroy()
        }
    }
}
