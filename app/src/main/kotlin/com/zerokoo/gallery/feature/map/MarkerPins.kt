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
    onPick: (PlaceCluster) -> Unit,
) {
    private class Shown(
        val marker: Marker,
        var cluster: PlaceCluster,
        var look: PinLook,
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

    private val shown = HashMap<Long, Shown>()
    private var last: Pins? = null
    private var moving: ValueAnimator? = null

    init {
        map.setOnMarkerClickListener { marker ->
            shown[marker.tag]?.let { onPick(it.cluster) }
            // 구글 지도의 말풍선과 가운데로 옮기기를 쓰지 않는다.
            true
        }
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
        val leaving = shown.keys - looks.keys
        val old = HashMap(shown)
        leaving.forEach { id ->
            val pin = shown.remove(id)!!
            pin.loading?.cancel()
            val into = if (before == null) null else pins.all.containing(id, pins.level)
            if (into == null) pin.marker.remove() else moves += Move(pin.marker, into.position, leaving = true)
        }
        pins.shown.forEach { cluster ->
            val id = cluster.cover.mediaStoreId
            val pin =
                shown.getOrPut(id) {
                    val from = before?.all?.containing(id, before.level)?.let { old[it.cover.mediaStoreId]?.marker?.position }
                    Shown(add(cluster, from ?: cluster.position, changed.getValue(id).first), cluster, looks.getValue(id))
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
        marker.wear(picture)
        marker.title = describe(cluster)
        marker.zIndex = if (look.selected) Float.MAX_VALUE else cluster.count.toFloat()
        val look = look
        loading = if (whole) null else scope.launch { pictures.whole(look)?.let { marker.wear(it) } }
    }

    private fun Marker.wear(picture: PinPicture) {
        setIcon(BitmapDescriptorFactory.fromBitmap(picture.bitmap))
        setAnchor(0.5f, picture.tip)
    }

    private fun move(moves: List<Move>) {
        if (moves.isEmpty()) return
        moving =
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = MOVE_MILLIS
                addUpdateListener { moves.forEach { move -> move.marker.position = between(move.from, move.to, it.animatedFraction) } }
                doOnEnd {
                    moves.forEach { move -> if (move.leaving) move.marker.remove() else move.marker.position = move.to }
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
    }
}

internal val PlaceCluster.position get() = LatLng(latitude, longitude)

/** 날짜 변경선을 넘는 길이 더 가까우면 넘어간다. */
private fun between(
    from: LatLng,
    to: LatLng,
    fraction: Float,
): LatLng {
    val east =
        (to.longitude - from.longitude).let {
            if (it > 180) {
                it - 360
            } else if (it < -180) {
                it + 360
            } else {
                it
            }
        }
    return LatLng(from.latitude + (to.latitude - from.latitude) * fraction, from.longitude + east * fraction)
}
