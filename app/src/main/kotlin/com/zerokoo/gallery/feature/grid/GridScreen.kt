package com.zerokoo.gallery.feature.grid

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.ui.Guide

/** 사진의 첫 화면. 사진을 늘어놓는 일은 #5 가 채운다. */
@Composable
fun GridScreen(
    partialAccess: Boolean,
    onPickPhotos: () -> Unit,
    viewModel: @Composable () -> GridViewModel = { hiltViewModel() },
) {
    if (partialAccess) {
        // 고른 사진이 바뀌는 것은 앱이 멈춘 동안이라, 앞으로 올 때마다 다시 센다.
        val count by viewModel().visibleCount
            .collectAsStateWithLifecycle(minActiveState = Lifecycle.State.RESUMED)
        GridContent(pickedCount = count, onPickPhotos)
    } else {
        GridContent(pickedCount = null, onPickPhotos)
    }
}

/** [pickedCount] 는 일부 허용일 때 고른 사진의 수다. 전체 허용이거나 아직 세지 못했으면 null 이다. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GridContent(pickedCount: Int?, onPickPhotos: () -> Unit) {
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.photos)) }) },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            when (pickedCount) {
                null -> Unit
                0 -> Guide(
                    message = stringResource(R.string.no_picked_photos),
                    action = stringResource(R.string.pick_photos),
                    onAction = onPickPhotos,
                )
                else -> PickedPhotos(pickedCount, onPickPhotos)
            }
        }
    }
}

@Composable
private fun PickedPhotos(count: Int, onPickPhotos: () -> Unit) {
    Row(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = pluralStringResource(R.plurals.picked_photos, count, count),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f, fill = false),
        )
        TextButton(onClick = onPickPhotos, contentPadding = PaddingValues(horizontal = 4.dp)) {
            Text(stringResource(R.string.change_picked_photos))
        }
    }
}
