package com.zerokoo.gallery.feature.viewer

import android.text.format.Formatter
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zerokoo.gallery.R
import com.zerokoo.gallery.data.model.Photo
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** 사진의 정보. 모르는 것은 줄을 두지 않는다. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoInfoSheet(
    photo: Photo,
    zone: ZoneId,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        val locale = LocalConfiguration.current.locales[0]
        val times = remember(locale) { DateTimeFormatter.ofLocalizedDateTime(FormatStyle.FULL, FormatStyle.SHORT).withLocale(locale) }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 8.dp)) {
            InfoRow(
                stringResource(R.string.info_date),
                photo.dateTakenUtc?.let { Instant.ofEpochMilli(it).atZone(zone).format(times) } ?: stringResource(R.string.date_unknown),
            )
            photo.displayName?.let { InfoRow(stringResource(R.string.info_name), it) }
            val size = listOfNotNull(photo.uprightSize, photo.sizeBytes?.let { Formatter.formatShortFileSize(LocalContext.current, it) })
            if (size.isNotEmpty()) InfoRow(stringResource(R.string.info_size), size.joinToString(" · "))
            photo.bucketDisplayName?.let { InfoRow(stringResource(R.string.info_album), it) }
        }
    }
}

/** MediaStore 는 돌리기 전의 너비와 높이를 준다. */
private val Photo.uprightSize: String?
    get() {
        if (width == null || height == null) return null
        if (width == 0 || height == 0) return null
        return if (orientationDegrees % 180 == 0) "$width × $height" else "$height × $width"
    }

@Composable
private fun InfoRow(
    label: String,
    value: String,
) = ListItem(
    overlineContent = { Text(label) },
    headlineContent = { Text(value) },
    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
)
