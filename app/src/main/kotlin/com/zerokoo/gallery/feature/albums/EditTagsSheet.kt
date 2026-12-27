package com.zerokoo.gallery.feature.albums

import android.content.res.Resources
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.ui.quietFieldColors
import com.zerokoo.gallery.core.ui.showTagsToOtherApps
import com.zerokoo.gallery.data.model.TagOnPhotos
import com.zerokoo.gallery.data.model.TagPath
import com.zerokoo.gallery.data.model.TypedTag

/** [photoIds] 에 단 태그를 보이고, 달고 뗀다. 여러 개를 이어서 달 수 있게 스스로 닫히지 않는다. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditTagsSheet(
    photoIds: Set<Long>,
    onClose: () -> Unit,
    viewModel: EditTagsViewModel = hiltViewModel(),
) {
    val tags by remember(viewModel, photoIds) { viewModel.tagsOn(photoIds) }.collectAsStateWithLifecycle(initialValue = null)
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        TagChoices(
            tags = tags,
            photoCount = photoIds.size,
            onType = { path, onTagged -> viewModel.tag(path, photoIds, onTagged) },
            onSet = { tag, isOn -> viewModel.setTag(tag.id, photoIds, isOn) },
            modifier = Modifier.showTagsToOtherApps(),
        )
    }
}

/**
 * [tags] 가 null 이면 아직 읽는 중이다. [onType] 은 적은 태그를 달고, 단 태그의 id 를 돌려준다.
 * 처음부터 달려 있던 태그와 여기서 적어 단 태그가 위에 온다. 누른 줄이 손가락 밑에서 움직이지 않게, 눌러 단 것은 옮기지 않는다.
 */
@Composable
fun TagChoices(
    tags: List<TagOnPhotos>?,
    photoCount: Int,
    onType: (TagPath, onTagged: (id: Long) -> Unit) -> Unit,
    onSet: (TagOnPhotos, isOn: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    typed: TextFieldState = rememberTextFieldState(),
) {
    var first by rememberSaveable { mutableStateOf<LongArray?>(null) }
    val isRead = tags != null
    LaunchedEffect(isRead) { if (first == null) first = tags?.filter { it.photos > 0 }?.map { it.id }?.toLongArray() }
    val list = rememberLazyListState()
    val putFirst = { id: Long ->
        first = longArrayOf(id) + (first ?: longArrayOf()).filter { it != id }
        list.requestScrollToItem(0)
    }

    ScrollToTopOnType(typed, list)
    val read = TagPath.read(typed.text.toString())
    val add = { path: TagPath ->
        typed.clearText()
        onType(path, putFirst)
    }
    val searched = TagPath.searchKey(typed.text.toString())
    val shown =
        remember(tags, first, searched) {
            // 순서를 정하기 전에 그리면 목록이 옛 첫 줄을 붙잡아, 달린 태그가 화면 위로 밀려난다.
            val places = (first ?: return@remember emptyList()).withIndex().associate { (place, id) -> id to place }
            tags.orEmpty().filter { searched in it.path.key }.sortedBy { places[it.id] ?: Int.MAX_VALUE }
        }
    // 판의 높이가 찾은 태그의 수를 따라 오르내리지 않게 늘 가득 채운다.
    Column(modifier.fillMaxSize().imePadding()) {
        Text(
            text =
                if (photoCount == 1) {
                    stringResource(R.string.tags)
                } else {
                    pluralStringResource(R.plurals.tags_of_photos, photoCount, photoCount)
                },
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).semantics { heading() },
        )
        TagField(typed, read, onDone = add, Modifier.fillMaxWidth().padding(horizontal = 16.dp))
        LazyColumn(Modifier.weight(1f).testTag("tag-choices"), list, contentPadding = PaddingValues(vertical = 8.dp)) {
            if (read is TypedTag.Usable && tags != null && tags.none { it.path.key == read.path.key }) {
                item(key = "new") { NewTag(read.path) { add(read.path) } }
            }
            items(shown, key = { it.id }) { tag ->
                TagChoice(tag, photoCount) { isOn ->
                    if (typed.text.isNotEmpty()) {
                        typed.clearText()
                        putFirst(tag.id)
                    }
                    onSet(tag, isOn)
                }
            }
        }
    }
}

@Composable
private fun TagField(
    typed: TextFieldState,
    read: TypedTag,
    onDone: (TagPath) -> Unit,
    modifier: Modifier = Modifier,
) {
    val problem = read.problem(LocalResources.current)
    OutlinedTextField(
        state = typed,
        label = { Text(stringResource(R.string.tag_name)) },
        supportingText = { Text(problem ?: stringResource(R.string.tag_name_hint)) },
        isError = problem != null,
        shape = MaterialTheme.shapes.medium,
        colors = quietFieldColors(),
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        onKeyboardAction = { hideKeyboard ->
            when (read) {
                is TypedTag.Usable -> onDone(read.path)
                TypedTag.Empty -> hideKeyboard()
                TypedTag.MarkInside, TypedTag.TooLong -> Unit
            }
        },
        modifier = modifier.testTag("tag-name"),
    )
}

@Composable
private fun NewTag(
    path: TagPath,
    onClick: () -> Unit,
) = ListItem(
    headlineContent = { Text(stringResource(R.string.add_new_tag, path.text), maxLines = 3, overflow = TextOverflow.Ellipsis) },
    leadingContent = { Icon(painterResource(R.drawable.ic_add), contentDescription = null, Modifier.padding(12.dp)) },
    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    modifier = Modifier.clickable(role = Role.Button, onClick = onClick).testTag("new-tag"),
)

/** 고른 사진의 일부에만 달린 태그를 누르면 모두에 단다. */
@Composable
private fun TagChoice(
    tag: TagOnPhotos,
    photoCount: Int,
    onSet: (isOn: Boolean) -> Unit,
) {
    val state =
        when (tag.photos) {
            0 -> ToggleableState.Off
            photoCount -> ToggleableState.On
            else -> ToggleableState.Indeterminate
        }
    ListItem(
        headlineContent = { Text(tag.path.text, maxLines = 3, overflow = TextOverflow.Ellipsis) },
        supportingContent =
            if (state == ToggleableState.Indeterminate) {
                { Text(pluralStringResource(R.plurals.tagged_photos, tag.photos, tag.photos)) }
            } else {
                null
            },
        leadingContent = { TriStateCheckbox(state, onClick = null, Modifier.padding(14.dp)) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.triStateToggleable(state, role = Role.Checkbox) { onSet(state != ToggleableState.On) },
    )
}

/** 쓸 수 없는 까닭. 비어 있는 것은 아직 적지 않은 것이라 알리지 않는다. */
private fun TypedTag.problem(resources: Resources): String? =
    when (this) {
        TypedTag.MarkInside -> resources.getString(R.string.tag_mark_inside)
        TypedTag.TooLong -> resources.getQuantityString(R.plurals.tag_too_long, TagPath.MAX_LENGTH, TagPath.MAX_LENGTH)
        TypedTag.Empty, is TypedTag.Usable -> null
    }
