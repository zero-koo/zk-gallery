package com.zerokoo.gallery.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.zerokoo.gallery.core.ui.TitledScreen
import com.zerokoo.gallery.core.ui.glass.Backdrop

/** 더보기의 설정과 앱 정보, 거기서 여는 화면. */
enum class SettingsPage { Settings, CrashLog, About, Privacy, Libraries, License }

/** [placeSwitch] 는 설정의 지도 묶음에 놓을 줄이다. */
@Composable
fun SettingsPages(
    page: SettingsPage,
    onOpen: (SettingsPage) -> Unit,
    onBack: () -> Unit,
    placeSwitch: @Composable () -> Unit,
) {
    when (page) {
        SettingsPage.Settings -> SettingsScreen(onOpen, onBack, placeSwitch = placeSwitch)
        SettingsPage.CrashLog -> CrashLogScreen(onBack)
        SettingsPage.About -> AboutScreen(onOpen, onBack)
        SettingsPage.Privacy -> PrivacyScreen(onBack)
        SettingsPage.Libraries -> LibrariesScreen(onOpen, onBack)
        SettingsPage.License -> LicenseScreen(onBack)
    }
}

/** 펼친 폴드에서 글이 한 줄로 길어지지 않게 멈추는 너비. 더보기 판과 같다. */
internal val MaxTextWidth = 640.dp

/** 글과 줄이 위에서 아래로 놓이는 화면. [whenEmpty] 가 있으면 [content] 대신 가운데에 놓인다. */
@Composable
internal fun ScrollingPage(
    title: String,
    onBack: () -> Unit,
    snackbar: SnackbarHostState? = null,
    actions: @Composable RowScope.(Backdrop) -> Unit = {},
    whenEmpty: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scroll = rememberScrollState()
    TitledScreen(title, scroll.canScrollBackward, onBack, snackbar, actions) { _, listPadding ->
        if (whenEmpty != null) return@TitledScreen whenEmpty()
        Box(Modifier.fillMaxSize().verticalScroll(scroll).padding(listPadding), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = MaxTextWidth).fillMaxWidth().padding(bottom = 24.dp), content = content)
        }
    }
}

@Composable
internal fun GroupTitle(text: String) =
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(start = 16.dp, top = 24.dp, end = 16.dp, bottom = 8.dp).semantics { heading() },
    )

@Composable
internal fun BodyText(
    text: String,
    padding: PaddingValues = PaddingValues(horizontal = 16.dp),
) = Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(padding))
