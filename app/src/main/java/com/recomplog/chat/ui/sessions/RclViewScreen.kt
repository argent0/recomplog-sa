package com.recomplog.chat.ui.sessions

import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.recomplog.chat.R
import com.recomplog.chat.ui.help.HelpPanel
import com.recomplog.chat.ui.help.HelpToggleAction
import com.recomplog.chat.ui.help.LocalHelpState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RclViewScreen(
    viewModel: SessionInfoViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val vertical = rememberScrollState()
    val horizontal = rememberScrollState()
    val help = LocalHelpState.current
    var showHelp by remember(help.enabled) { mutableStateOf(help.enabled) }

    val copiedToast = stringResource(R.string.toast_copied)
    val copyCd = stringResource(R.string.cd_copy)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.rcl_title)) },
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
                    IconButton(
                        onClick = {
                            if (state.rclText.isNotEmpty()) {
                                clipboard.setText(AnnotatedString(state.rclText))
                                Toast.makeText(context, copiedToast, Toast.LENGTH_SHORT).show()
                            }
                        },
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = copyCd)
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            HelpPanel(
                visible = showHelp,
                text = stringResource(R.string.help_text_rcl_view),
                onDismiss = { showHelp = false },
                modifier = Modifier.padding(16.dp, 16.dp, 16.dp, 0.dp),
            )
            SelectionContainer(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(vertical)
                        .horizontalScroll(horizontal)
                        .padding(16.dp),
            ) {
                Text(
                    text = state.rclText.ifEmpty { " " },
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
    }
}
