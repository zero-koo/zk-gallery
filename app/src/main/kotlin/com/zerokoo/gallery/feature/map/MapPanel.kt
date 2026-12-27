package com.zerokoo.gallery.feature.map

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.image.Thumbnail
import com.zerokoo.gallery.core.image.ThumbnailSize
import com.zerokoo.gallery.core.ui.ThumbnailImage
import com.zerokoo.gallery.core.ui.abovePhoto
import com.zerokoo.gallery.core.ui.glass.Backdrop
import com.zerokoo.gallery.core.ui.glass.Glass
import com.zerokoo.gallery.core.ui.glass.GlassKind
import com.zerokoo.gallery.core.ui.photoDescription
import com.zerokoo.gallery.core.ui.rememberDateNames
import com.zerokoo.gallery.core.ui.rememberMonthNames
import com.zerokoo.gallery.core.ui.rememberShortDateNames
import com.zerokoo.gallery.core.ui.sharedPhoto
import com.zerokoo.gallery.core.ui.titled
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.model.contentUri
import java.time.YearMonth

internal val SidePanelWidth = 340.dp
private val PhotoGap = 2.dp
private val SideEdge = 14.dp
private const val SIDE_COLUMNS = 3

internal class PanelActions(
    val onOpenPhoto: (photoId: Long) -> Unit,
    val onShowAll: () -> Unit,
    val onOpenGoogleMaps: () -> Unit,
)

/** 좁은 창에서 고른 묶음을 보이는 판. 메뉴가 있던 자리에 뜬다. */
@Composable
internal fun BottomPanel(
    backdrop: Backdrop,
    selected: SelectedPlace,
    viewedId: Long?,
    actions: PanelActions,
    modifier: Modifier = Modifier,
) = Glass(backdrop, radius = 36.dp, modifier = modifier, kind = GlassKind.Sheet) {
    val title = stringResource(R.string.photos_taken_here)
    Column(Modifier.semantics { paneTitle = title }.verticalScroll(rememberScrollState()).padding(SideEdge)) {
        FlowRow(
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.Bottom,
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, top = 6.dp, end = 8.dp, bottom = 14.dp),
        ) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            Facts(selected.count(), selected.days())
        }
        key(selected.key.photoId) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(PhotoGap),
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)),
            ) {
                items(selected.photos, key = { it.mediaStoreId }) { photo ->
                    PanelPhoto(
                        photo,
                        selected,
                        isViewed = photo.mediaStoreId == viewedId,
                        side = 118.dp,
                        onOpen = actions.onOpenPhoto,
                        modifier = Modifier.size(112.dp, 118.dp),
                    )
                }
            }
        }
        Row(Modifier.padding(top = 26.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val half = Modifier.weight(1f).fillMaxHeight()
            val colors = MaterialTheme.colorScheme
            PanelButton(
                icon = R.drawable.ic_grid,
                text = stringResource(R.string.show_all_photos),
                color = colors.primary,
                contentColor = colors.onPrimary,
                onClick = actions.onShowAll,
                modifier = half,
            )
            PanelButton(
                icon = R.drawable.ic_near_me,
                text = stringResource(R.string.google_maps),
                color = colors.onSurface.copy(alpha = 0.1f),
                contentColor = colors.onSurface,
                onClick = actions.onOpenGoogleMaps,
                modifier = half,
            )
        }
    }
}

/** 넓은 창에서 지도 옆에 서는 판. */
@Composable
internal fun SidePanel(
    selected: SelectedPlace,
    viewedId: Long?,
    actions: PanelActions,
) {
    val title = stringResource(R.string.photos_taken_here)
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(topStart = 32.dp, bottomStart = 32.dp),
        color = colors.surface,
        shadowElevation = 12.dp,
        modifier = Modifier.width(SidePanelWidth).fillMaxHeight().semantics { paneTitle = title },
    ) {
        Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.End))) {
            val below = maxOf(20.dp, WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 4.dp)
            Column(Modifier.padding(horizontal = SideEdge)) {
                Column(Modifier.padding(start = 6.dp, top = 16.dp, bottom = 14.dp)) {
                    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
                    Facts(selected.days(), selected.count())
                }
                key(selected.key.photoId) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(SIDE_COLUMNS),
                        horizontalArrangement = Arrangement.spacedBy(PhotoGap),
                        verticalArrangement = Arrangement.spacedBy(PhotoGap),
                        contentPadding = PaddingValues(bottom = below + 72.dp),
                        modifier = Modifier.fillMaxHeight().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)),
                    ) {
                        items(selected.photos, key = { it.mediaStoreId }) { photo ->
                            PanelPhoto(
                                photo,
                                selected,
                                isViewed = photo.mediaStoreId == viewedId,
                                side = SidePanelWidth / SIDE_COLUMNS,
                                onOpen = actions.onOpenPhoto,
                                modifier = Modifier.aspectRatio(1f),
                            )
                        }
                    }
                }
            }
            // 사진 위에 떠 있으므로 뒤가 비치지 않는 색으로 칠한다.
            PanelButton(
                icon = R.drawable.ic_near_me,
                text = stringResource(R.string.open_in_google_maps),
                color = colors.onSurface.copy(alpha = 0.1f).compositeOver(colors.surface),
                contentColor = colors.onSurface,
                onClick = actions.onOpenGoogleMaps,
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .abovePhoto()
                        .padding(start = SideEdge, end = SideEdge, bottom = below)
                        .background(colors.surface, CircleShape)
                        .padding(6.dp)
                        .fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun PanelPhoto(
    photo: GridPhoto,
    selected: SelectedPlace,
    isViewed: Boolean,
    side: Dp,
    onOpen: (photoId: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val dates = rememberDateNames()
    val size = ThumbnailSize.forCell(with(LocalDensity.current) { side.roundToPx() })
    ThumbnailImage(
        thumbnail = remember(photo, size) { Thumbnail(photo.contentUri, photo.dateModifiedUtc, size) },
        modifier =
            modifier
                .then(if (isViewed) Modifier.sharedPhoto(photo.mediaStoreId) else Modifier)
                .clickable { onOpen(photo.mediaStoreId) }
                .semantics { contentDescription = resources.photoDescription(photo.dateTakenUtc, selected.zone, dates) },
    )
}

@Composable
private fun PanelButton(
    @DrawableRes icon: Int,
    text: String,
    color: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) = Row(
    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically,
    modifier =
        modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(color)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
) {
    Icon(painterResource(icon), contentDescription = null, tint = contentColor, modifier = Modifier.size(22.dp))
    Text(text, Modifier.weight(1f, fill = false), contentColor, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
}

/** 앞뒤로 놓인 두 사실. 날짜를 모르는 사진뿐이면 하나만 적는다. */
@Composable
private fun Facts(
    first: String?,
    second: String?,
) = Text(
    text = if (first != null && second != null) stringResource(R.string.two_facts, first, second) else first ?: second.orEmpty(),
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun SelectedPlace.count(): String = pluralStringResource(R.plurals.photo_count, photos.size, photos.size)

/** 하루면 그날, 한 달이면 그달, 더 길면 처음 달과 마지막 달. 올해의 하루에는 해를 적지 않는다. */
@Composable
private fun SelectedPlace.days(): String? {
    val (first, last) = days ?: return null
    val months = rememberMonthNames()
    return when {
        first == last -> first.format(if (first.year == today.year) rememberShortDateNames() else rememberDateNames())
        YearMonth.from(first) == YearMonth.from(last) -> first.titled(months)
        else -> stringResource(R.string.from_to, first.titled(months), last.format(months))
    }
}
