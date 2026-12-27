package com.zerokoo.gallery.feature.viewer

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.center
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.toOffset
import androidx.compose.ui.unit.toSize
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.image.PhotoDecoder
import com.zerokoo.gallery.core.image.PhotoPart
import com.zerokoo.gallery.core.ui.sharedPhoto
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import java.io.IOException

/** 양옆에 미리 읽어 두는 사진의 긴 변. */
private const val NEIGHBOR_PX = 1024

private sealed interface Picture {
    data object Loading : Picture

    /** [source] 가 null 이면 원본을 아직 읽지 못해 기기의 작은 그림을 보이는 것이다. */
    class Shown(
        val bitmap: Bitmap,
        val source: IntSize?,
    ) : Picture

    data object Broken : Picture
}

/** 한 장. [version] 이 달라지면 같은 주소라도 다시 읽는다. [isCurrent] 가 아니면 옆에서 기다리는 장이라 작게 읽는다. [gridId] 는 격자의 칸과 이어 움직일 사진의 번호다. */
@Composable
fun PhotoPage(
    uri: Uri,
    description: String,
    isCurrent: Boolean,
    decoder: PhotoDecoder,
    tapLabel: String,
    onTap: () -> Unit,
    onClosing: (Boolean) -> Unit,
    onClose: () -> Unit,
    version: Long = 0L,
    gridId: Long? = null,
) = BoxWithConstraints(Modifier.fillMaxSize().clipToBounds(), contentAlignment = Alignment.Center) {
    val screen = IntSize(constraints.maxWidth, constraints.maxHeight)
    val zoom = rememberSaveable(saver = ZoomState.Saver) { ZoomState() }
    var pulled by remember { mutableStateOf(Offset.Zero) }
    val scope = rememberCoroutineScope()
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnClosing by rememberUpdatedState(onClosing)
    val currentOnClose by rememberUpdatedState(onClose)

    val picture = rememberPicture(uri, version, decoder, if (isCurrent) screen else IntSize(NEIGHBOR_PX, NEIGHBOR_PX))
    val shown = picture as? Picture.Shown
    val source = shown?.source
    LaunchedEffect(screen, source) { source?.let { zoom.fit(screen.toSize(), it) } }
    val canZoom by rememberUpdatedState(source != null)

    // 손을 대면 미끄러지던 것은 멈추지만, 제자리로 돌아가거나 커지던 것은 다시 끌 때까지 이어진다.
    var fling by remember { mutableStateOf<Job?>(null) }
    var settling by remember { mutableStateOf<Job?>(null) }

    fun settle(zooming: suspend () -> Unit) {
        settling?.cancel()
        settling =
            scope.launch {
                launch { zooming() }
                val from = pulled
                if (from != Offset.Zero) animate(1f, 0f) { left, _ -> pulled = from * left }
            }
    }
    LaunchedEffect(isCurrent) {
        if (!isCurrent) {
            settling?.cancel()
            pulled = Offset.Zero
            zoom.reset()
        }
    }
    // 끄는 중에 사진이 지워지면 이 장이 안내로 바뀌어 손을 떼는 것을 보지 못한다.
    DisposableEffect(Unit) { onDispose { if (pulled != Offset.Zero) currentOnClosing(false) } }

    val heldPart = remember(uri, version) { Held<PhotoPart?>(null) { it?.bitmap } }
    val part = heldPart.currentToDraw()
    val needsPart = zoom.sharpPart != null
    LaunchedEffect(uri, version, needsPart) {
        if (needsPart) {
            decoder.parts(uri, snapshotFlow { zoom.sharpPart }.filterNotNull()).collect(heldPart::replace)
        } else {
            heldPart.replace(null)
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .fillMaxSize()
                .semantics {
                    if (gridId != null) testTag = "viewer-photo-$gridId"
                    contentDescription = description
                    role = Role.Image
                    onClick(tapLabel) {
                        currentOnTap()
                        true
                    }
                }.pointerInput(Unit) {
                    fun release(velocity: Velocity) {
                        currentOnClosing(false)
                        settle(zoom::settle)
                        if (zoom.isZoomed) fling = scope.launch { zoom.fling(velocity) }
                    }
                    detectPhotoGestures(
                        zoom = zoom,
                        onTouch = { fling?.cancel() },
                        onGrab = { settling?.cancel() },
                        onClosing = { by ->
                            currentOnClosing(true)
                            pulled += by
                        },
                        onClose = { velocity ->
                            if (pulled.y + velocity * 0.2f > size.height / 6) currentOnClose() else release(Velocity.Zero)
                        },
                        onRelease = ::release,
                    )
                }.pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { currentOnTap() },
                        onDoubleTap = { at ->
                            val from = at - size.center.toOffset()
                            if (canZoom) settle { zoom.toggle(from) }
                        },
                    )
                },
    ) {
        if (picture == Picture.Broken) {
            Icon(painterResource(R.drawable.ic_broken_image), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (shown != null) {
            Box(
                Modifier
                    .absoluteOffset { pulled.round() }
                    .graphicsLayer {
                        scaleX = zoom.scale
                        scaleY = zoom.scale
                        translationX = zoom.offset.x
                        translationY = zoom.offset.y
                    }.then(if (isCurrent && gridId != null) Modifier.sharedPhoto(gridId, isOneImage = part == null) else Modifier)
                    .aspectRatio(shown.bitmap.width.toFloat() / shown.bitmap.height)
                    .clipToBounds()
                    .drawBehind {
                        drawFilling(shown.bitmap)
                        part?.let { draw(it) }
                    },
            )
        }
    }
}

/**
 * 읽는 동안 앞서 보이던 그림을 남긴다. 처음에는 기기의 작은 그림부터 보인다.
 * 읽지 못한 사진은 고쳐지거나 멀리 넘겼다 돌아오기 전까지 다시 읽지 않는다.
 */
@Composable
private fun rememberPicture(
    uri: Uri,
    version: Long,
    decoder: PhotoDecoder,
    bounds: IntSize,
): Picture {
    val held = remember(uri, version) { Held<Picture>(Picture.Loading) { (it as? Picture.Shown)?.bitmap } }
    val picture = held.currentToDraw()
    LaunchedEffect(uri, version, bounds) {
        if (held.current == Picture.Broken) return@LaunchedEffect
        if (held.current == Picture.Loading) {
            decoder.preview(uri)?.let { held.replace(Picture.Shown(it, source = null)) }
        }
        held.replace(
            try {
                decoder.whole(uri, bounds).let { Picture.Shown(it.bitmap, it.source) }
            } catch (_: IOException) {
                Picture.Broken
            },
        )
    }
    return picture
}

/** 그림의 자리 하나. 바뀌거나 지나온 그림은 바로 놓는다. GC 를 기다리면 빠르게 넘기는 동안 수십 장이 쌓인다. */
private class Held<T>(
    first: T,
    private val bitmapOf: (T) -> Bitmap?,
) {
    var current by mutableStateOf(first)
        private set
    private var onScreen = first

    /** 화면이 잠깐 멈추면 한 프레임에 여러 번 바뀐다. 그 사이의 것은 그려지지 않아 [currentToDraw] 가 모르므로 여기서 놓는다. */
    fun replace(next: T) {
        if (current !== onScreen) letGo(current)
        current = next
    }

    /** 그려진 그림은 아직 화면에 있어, 다음 것이 자리를 넘겨받은 뒤에 놓는다. */
    @Composable
    fun currentToDraw(): T {
        val now = current
        DisposableEffect(this, now) {
            onScreen = now
            onDispose { letGo(now) }
        }
        // 떠나기 바로 전에 와서 그려지지 않은 것도 놓는다.
        DisposableEffect(this) { onDispose { letGo(current) } }
        return now
    }

    private fun letGo(value: T) {
        bitmapOf(value)?.recycle()
    }
}

/** 비율을 지키며 가득 채운다. 격자의 칸에서 커지는 동안에는 칸처럼 잘려 보인다. */
private fun DrawScope.drawFilling(bitmap: Bitmap) {
    val scale = maxOf(size.width / bitmap.width, size.height / bitmap.height)
    val filled = Size(bitmap.width * scale, bitmap.height * scale)
    drawInto(bitmap, Rect(Offset((size.width - filled.width) / 2, (size.height - filled.height) / 2), filled))
}

private fun DrawScope.draw(part: PhotoPart) {
    val area = part.area
    drawInto(
        part.bitmap,
        Rect(area.left * size.width, area.top * size.height, area.right * size.width, area.bottom * size.height),
    )
}

/** drawImage 에 자리를 바로 주면 정수로 맞춰져, 크게 볼 때 어긋난다. */
private fun DrawScope.drawInto(
    bitmap: Bitmap,
    area: Rect,
) = withTransform({
    translate(area.left, area.top)
    scale(area.width / bitmap.width, area.height / bitmap.height, pivot = Offset.Zero)
}) {
    drawImage(bitmap.asImageBitmap(), filterQuality = FilterQuality.Medium)
}
