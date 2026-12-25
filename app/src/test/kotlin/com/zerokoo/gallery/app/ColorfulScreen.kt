package com.zerokoo.gallery.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.ui.TitledScreen

/** 사진 대신 여러 색을 깐 화면. 유리에 무엇이 비치는지 보인다. */
@Composable
fun ColorfulScreen() =
    TitledScreen(stringResource(R.string.photos), scrolled = false) { _, listPadding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(88.dp),
            contentPadding = listPadding,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items(120) {
                Box(Modifier.aspectRatio(1f).background(Color.hsv(it * 47f % 360, 0.65f, if (it % 3 == 0) 0.35f else 0.9f)))
            }
        }
    }
