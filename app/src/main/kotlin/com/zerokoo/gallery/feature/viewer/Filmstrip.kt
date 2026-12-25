package com.zerokoo.gallery.feature.viewer

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.calculateTargetValue
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.DragScope
import androidx.compose.foundation.gestures.DraggableState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import coil3.SingletonImageLoader
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.common.ScreenWidth
import com.zerokoo.gallery.core.image.thumbnailAtHand
import com.zerokoo.gallery.core.ui.ThumbnailImage
import com.zerokoo.gallery.core.ui.currentScreenWidth
import com.zerokoo.gallery.core.ui.glass.Backdrop
import com.zerokoo.gallery.core.ui.glass.Glass
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.model.contentUri
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sign

private val PhotoHeight = 48.dp
private val PhotoWidth = 33.dp
private val SeenWidth = 50.dp
private val SeenMargin = 5.dp
private val Padding = 7.dp
private val Radius = 22.dp
private val RingWidth = 2.dp

/** 이웃한 두 사진의 가운데 사이. */
private val Step = PhotoWidth + 3.dp

/** 보고 있는 사진이 커서 그 옆이 더 밀리는 만큼. */
private val SeenPush = (SeenWidth - PhotoWidth) / 2 + SeenMargin

/** 보고 있는 사진에서 [away] 장 떨어진 사진의 가운데. */
private fun centerOf(away: Float): Dp = Step * away + SeenPush * away.coerceIn(-1f, 1f)

/** 넘기는 도중이면 두 사진의 사이다. */
private val PagerState.place get() = currentPage + currentPageOffsetFraction

/**
 * 앞뒤 사진을 이은 띠. 보고 있는 사진이 늘 가운데다. 누르거나 밀면 그 사진으로 간다.
 * 자리를 따로 두지 않고 [pager] 의 자리로 놓는다. 넘기는 도중에도 큰 사진과 어긋나지 않는다.
 * [describe] 는 낭독기가 읽을 글이다. 사진마다 읽지 않고 띠 하나를 올리고 내려 옮겨 간다.
 */
@Composable
fun Filmstrip(
    pages: List<ViewerPage>,
    pager: PagerState,
    backdrop: Backdrop,
    describe: (GridPhoto?) -> String,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val step = with(LocalDensity.current) { Step.toPx() }
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val longest = if (currentScreenWidth() == ScreenWidth.Wide) 506.dp else 326.dp
    val width = minOf(longest, (centerOf(pages.lastIndex.toFloat()) + PhotoWidth / 2 + Padding) * 2)
    val reach = ceil(longest / Step / 2).toInt()
    val near by remember(pager, reach) { derivedStateOf { pager.currentPage - reach..pager.currentPage + reach } }
    val first = near.first.coerceAtLeast(0)
    val name = stringResource(R.string.filmstrip)

    Glass(backdrop, Radius, modifier) {
        Layout(
            content = {
                for (i in first..near.last.coerceAtMost(pages.lastIndex)) {
                    key(pages[i].id) { StripPhoto(pages[i].photo, seen = { 1 - abs(i - pager.place).coerceAtMost(1f) }) }
                }
            },
            modifier =
                Modifier
                    .widthIn(max = width)
                    .height(PhotoHeight + Padding * 2)
                    .clip(RoundedCornerShape(Radius))
                    .draggable(
                        state = remember(pager, step) { StripDrag(pager, step) },
                        orientation = Orientation.Horizontal,
                        reverseDirection = !isRtl,
                        onDragStopped = { velocity ->
                            pager
                                .glideTo(
                                    { exponentialDecay<Float>().calculateTargetValue(it, velocity / step) },
                                    velocity / step,
                                )
                        },
                    ).pointerInput(pager, isRtl) {
                        detectTapGestures { at ->
                            val tapped = (at.x - size.width / 2) * if (isRtl) -1 else 1
                            val away = { i: Int -> abs(centerOf(i - pager.place).toPx() - tapped) }
                            (0 until pager.pageCount)
                                .let { it.first.coerceAtLeast(pager.currentPage - reach)..it.last.coerceAtMost(pager.currentPage + reach) }
                                .minByOrNull(away)
                                ?.let { scope.launch { pager.glideTo({ _ -> it.toFloat() }) } }
                        }
                    }.clearAndSetSemantics {
                        contentDescription = name
                        val last = pages.lastIndex
                        val seen = pager.currentPage.coerceAtMost(last)
                        stateDescription = describe(pages[seen].photo)
                        progressBarRangeInfo = ProgressBarRangeInfo(seen.toFloat(), 0f..last.toFloat(), steps = (last - 1).coerceAtLeast(0))
                        setProgress { to ->
                            scope.launch { pager.glideTo({ _ -> to.atLeastOneFrom(pager.currentPage) }) }
                            true
                        }
                    },
        ) { photos, constraints ->
            val place = pager.place
            val height = PhotoHeight.roundToPx()
            val placed =
                photos.mapIndexed { i, photo ->
                    val away = first + i - place
                    val photoWidth = lerp(SeenWidth, PhotoWidth, abs(away).coerceAtMost(1f)).roundToPx()
                    centerOf(away).toPx() to photo.measure(Constraints.fixed(photoWidth, height))
                }
            val stripWidth = constraints.constrainWidth(width.roundToPx())
            layout(stripWidth, constraints.minHeight) {
                placed.forEach { (center, photo) ->
                    photo.placeRelative((stripWidth / 2 + center - photo.width / 2f).roundToInt(), Padding.roundToPx())
                }
            }
        }
    }
}

/** [seen] 은 보고 있는 사진이면 1, 한 장 넘게 떨어졌으면 0 이다. */
@Composable
private fun StripPhoto(
    photo: GridPhoto?,
    seen: () -> Float,
) = Box(
    Modifier
        .drawBehind {
            val ring = RingWidth.toPx()
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(-ring, -ring),
                size = Size(size.width + ring * 2, size.height + ring * 2),
                cornerRadius = CornerRadius(radius(seen()).toPx() + ring),
                alpha = seen(),
            )
        }.graphicsLayer {
            shape = RoundedCornerShape(radius(seen()))
            clip = true
        },
) {
    if (photo == null) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer))
    } else {
        val loader = SingletonImageLoader.get(LocalContext.current)
        ThumbnailImage(remember(photo) { thumbnailAtHand(loader, photo.contentUri, photo.dateModifiedUtc) }, Modifier.fillMaxSize())
    }
}

private fun radius(seen: Float) = lerp(10.dp, 16.dp, seen)

/** 띠를 끄는 만큼 [pager] 를 옮긴다. 여러 장을 지나가도 사이의 사진을 다 펼치지 않는다. */
private class StripDrag(
    private val pager: PagerState,
    private val step: Float,
) : DraggableState {
    override suspend fun drag(
        dragPriority: MutatePriority,
        block: suspend DragScope.() -> Unit,
    ) = pager.scroll(dragPriority) {
        block(
            object : DragScope {
                // 끄는 동안 목록이 바뀌면 보던 사진의 번호도 바뀌므로 자리를 그때마다 읽는다.
                override fun dragBy(pixels: Float) = moveTo(pager, (pager.place + pixels / step).coerceIn(0f, pager.lastPage))
            },
        )
    }

    override fun dispatchRawDelta(delta: Float) = Unit
}

/** 사진이 두 장이면 낭독기는 한 번에 0.05 장만 옮기려 한다. */
private fun Float.atLeastOneFrom(page: Int): Float = if (this == page.toFloat() || abs(this - page) >= 1) this else page + sign(this - page)

private val PagerState.lastPage get() = (pageCount - 1).coerceAtLeast(0).toFloat()

private fun ScrollScope.moveTo(
    pager: PagerState,
    place: Float,
) = with(pager) {
    val page = place.roundToInt()
    updateCurrentPage(page, place - page)
}

/**
 * 넘기던 것이 끊겨 두 사진 사이에 남으면 가까운 사진으로 맞춘다.
 * 띠를 끄는 도중 단추가 숨으면 띠가 사라져 손을 떼는 것을 보지 못한다. 그래서 띠보다 오래 남는 곳에서 부른다.
 */
@Composable
fun SettleBetweenPhotos(pager: PagerState) =
    LaunchedEffect(pager) {
        snapshotFlow { pager.isScrollInProgress }.collectLatest { scrolling ->
            if (scrolling) return@collectLatest
            // 손을 떼면 끌기가 끝나고 미끄러지기가 이어진다. 그 사이는 끊긴 것이 아니다.
            repeat(2) { withFrameNanos {} }
            if (abs(pager.currentPageOffsetFraction) > 0.001f) this@LaunchedEffect.launch { pager.glideTo({ it }) }
        }
    }

/** 지금 자리에서 셈한 [target] 에 가장 가까운 사진까지 미끄러진다. [velocity] 는 1초에 지나는 사진의 수다. */
private suspend fun PagerState.glideTo(
    target: (from: Float) -> Float,
    velocity: Float = 0f,
) = scroll {
    val from = place
    val page = target(from).coerceIn(0f, lastPage).roundToInt()
    animate(from, page.toFloat(), velocity) { place, _ -> moveTo(this@glideTo, place.coerceIn(0f, lastPage)) }
}
