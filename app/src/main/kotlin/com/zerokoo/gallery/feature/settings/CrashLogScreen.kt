package com.zerokoo.gallery.feature.settings

import android.content.Intent
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.ui.Guide
import com.zerokoo.gallery.data.model.CrashLog
import com.zerokoo.gallery.data.repository.CrashLogRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class CrashLogViewModel
    @Inject
    constructor(
        crashLogs: CrashLogRepository,
    ) : ViewModel() {
        /** 아직 읽지 못했으면 null. */
        val log: StateFlow<CrashLog?> = crashLogs.log.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), initialValue = null)
    }

@Composable
fun CrashLogScreen(
    onBack: () -> Unit,
    viewModel: CrashLogViewModel = hiltViewModel(),
) {
    val log by viewModel.log.collectAsStateWithLifecycle()
    val context = LocalContext.current
    CrashLogContent(log, onShare = { context.startActivity(shareText(it)) }, onBack)
}

/** 보이는 글이 곧 공유하는 글이다. [log] 가 null 이면 아직 읽는 중이다. */
@Composable
fun CrashLogContent(
    log: CrashLog?,
    onShare: (text: String) -> Unit,
    onBack: () -> Unit,
) {
    val text = log?.text
    ScrollingPage(
        title = stringResource(R.string.crash_log),
        onBack = onBack,
        actions = {
            if (text != null) IconButton({ onShare(text) }) { Icon(painterResource(R.drawable.ic_share), stringResource(R.string.share)) }
        },
        whenEmpty =
            if (log == null || text != null) {
                null
            } else {
                { Guide(stringResource(R.string.no_crash_log)) }
            },
    ) {
        if (text != null) {
            BodyText(stringResource(R.string.crash_log_contents), PaddingValues(16.dp))
            BodyText(text)
        }
    }
}

private fun shareText(text: String): Intent =
    Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null)
