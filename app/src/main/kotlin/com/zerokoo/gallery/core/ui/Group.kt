package com.zerokoo.gallery.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** 설정처럼 줄이 모인 묶음. 사진의 하루처럼 모서리가 둥근 덩어리 하나다. [title] 은 그 위에 적는다. */
@Composable
fun Group(
    title: String?,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) = Column(modifier.padding(horizontal = 16.dp)) {
    if (title != null) GroupTitle(title)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(vertical = 4.dp),
        content = content,
    )
}

@Composable
fun GroupTitle(
    text: String,
    modifier: Modifier = Modifier,
) = Text(
    text = text,
    style = MaterialTheme.typography.titleMedium,
    modifier = modifier.padding(start = 16.dp, top = 24.dp, end = 16.dp, bottom = 8.dp).semantics { heading() },
)

/** 줄이 많아 보이는 것만 그리는 묶음에서 줄마다 두는 바탕. 이어 놓으면 [Group] 처럼 덩어리 하나로 보인다. */
@Composable
fun Modifier.groupPart(
    isFirst: Boolean,
    isLast: Boolean,
): Modifier {
    val none = CornerSize(0.dp)
    val shape =
        MaterialTheme.shapes.large.run {
            copy(
                topStart = if (isFirst) topStart else none,
                topEnd = if (isFirst) topEnd else none,
                bottomEnd = if (isLast) bottomEnd else none,
                bottomStart = if (isLast) bottomStart else none,
            )
        }
    return padding(horizontal = 16.dp).clip(shape).background(MaterialTheme.colorScheme.surfaceContainerLow)
}

/** 묶음 안의 한 줄. 누르는 것은 [modifier] 로 받는다. */
@Composable
fun GroupRow(
    name: String,
    detail: String,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
    below: @Composable ColumnScope.() -> Unit = {},
) = ListItem(
    headlineContent = { Text(name) },
    supportingContent = {
        Column {
            Text(detail)
            below()
        }
    },
    trailingContent = trailing,
    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    modifier = modifier,
)
