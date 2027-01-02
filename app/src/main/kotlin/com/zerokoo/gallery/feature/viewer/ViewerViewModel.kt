package com.zerokoo.gallery.feature.viewer

import android.content.IntentSender
import androidx.annotation.Keep
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.zerokoo.gallery.core.image.PhotoDecoder
import com.zerokoo.gallery.data.model.AlbumKey
import com.zerokoo.gallery.data.model.AlbumKind
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.model.Photo
import com.zerokoo.gallery.data.model.PhotosByDay
import com.zerokoo.gallery.data.model.PlaceKey
import com.zerokoo.gallery.data.model.filter
import com.zerokoo.gallery.data.repository.AlbumRepository
import com.zerokoo.gallery.data.repository.CalendarRepository
import com.zerokoo.gallery.data.repository.FavoritesRepository
import com.zerokoo.gallery.data.repository.HiddenPhotos
import com.zerokoo.gallery.data.repository.PhotoRepository
import com.zerokoo.gallery.data.repository.PlaceRepository
import com.zerokoo.gallery.data.repository.TagRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/** 전체 화면을 연 격자. 그 안에서만 넘어간다. 경로에 담겨 이름으로 되찾으므로, 줄이기에서 빠져야 한다. */
@Keep
enum class OpenedFrom { Photos, Day, Favorites, SystemAlbum, ManualAlbum, Place, Tag }

/** [key] 는 [from] 안에서 어느 것인지다. 날은 「2026-01-14」이고 null 이면 「날짜 모름」이다. 앨범과 태그는 id, 지도의 묶음은 [PlaceKey] 다. */
@Serializable
data class ViewerRoute(
    val photoId: Long,
    val from: OpenedFrom = OpenedFrom.Photos,
    val key: String? = null,
) {
    companion object {
        fun ofAlbum(
            photoId: Long,
            kind: AlbumKind,
            id: Long,
        ) = ViewerRoute(
            photoId,
            when (kind) {
                AlbumKind.System -> OpenedFrom.SystemAlbum
                AlbumKind.Manual -> OpenedFrom.ManualAlbum
            },
            "$id",
        )

        fun ofPlace(
            photoId: Long,
            place: PlaceKey,
        ) = ViewerRoute(photoId, OpenedFrom.Place, "$place")
    }
}

data class ViewerUiState(
    val pages: ViewerPages,
    val today: LocalDate,
    val favoriteIds: Set<Long> = emptySet(),
)

@HiltViewModel
class ViewerViewModel
    @Inject
    constructor(
        saved: SavedStateHandle,
        private val photos: PhotoRepository,
        private val favorites: FavoritesRepository,
        private val calendar: CalendarRepository,
        private val albums: AlbumRepository,
        places: PlaceRepository,
        private val tags: TagRepository,
        private val hidden: HiddenPhotos,
        val decoder: PhotoDecoder,
    ) : ViewModel() {
        /** 경로가 준 값을 덮어쓴다. 앱이 끝났다 되살아나도 마지막에 보던 사진이 나온다. */
        private val currentId = saved.getMutableStateFlow(ViewerRoute::photoId.name, 0L)

        /** 여기서 별을 푼 사진. 잘못 풀었으면 다시 줄 수 있게, 즐겨찾기에서 열었어도 전체 화면을 닫을 때까지는 넘겨 볼 수 있다. */
        private val unstarred = saved.getMutableStateFlow("unstarred", LongArray(0))

        /** 여기서 앨범에서 뺀 사진. 저장이 끝나기를 기다리지 않고 다음 사진으로 넘어간다. */
        private val removed = MutableStateFlow(emptySet<Long>())

        /** 여기서 연 태그를 뗀 사진. 별을 푼 사진처럼 전체 화면을 닫을 때까지는 넘겨 볼 수 있다. */
        private val untagged = saved.getMutableStateFlow("untagged", LongArray(0))

        /** 마지막으로 읽었을 때 연 태그가 달려 있던 사진. */
        @Volatile private var tagged = emptySet<Long>()

        private val route = saved.toRoute<ViewerRoute>()

        /** 지도의 묶음에서 열었을 때만 있다. 처음 누른 사진을 지워도 묶음을 잃지 않게, 다시 모을 때도 같은 것을 쓴다. */
        private val place: Flow<PhotosByDay>? =
            if (route.from == OpenedFrom.Place) {
                places.photosFlow(PlaceKey.parse(checkNotNull(route.key)))
            } else {
                null
            }

        /** 보는 사진을 연 앨범에서 뺀다. 내 앨범에서 열었을 때만 있다. */
        val onRemoveFromAlbum: ((photoId: Long) -> Unit)? =
            if (route.from == OpenedFrom.ManualAlbum) {
                checkNotNull(route.key).toLong().let { albumId -> { removeFromAlbum(albumId, it) } }
            } else {
                null
            }

        /** 들어온 격자의 사진. [justOpened] 면 격자가 쥔 목록을 그대로 쓴다. 다시 앞으로 올 때는 알림 없이 바뀐 것이 있을 수 있어 새로 읽는다. */
        private fun inGrid(justOpened: Boolean): Flow<PhotosByDay> {
            fun album(kind: AlbumKind) = albums.photosFlow(AlbumKey(kind, checkNotNull(route.key).toLong())).map { it.photos }
            return when (route.from) {
                OpenedFrom.Photos -> {
                    photos.photosByDayFlow(reuse = justOpened)
                }

                OpenedFrom.Day -> {
                    calendar.photosFlow(route.key?.let(LocalDate::parse))
                }

                OpenedFrom.Favorites -> {
                    combine(photos.photosByDayFlow(reuse = justOpened), favorites.favoriteIdsFlow(), unstarred) {
                        all,
                        starred,
                        unstarred,
                        ->
                        all.filter { it.mediaStoreId in starred || it.mediaStoreId in unstarred }
                    }
                }

                OpenedFrom.Place -> {
                    checkNotNull(place)
                }

                OpenedFrom.Tag -> {
                    combine(photos.photosByDayFlow(reuse = justOpened), tags.contentsFlow(checkNotNull(route.key).toLong())) { all, tag ->
                        val now = tag?.photoIds.orEmpty()
                        untagged.value += (tagged - now).toLongArray()
                        tagged = now
                        all.filter { it.mediaStoreId in now || it.mediaStoreId in untagged.value }
                    }
                }

                OpenedFrom.SystemAlbum -> {
                    album(AlbumKind.System)
                }

                OpenedFrom.ManualAlbum -> {
                    album(AlbumKind.Manual)
                }
            }
        }

        /** 휴지통으로 보낼지 시스템이 묻고 있는 사진. 답은 앱이 되살아난 뒤에 올 수도 있다. */
        private val askingId = saved.getMutableStateFlow<Long?>("askingId", null)

        /** [askingId] 를 보내면 볼 사진. 되살아난 뒤에는 순서에서 그 사진이 있던 곳을 알 수 없어 물을 때 적어 둔다. */
        private val nextId = saved.getMutableStateFlow<Long?>("nextId", null)

        /** 여기서 휴지통으로 보냈거나 앨범에서 뺀 사진. 보던 사진이 이 가운데 있으면 다음 사진으로 간다. */
        private val sentAway get() = hidden.state.value.inGrids + removed.value

        /** 아직 읽지 못했으면 null. */
        val state: StateFlow<ViewerUiState?> =
            combine(pages(), calendar.todayFlow(), favorites.favoriteIdsFlow(), ::ViewerUiState)
                .map { it.copy(pages = it.pages.withSeen()) }
                .flowOn(Dispatchers.Default)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), initialValue = null)

        /** 사진이 많으면 순서를 읽는 데 오래 걸리므로 누른 사진부터 준다. */
        private fun pages(): Flow<ViewerPages> =
            flow {
                val justOpened = state.value == null
                if (justOpened) {
                    read(currentId.value)?.let { emit(ViewerPages.of(ZoneId.systemDefault(), listOf(it), it.mediaStoreId, old = null)) }
                }
                combine(inGrid(justOpened), askingId, hidden.state, removed) { byDay, asking, _, _ -> byDay to asking }
                    .collect { (byDay, asking) ->
                        // 묻는 동안 사진이 없어지면 여기서 보낸 것인지 다른 앱이 지운 것인지 답을 받아야 안다.
                        if (asking != null) return@collect
                        emit(pagesOf(byDay))
                    }
            }

        private fun pagesOf(byDay: PhotosByDay): ViewerPages {
            val seen = currentId.value
            // 함께 온 값은 askingId 보다 늦을 수 있다.
            val gone = sentAway
            val all = byDay.days.flatMap { it.photos }
            val left = if (gone.isEmpty()) all else all.filter { it.mediaStoreId !in gone }
            return when {
                seen !in gone -> ViewerPages.of(byDay.zone, left, seen, state.value?.pages)
                left.isEmpty() -> ViewerPages(byDay.zone, emptyList(), current = 0)
                else -> ViewerPages.of(byDay.zone, left, all.nextTo(seen, gone), state.value?.pages)
            }
        }

        /**
         * 보는 사진이 있는 목록. 목록을 만든 뒤에 다른 사진으로 넘겼으면 그 사진이 빠져 있을 수 있어, 화면에 주기 직전에 본다.
         * 그 격자에서 빠졌어도, 시간대가 바뀌어 다른 날로 가거나 폴더를 옮긴 것이면 없어진 것이 아니다.
         */
        private suspend fun ViewerPages.withSeen(): ViewerPages {
            val shown = state.value?.pages
            // 묻는 동안에는 답을 받을 때까지 보이던 것을 둔다.
            if (askingId.value != null && shown != null) return shown
            val seen = currentId.value
            if (seen in sentAway || pages.any { it.id == seen && it.photo != null }) return this
            val moved = read(seen)
            // 읽는 사이에 또 넘겼다.
            if (seen != currentId.value) return withSeen()
            return ViewerPages.of(zone, if (moved == null) pages.mapNotNull { it.photo } else listOf(moved), seen, shown)
        }

        /** 순서를 읽기 전에 보내거나 뺐으면 [idAfter] 가 다음 사진을 모른다. 읽은 목록에 아직 있으면 거기서 찾는다. */
        private fun List<GridPhoto>.nextTo(
            id: Long,
            gone: Set<Long>,
        ): Long {
            val place = indexOfFirst { it.mediaStoreId == id }
            val next = drop(place + 1).firstOrNull { it.mediaStoreId !in gone } ?: last { it.mediaStoreId !in gone }
            return next.mediaStoreId
        }

        private suspend fun read(photoId: Long): GridPhoto? =
            photos.getById(photoId)?.run { GridPhoto(mediaStoreId, dateTakenUtc, dateModifiedUtc) }

        fun onShow(photoId: Long) {
            currentId.value = photoId
        }

        /** 그 사이에 없어졌으면 null. */
        suspend fun details(photoId: Long): Photo? = photos.getById(photoId)

        fun setFavorite(
            photoId: Long,
            isFavorite: Boolean,
        ) {
            if (!isFavorite) unstarred.value += photoId
            viewModelScope.launch { if (isFavorite) favorites.add(photoId) else favorites.remove(photoId) }
        }

        /** 시스템이 사용자에게 물을 요청. 답은 [onTrashAnswer] 로 받는다. 이미 묻고 있으면 null. 새 요청은 앞의 요청을 취소한다. */
        suspend fun askToTrash(photoId: Long): IntentSender? {
            if (!askingId.compareAndSet(null, photoId)) return null
            nextId.value = idAfter(photoId)
            return try {
                withContext(Dispatchers.IO) { photos.buildTrashRequest(listOf(photoId)) }
            } catch (
                @Suppress("TooGenericExceptionCaught") e: Exception, // 무엇이 나든 되돌리고 그대로 던진다.
            ) {
                // 창이 뜨기 전에 화면이 다시 만들어지면 답이 오지 않는다.
                askingId.value = null
                throw e
            }
        }

        private fun idAfter(photoId: Long): Long? =
            state.value
                ?.pages
                ?.pages
                ?.let { pages ->
                    val place = pages.indexOfFirst { it.id == photoId }
                    pages.getOrNull(place + 1) ?: pages.getOrNull(place - 1)
                }?.id

        /** 마지막 사진이면 화면이 닫히므로 저장은 취소되지 않게 한다. */
        private fun removeFromAlbum(
            albumId: Long,
            photoId: Long,
        ) {
            // [removed] 을 바꾸기 전에 바꾼다.
            idAfter(photoId)?.let { currentId.value = it }
            removed.update { it + photoId }
            viewModelScope.launch { withContext(NonCancellable) { albums.removeFromAlbum(albumId, listOf(photoId)) } }
        }

        fun onTrashAnswer(allowed: Boolean) {
            val id = askingId.value ?: return
            if (allowed) {
                // [askingId] 를 비우기 전에 바꾼다.
                hidden.onTrashed(listOf(id))
                nextId.value?.let { currentId.value = it }
            }
            askingId.value = null
        }
    }
