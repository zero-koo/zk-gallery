package com.zerokoo.gallery.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.zerokoo.gallery.R

/**
 * 위쪽 막대 아래로 목록이 지나가는 화면의 틀. [onBack] 이 없으면 메뉴의 첫 화면이라 뒤로 가기가 없고 제목이 크다.
 * [actions] 는 제목 옆의 단추다. [bar] 가 있으면 제목과 단추 대신 놓인다. 높이는 같아야 아래의 목록이 움직이지 않는다.
 * [content] 는 막대의 색과, 목록의 끝이 비워야 할 시스템 막대와 메뉴의 자리를 받는다.
 * [scrolled] 는 목록에서 읽는다. TopAppBar 의 scrollBehavior 는 손으로 넘긴 양만 세어, 되살아난 자리나 옮겨 간 자리를 모른다.
 */
@Suppress("ModifierMissing") // 창을 가득 채우는 틀이다.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TitledScreen(
    title: String,
    scrolled: Boolean,
    onBack: (() -> Unit)? = null,
    snackbar: SnackbarHostState? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bar: @Composable ((barColor: Color) -> Unit)? = null,
    content: @Composable (barColor: Color, listPadding: PaddingValues) -> Unit,
) {
    val barColor = MaterialTheme.colorScheme.run { if (scrolled) surfaceContainer else surface }
    Scaffold(
        topBar = {
            if (bar != null) {
                bar(barColor)
            } else {
                TopAppBar(
                    title = {
                        val style = if (onBack == null) bigTitleStyle() else LocalTextStyle.current
                        // 큰 제목은 옆의 글에 밀리면 줄어들고, 그래도 모자라면 끝을 줄인다.
                        val shrinking =
                            if (onBack ==
                                null
                            ) {
                                TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = style.fontSize)
                            } else {
                                null
                            }
                        Text(title, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis, autoSize = shrinking)
                    },
                    navigationIcon = {
                        if (onBack != null) {
                            IconButton(onClick = onBack) {
                                Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
                            }
                        }
                    },
                    actions = actions,
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = barColor),
                )
            }
        },
        snackbarHost = { snackbar?.let { SnackbarHost(it) } },
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets.union(WindowInsets(bottom = LocalMenuSpace.current)),
    ) { padding ->
        val direction = LocalLayoutDirection.current
        val aboveBottom =
            PaddingValues(
                start = padding.calculateStartPadding(direction),
                top = padding.calculateTopPadding(),
                end = padding.calculateEndPadding(direction),
            )
        Column(Modifier.padding(aboveBottom).consumeWindowInsets(aboveBottom)) {
            content(barColor, PaddingValues(bottom = padding.calculateBottomPadding()))
        }
    }
}

/** 아랍어처럼 이어 쓰는 글자는 자간을 좁히면 넓이를 모자라게 재어 끝 글자가 잘린다. */
@Composable
private fun bigTitleStyle(): TextStyle =
    MaterialTheme.typography.headlineLarge.run {
        if (LocalLayoutDirection.current == LayoutDirection.Rtl) copy(letterSpacing = 0.sp) else this
    }
