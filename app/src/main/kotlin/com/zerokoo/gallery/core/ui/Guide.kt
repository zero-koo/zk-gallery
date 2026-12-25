package com.zerokoo.gallery.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** 사진 대신 화면 가운데에 두는 안내 한 줄과 단추 하나. */
@Composable
fun Guide(
    message: String,
    action: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
) = Guide(message, modifier, detail) {
    Button(onClick = onAction, modifier = Modifier.padding(top = 16.dp).testTag("guide-action")) { Text(action) }
}

/** 할 일이 없으면 안내만 둔다. */
@Composable
fun Guide(
    message: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    button: @Composable () -> Unit = {},
) {
    Box(modifier.fillMaxSize().padding(bottom = LocalMenuSpace.current), contentAlignment = Alignment.Center) {
        Column(
            modifier =
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 24.dp)
                    .widthIn(max = 400.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(message, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            if (detail != null) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            button()
        }
    }
}
