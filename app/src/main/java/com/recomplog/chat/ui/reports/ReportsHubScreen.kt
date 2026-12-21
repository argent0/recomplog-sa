package com.recomplog.chat.ui.reports

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.recomplog.chat.R
import com.recomplog.chat.ui.help.HelpPanel
import com.recomplog.chat.ui.help.HelpToggleAction
import com.recomplog.chat.ui.help.LocalHelpState

private data class ReportEntry(
    val label: String,
    val subtitle: String,
    val onClick: () -> Unit,
)

private data class ReportGroup(
    val title: String,
    val entries: List<ReportEntry>,
)

/**
 * Reports landing screen: report categories grouped by domain — "Nutrition"
 * (mirroring `report brief`'s per-day macro/extended/micro tables) and "Body"
 * (measurements). Future report categories are added here, not to the drawer.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsHubScreen(
    onOpenDrawer: () -> Unit,
    onOpenMacros: () -> Unit,
    onOpenExtended: () -> Unit,
    onOpenMicros: () -> Unit,
    onOpenMeasurements: () -> Unit,
) {
    val help = LocalHelpState.current
    var showHelp by remember(help.enabled) { mutableStateOf(help.enabled) }
    val groups =
        listOf(
            ReportGroup(
                title = stringResource(R.string.reports_group_nutrition),
                entries =
                    listOf(
                        ReportEntry(
                            stringResource(R.string.reports_entry_macros_label),
                            stringResource(R.string.reports_entry_macros_subtitle),
                            onOpenMacros,
                        ),
                        ReportEntry(
                            stringResource(R.string.reports_entry_extended_label),
                            stringResource(R.string.reports_entry_extended_subtitle),
                            onOpenExtended,
                        ),
                        ReportEntry(
                            stringResource(R.string.reports_entry_micros_label),
                            stringResource(R.string.reports_entry_micros_subtitle),
                            onOpenMicros,
                        ),
                    ),
            ),
            ReportGroup(
                title = stringResource(R.string.reports_group_body),
                entries =
                    listOf(
                        ReportEntry(
                            stringResource(R.string.reports_entry_measurements_label),
                            stringResource(R.string.reports_entry_measurements_subtitle),
                            onOpenMeasurements,
                        ),
                    ),
            ),
        )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.reports_title)) },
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
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (showHelp) {
                item(key = "help") {
                    HelpPanel(
                        visible = true,
                        text = stringResource(R.string.help_text_reports_hub),
                        onDismiss = { showHelp = false },
                    )
                }
            }
            items(groups, key = { it.title }) { group ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(group.title, style = MaterialTheme.typography.titleMedium)
                    group.entries.forEach { entry ->
                        ReportEntryCard(entry)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportEntryCard(entry: ReportEntry) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = entry.onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(entry.label, style = MaterialTheme.typography.titleSmall)
                    Text(
                        entry.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(Icons.Default.ChevronRight, contentDescription = null)
            }
        }
    }
}
