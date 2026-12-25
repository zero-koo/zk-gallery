package com.zerokoo.gallery.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.ui.GroupRow
import com.zerokoo.gallery.core.ui.TitledScreen
import com.zerokoo.gallery.core.ui.groupPart
import com.zerokoo.gallery.data.model.Library
import com.zerokoo.gallery.data.repository.LicenseRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** 아직 읽지 못한 것은 null 이다. */
@HiltViewModel
class LicenseViewModel
    @Inject
    constructor(
        licenses: LicenseRepository,
    ) : ViewModel() {
        val libraries: StateFlow<List<Library>?> = flow { emit(licenses.libraries()) }.stateIn(viewModelScope, SharingStarted.Lazily, null)
        val text: StateFlow<List<String>?> = flow { emit(licenses.licenseText()) }.stateIn(viewModelScope, SharingStarted.Lazily, null)
    }

@Composable
fun LibrariesScreen(
    onOpen: (SettingsPage) -> Unit,
    onBack: () -> Unit,
    viewModel: LicenseViewModel = hiltViewModel(),
) {
    val libraries by viewModel.libraries.collectAsStateWithLifecycle()
    LibrariesContent(libraries, onShowLicense = { onOpen(SettingsPage.License) }, onBack)
}

@Composable
fun LibrariesContent(
    libraries: List<Library>?,
    onShowLicense: () -> Unit,
    onBack: () -> Unit,
) {
    LinesPage(stringResource(R.string.open_source_licenses), onBack) {
        if (libraries == null) return@LinesPage
        item(contentType = "intro") {
            BodyText(stringResource(R.string.libraries_intro), PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp))
            TextButton(onShowLicense, contentPadding = PaddingValues(horizontal = 16.dp)) {
                Text(stringResource(R.string.show_license))
            }
        }
        itemsIndexed(libraries, key = { _, library -> library.coordinates }, contentType = { _, _ -> "library" }) { index, library ->
            GroupRow(
                library.name,
                "${library.coordinates} ${library.version}",
                Modifier.groupPart(isFirst = index == 0, isLast = index == libraries.lastIndex),
            )
        }
    }
}

@Composable
fun LicenseScreen(
    onBack: () -> Unit,
    viewModel: LicenseViewModel = hiltViewModel(),
) {
    val text by viewModel.text.collectAsStateWithLifecycle()
    LicenseContent(text, onBack)
}

@Composable
fun LicenseContent(
    text: List<String>?,
    onBack: () -> Unit,
) {
    LinesPage(stringResource(R.string.license_text), onBack) {
        items(text.orEmpty()) { BodyText(it, PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp)) }
    }
}

/** 줄이 많아 보이는 것만 그리는 화면. */
@Composable
private fun LinesPage(
    title: String,
    onBack: () -> Unit,
    lines: LazyListScope.() -> Unit,
) {
    val list = rememberLazyListState()
    val scrolled by remember { derivedStateOf { list.canScrollBackward } }
    TitledScreen(title, scrolled, onBack) { _, listPadding ->
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(Modifier.widthIn(max = MaxTextWidth).fillMaxWidth(), list, contentPadding = listPadding, content = lines)
        }
    }
}
