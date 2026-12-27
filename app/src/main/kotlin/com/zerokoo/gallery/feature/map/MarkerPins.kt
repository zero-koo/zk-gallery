package com.zerokoo.gallery.feature.map

import android.animation.ValueAnimator
import androidx.core.animation.doOnEnd
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.zerokoo.gallery.data.model.PlaceCluster
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.IEEErem

/**
 * 지도 위의 핀. 묶음이 나뉘면 앞의 핀이 있던 자리에서 퍼지고, 합쳐지면 새 핀의 자리로 모인 뒤 사라진다.
 * 대표 사진은 한 단계에서 한 묶음에만 있으므로, 대표 사진이 같으면 같은 핀으로 보고 옮긴다. 메인 스레드에서만 쓴다.
 */
class MarkerPins(
    private val map: GoogleMap,
    private val pictures: PinPictures,
    private val scope: CoroutineScope,
    /** 낭독기가 핀에서 읽을 글. */
    private val describe: (PlaceCluster) -> String,
    private val onPick: (PlaceCluster) -> Unit,
    private val onPickNothing: () -> Unit,
) {
    private class Shown(
        val marker: Marker,
        var cluster: PlaceCluster,
        var look: PinLook,
        var shape: PinShape,
    ) {
        var loading: Job? = null
    }

    private class Move(
        val marker: Marker,
        val to: LatLng,
        val leaving: Boolean,
    ) {
        val from: LatLng = marker.position
    }

    private class Touched(
        val photoId: Long,
        val onPin: Boolean,
    )

    private val shown = HashMap<Long, Shown>()

    /** 합쳐진 핀의 자리로 모이는 동안에만 있다. */
    private val leaving = HashMap<Long, Shown>()
    private var last: Pins? = null
    private var moving: ValueAnimator? = null

    /** 손이 닿았을 때 가장 가깝던 핀. */
    private var touched: Touched? = null

    init {
        map.setOnMarkerClickListener { marker ->
            tapped(marker.tag as? Long)
            // 구글 지도의 말풍선과 가운데로 옮기기를 쓰지 않는다.
            true
        }
        map.setOnMapClickListener { tapped(null) }
    }

    /**
     * 손이 지도에 닿았을 때 가장 가까운 핀을 기억한다. 겹쳤으면 위에 보이는 것이다. 구글 지도는 누른 곳 둘레의 핀 가운데 [Marker.getZIndex] 가 가장 높은 것을 알려서,
     * 작은 핀을 눌러도 옆의 큰 핀이 골라지고 누른 핀은 커진 핀에 덮인다. 늦게 보면 핀이 이미 옮겨 가 있다.
     */
    fun touch(
        x: Int,
        y: Int,
    ) {
        val distances =
            (shown + leaving).mapValues { (_, pin) ->
                val tip = map.projection.toScreenLocation(pin.marker.position)
                pin.shape.distanceTo(x - tip.x, y - tip.y)
            }
        val nearest =
            distances.entries.minWithOrNull(compareBy({ it.value }, { -(shown[it.key] ?: leaving.getValue(it.key)).marker.zIndex }))
        touched = nearest?.let { (id, distance) -> Touched(id, onPin = distance == 0f) }
    }

    /** 누르지 않고 지도를 움직였다. */
    fun forgetTouch() {
        touched = null
    }

    /**
     * [clicked] 는 구글 지도가 고른 핀이고, 빈 곳을 눌렀다고 보면 null 이다. 낭독기로 누르면 손이 닿지 않아 이것만 온다.
     * 핀이 그사이 합쳐졌으면 합쳐진 묶음을 고른다.
     */
    private fun tapped(clicked: Long?) {
        val id = touched?.takeIf { it.onPin || clicked != null }?.photoId ?: clicked
        touched = null
        val pins = last
        val cluster = id?.let { pins?.all?.containing(it, pins.level) }
        if (cluster == null) onPickNothing() else onPick(cluster)
    }

    suspend fun show(
        pins: Pins,
        selectedPhotoId: Long?,
    ) {
        val looks = pins.shown.associate { it.cover.mediaStoreId to PinLook(it, it.cover.mediaStoreId == selectedPhotoId) }
        val changed = looks.filter { (id, look) -> shown[id]?.look != look }.mapValues { (_, look) -> pictures.now(look) }

        moving?.end()
        val before = last?.takeIf { it.level != pins.level }
        val moves = mutableListOf<Move>()
        val gone = shown.keys - looks.keys
        val old = HashMap(shown)
        gone.forEach { id ->
            val pin = checkNotNull(shown.remove(id))
            pin.loading?.cancel()
            val into = before?.let { pins.all.containing(id, pins.level) }
            if (into == null) {
                pin.marker.remove()
            } else {
                leaving[id] = pin
                moves += Move(pin.marker, into.position, leaving = true)
            }
        }
        pins.shown.forEach { cluster ->
            val id = cluster.cover.mediaStoreId
            val pin =
                shown.getOrPut(id) {
                    val from = before?.all?.containing(id, before.level)?.let { old[it.cover.mediaStoreId]?.marker?.position }
                    val picture = changed.getValue(id).first
                    Shown(add(cluster, from ?: cluster.position, picture), cluster, looks.getValue(id), picture.shape)
                }
            pin.cluster = cluster
            pin.look = looks.getValue(id)
            changed[id]?.let { (picture, whole) -> pin.dress(picture, whole) }
            if (pin.marker.position != cluster.position) moves += Move(pin.marker, cluster.position, leaving = false)
        }
        last = pins
        move(moves)
    }

    private fun add(
        cluster: PlaceCluster,
        at: LatLng,
        picture: PinPicture,
    ): Marker =
        checkNotNull(
            map.addMarker(MarkerOptions().position(at).icon(BitmapDescriptorFactory.fromBitmap(picture.bitmap)).anchor(0.5f, picture.tip)),
        ).apply { tag = cluster.cover.mediaStoreId }

    private fun Shown.dress(
        picture: PinPicture,
        whole: Boolean,
    ) {
        loading?.cancel()
        wear(picture)
        marker.title = describe(cluster)
        // 장수가 같은 핀이 겹쳐도 어느 것이 위인지 정해져 있게 한다.
        marker.zIndex = if (look.selected) Float.MAX_VALUE else cluster.count + look.photoId % Z_STEPS / Z_STEPS.toFloat()
        val look = look
        loading = if (whole) null else scope.launch { pictures.whole(look)?.let { wear(it) } }
    }

    private fun Shown.wear(picture: PinPicture) {
        shape = picture.shape
        marker.setIcon(BitmapDescriptorFactory.fromBitmap(picture.bitmap))
        marker.setAnchor(0.5f, picture.tip)
    }

    private fun move(moves: List<Move>) {
        if (moves.isEmpty()) return
        moving =
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = MOVE_MILLIS
                addUpdateListener { moves.forEach { move -> move.marker.position = between(move.from, move.to, it.animatedFraction) } }
                doOnEnd {
                    moves.forEach { move -> if (move.leaving) move.marker.remove() else move.marker.position = move.to }
                    leaving.clear()
                    moving = null
                }
                start()
            }
    }

    /** 지도를 닫을 때. 핀은 지도와 함께 없어진다. */
    fun stop() {
        moving?.cancel()
    }

    private companion object {
        const val MOVE_MILLIS = 220L
        const val Z_STEPS = 64
    }
}

internal val PlaceCluster.position get() = LatLng(latitude, longitude)

private const val FULL_TURN = 360.0

/** 날짜 변경선을 넘는 길이 더 가까우면 넘어간다. */
private fun between(
    from: LatLng,
    to: LatLng,
    fraction: Float,
): LatLng {
    val east = (to.longitude - from.longitude).IEEErem(FULL_TURN)
    return LatLng(from.latitude + (to.latitude - from.latitude) * fraction, from.longitude + east * fraction)
}
