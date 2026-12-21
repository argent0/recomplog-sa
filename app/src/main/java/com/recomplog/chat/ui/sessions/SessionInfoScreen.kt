package com.recomplog.chat.ui.sessions

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.recomplog.chat.R
import com.recomplog.chat.data.SessionInfoFormat
import com.recomplog.chat.ui.help.HelpPanel
import com.recomplog.chat.ui.help.HelpToggleAction
import com.recomplog.chat.ui.help.LocalHelpState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionInfoScreen(
    viewModel: SessionInfoViewModel,
    onBack: () -> Unit,
    onOpenRcl: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val session = state.session
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val help = LocalHelpState.current
    var showHelp by remember(help.enabled) { mutableStateOf(help.enabled) }

    val copiedToast = stringResource(R.string.toast_copied)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.session_info_title)) },
                navigationIcon = {
                    val backCd = stringResource(R.string.cd_back)
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = backCd,
                        )
                    }
                },
                actions = {
                    HelpToggleAction(visible = showHelp, onToggle = { showHelp = !showHelp })
                },
            )
        },
    ) { padding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
        ) {
            HelpPanel(
                visible = showHelp,
                text = stringResource(R.string.help_text_session_info),
                onDismiss = { showHelp = false },
                modifier = Modifier.padding(bottom = 8.dp),
            )
            InfoRow(stringResource(R.string.session_info_field_title), session?.title ?: "—")
            CopyRow(
                label = stringResource(R.string.session_info_field_uuid),
                value = session?.id ?: "—",
                onCopy = {
                    val id = session?.id ?: return@CopyRow
                    clipboard.setText(AnnotatedString(id))
                    Toast.makeText(context, copiedToast, Toast.LENGTH_SHORT).show()
                },
            )
            InfoRow(stringResource(R.string.session_info_field_tz), session?.tz ?: "—")
            InfoRow(stringResource(R.string.session_info_field_host), SessionInfoFormat.hostLabel(session?.hostState ?: ""))
            InfoRow(
                stringResource(R.string.session_info_field_first_loaded),
                SessionInfoFormat.windowOrDash(session?.firstLoadedAt),
            )
            InfoRow(
                stringResource(R.string.session_info_field_mutable_until),
                SessionInfoFormat.windowOrDash(session?.mutableUntil),
            )
            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = onOpenRcl,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.session_info_view_rcl_button))
            }
        }
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
) {
    Column(modifier = Modifier.padding(vertical = 8.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun CopyRow(
    label: String,
    value: String,
    onCopy: () -> Unit,
) {
    Column(modifier = Modifier.padding(vertical = 8.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(value, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            IconButton(onClick = onCopy) {
                Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.session_info_copy_uuid_cd))
            }
        }
    }
}
