package com.recomplog.chat.ui.sessions

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.recomplog.chat.R
import com.recomplog.chat.data.SessionEntity
import com.recomplog.chat.data.SessionInfoFormat
import com.recomplog.chat.data.SessionWithCount
import com.recomplog.chat.ui.help.HelpPanel
import com.recomplog.chat.ui.help.HelpToggleAction
import com.recomplog.chat.ui.help.LocalHelpState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionListScreen(
    viewModel: SessionListViewModel,
    onOpenSession: (String) -> Unit,
    onOpenDrawer: () -> Unit,
) {
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    var showCreate by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<SessionEntity?>(null) }
    val help = LocalHelpState.current
    var showHelp by remember(help.enabled) { mutableStateOf(help.enabled) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.sessions_title)) },
                navigationIcon = {
                    val openMenuCd = stringResource(R.string.cd_open_menu)
                    IconButton(onClick = onOpenDrawer) {
                        Icon(Icons.Default.Menu, contentDescription = openMenuCd)
                    }
                },
                actions = {
                    HelpToggleAction(visible = showHelp, onToggle = { showHelp = !showHelp })
                },
            )
        },
        floatingActionButton = {
            val newSessionCd = stringResource(R.string.sessions_new_cd)
            FloatingActionButton(onClick = { showCreate = true }) {
                Icon(Icons.Default.Add, contentDescription = newSessionCd)
            }
        },
    ) { padding ->
        if (sessions.isEmpty()) {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(24.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                if (showHelp) {
                    HelpPanel(
                        visible = true,
                        text = stringResource(R.string.help_text_sessions),
                        onDismiss = { showHelp = false },
                    )
                    Spacer(Modifier.height(16.dp))
                }
                Text(
                    stringResource(R.string.sessions_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.sessions_empty_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (showHelp) {
                    item(key = "help") {
                        HelpPanel(
                            visible = true,
                            text = stringResource(R.string.help_text_sessions),
                            onDismiss = { showHelp = false },
                        )
                    }
                }
                items(sessions, key = { it.session.id }) { row ->
                    SessionRow(
                        row = row,
                        onClick = { onOpenSession(row.session.id) },
                        onRename = { renameTarget = row.session },
                    )
                }
            }
        }
    }

    if (showCreate) {
        TitleDialog(
            title = stringResource(R.string.sessions_new_dialog_title),
            initial = "",
            confirmLabel = stringResource(R.string.sessions_create_button),
            placeholder = stringResource(R.string.sessions_title_placeholder_new),
            allowEmpty = true,
            onDismiss = { showCreate = false },
            onConfirm = { title ->
                showCreate = false
                viewModel.createSession(title.ifBlank { null }) { created ->
                    onOpenSession(created.id)
                }
            },
        )
    }

    renameTarget?.let { target ->
        TitleDialog(
            title = stringResource(R.string.sessions_rename_dialog_title),
            initial = target.title,
            confirmLabel = stringResource(R.string.action_save),
            placeholder = stringResource(R.string.sessions_title_placeholder),
            allowEmpty = false,
            onDismiss = { renameTarget = null },
            onConfirm = { title ->
                viewModel.renameSession(target.id, title)
                renameTarget = null
            },
        )
    }
}

@Composable
private fun SessionRow(
    row: SessionWithCount,
    onClick: () -> Unit,
    onRename: () -> Unit,
) {
    val session = row.session
    val entryCountCd = stringResource(R.string.sessions_entry_count_cd)
    val renameCd = stringResource(R.string.sessions_rename_cd)
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = row.entryCount.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier =
                        Modifier
                            .width(28.dp)
                            .semantics { contentDescription = entryCountCd },
                )
                Text(
                    text = session.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onRename,
                    modifier = Modifier.semantics { contentDescription = renameCd },
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null)
                }
            }
            val stateLabel = SessionInfoFormat.hostLabel(session.hostState)
            val summary =
                session.mutableUntil?.let {
                    stringResource(R.string.session_row_summary_until, stateLabel, session.tz, it)
                } ?: stringResource(R.string.session_row_summary, stateLabel, session.tz)
            Text(
                text = summary,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun TitleDialog(
    title: String,
    initial: String,
    confirmLabel: String,
    placeholder: String,
    allowEmpty: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                singleLine = true,
                label = { Text(placeholder) },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(value) },
                enabled = allowEmpty || value.trim().isNotEmpty(),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
