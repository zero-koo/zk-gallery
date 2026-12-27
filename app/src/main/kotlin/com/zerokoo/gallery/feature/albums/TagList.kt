package com.zerokoo.gallery.feature.albums

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.image.ThumbnailSize
import com.zerokoo.gallery.core.ui.Guide
import com.zerokoo.gallery.core.ui.quietFieldColors
import com.zerokoo.gallery.data.model.Tag
import com.zerokoo.gallery.data.model.TagPath
import kotlinx.coroutines.flow.drop

private val RowsWidth = 640.dp

/** 아래로 내려갈 때마다 들여 쓰는 폭. 깊은 태그도 이름의 자리가 남게 [DEEPEST] 층부터는 더 들이지 않는다. */
private val Indent = 24.dp
private const val DEEPEST = 4

/** 태그를 찾는 글 칸과 층으로 놓인 태그. 적는 동안에는 찾은 태그를 층 없이 전체 이름으로 보인다. */
@Composable
internal fun TagList(
    tags: List<Tag>,
    list: LazyListState,
    barColor: Color,
    listPadding: PaddingValues,
    onOpen: (Tag) -> Unit,
) {
    if (tags.isEmpty()) return Guide(stringResource(R.string.no_tags), detail = stringResource(R.string.no_tags_detail))
    val typed = rememberTextFieldState()
    var open by rememberSaveable { mutableStateOf(longArrayOf()) }
    val searched = TagPath.searchKey(typed.text.toString())
    ScrollToTopOnType(typed, list)

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().background(barColor), contentAlignment = Alignment.Center) {
            SearchField(typed, Modifier.widthIn(max = RowsWidth).fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp))
        }
        val rows =
            remember(tags, open, searched) {
                if (searched.isEmpty()) {
                    tags.rows(open.toSet())
                } else {
                    tags.filter { searched in it.path.key }.map { TagRow(it, depth = 0, hasLower = false) }
                }
            }
        if (rows.isEmpty()) return@Column Guide(stringResource(R.string.no_tag_found))
        LazyColumn(
            state = list,
            contentPadding = listPadding,
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier =
                Modifier
                    .fillMaxSize()
                    .consumeWindowInsets(listPadding)
                    .imePadding()
                    .testTag("tags"),
        ) {
            items(rows, key = { it.tag.id }) { row ->
                val isOpen = row.tag.id in open
                TagItem(
                    row,
                    name =
                        if (searched.isEmpty()) {
                            row.tag.path.names
                                .last()
                        } else {
                            row.tag.path.text
                        },
                    isOpen = isOpen,
                    onClick = { onOpen(row.tag) },
                    onToggle = { open = if (isOpen) open.filter { it != row.tag.id }.toLongArray() else open + row.tag.id },
                )
            }
        }
    }
}

/** 목록은 보던 줄을 붙잡으므로, 그대로 두면 글을 고칠 때 새로 맞는 태그가 화면 위로 숨는다. */
@Composable
internal fun ScrollToTopOnType(
    typed: TextFieldState,
    list: LazyListState,
) = LaunchedEffect(typed, list) { snapshotFlow { typed.text.toString() }.drop(1).collect { list.requestScrollToItem(0) } }

@Composable
private fun SearchField(
    typed: TextFieldState,
    modifier: Modifier = Modifier,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    OutlinedTextField(
        state = typed,
        placeholder = { Text(stringResource(R.string.search_tags)) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
        trailingIcon =
            if (typed.text.isEmpty()) {
                null
            } else {
                { IconButton({ typed.clearText() }) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.clear_text)) } }
            },
        shape = MaterialTheme.shapes.medium,
        colors = quietFieldColors(),
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        onKeyboardAction = { keyboard?.hide() },
        modifier = modifier.testTag("search-tags"),
    )
}

@Composable
private fun TagItem(
    row: TagRow,
    name: String,
    isOpen: Boolean,
    onClick: () -> Unit,
    onToggle: () -> Unit,
) {
    val (path, count, cover) = row.tag.run { Triple(path.text, count, cover) }
    val coverSize = ThumbnailSize.forCell(with(LocalDensity.current) { 56.dp.roundToPx() })
    ListItem(
        // 층은 눈에만 보인다. 낭독기는 전체 이름을 읽는다.
        headlineContent = {
            Text(name, Modifier.semantics { contentDescription = path }, maxLines = 2, overflow = TextOverflow.Ellipsis)
        },
        supportingContent = { Text(pluralStringResource(R.plurals.photo_count, count, count)) },
        leadingContent = {
            Box(Modifier.size(56.dp).clip(MaterialTheme.shapes.medium)) {
                cover?.let { Cover(it, coverSize) } ?: IconCover(R.drawable.ic_tag)
            }
        },
        trailingContent =
            if (row.hasLower) {
                { ExpandButton(path, isOpen, onToggle) }
            } else {
                null
            },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier =
            Modifier
                .widthIn(max = RowsWidth)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(start = Indent * minOf(row.depth, DEEPEST)),
    )
}

@Composable
private fun ExpandButton(
    path: String,
    isOpen: Boolean,
    onToggle: () -> Unit,
) {
    val name = stringResource(R.string.lower_tags, path)
    val state = stringResource(if (isOpen) R.string.expanded else R.string.collapsed)
    val angle by animateFloatAsState(if (isOpen) 180f else 0f)
    IconButton(
        onToggle,
        Modifier.semantics {
            contentDescription = name
            stateDescription = state
        },
    ) { Icon(painterResource(R.drawable.ic_expand), contentDescription = null, Modifier.rotate(angle)) }
}
