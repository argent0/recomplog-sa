package com.recomplog.chat.ui.reports

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.recomplog.chat.R
import com.recomplog.chat.data.MicroCell
import com.recomplog.chat.ui.help.HelpPanel
import com.recomplog.chat.ui.help.HelpToggleAction
import com.recomplog.chat.ui.help.LocalHelpState
import java.util.Locale

/**
 * Some catalog micronutrient names are full INFOODS definition sentences
 * (e.g. "vitamin A; calculated by summation of the vitamin A activities of
 * retinol and the active carotenoids be expressed in international units
 * instead of the default unit of micrograms."). Trim at the first `;` —
 * these entries consistently lead with the short common name.
 */
private fun shortMicroName(name: String): String {
    val cut = name.indexOf(';')
    if (cut <= 0) return name
    return name.substring(0, cut).trim().ifEmpty { name }
}

/** Minimum items per alphabetical section — sparser letters are merged into a range. */
private const val MIN_SECTION_SIZE = 3

private fun sectionLetter(label: String): Char = label.firstOrNull()?.uppercaseChar()?.takeIf { it.isLetter() } ?: '#'

private fun microMetricRow(cell: MicroCell): DayRow.Metric =
    DayRow.Metric(
        shortMicroName(cell.name),
        "${String.format(Locale.US, "%.2f", cell.totalAmount)} ${cell.unit}",
    )

/** Cells already arrive alphabetically sorted by name; group into A/B/C-style sections. */
private fun groupedMicroRows(cells: List<MicroCell>): List<DayRow> {
    if (cells.isEmpty()) return emptyList()
    val byLetter = cells.groupBy { sectionLetter(shortMicroName(it.name)) }.toList()

    val rows = mutableListOf<DayRow>()
    var bucketLetters = mutableListOf<Char>()
    var bucketCells = mutableListOf<MicroCell>()

    fun flushBucket() {
        if (bucketCells.isEmpty()) return
        val label =
            if (bucketLetters.size <= 1) {
                bucketLetters.first().toString()
            } else {
                "${bucketLetters.first()}–${bucketLetters.last()}"
            }
        rows += DayRow.Section(label)
        bucketCells.forEach { rows += microMetricRow(it) }
        bucketLetters = mutableListOf()
        bucketCells = mutableListOf()
    }

    byLetter.forEach { (letter, cellsForLetter) ->
        bucketLetters += letter
        bucketCells += cellsForLetter
        if (bucketCells.size >= MIN_SECTION_SIZE) flushBucket()
    }
    flushBucket()
    return rows
}

private data class MicroFilterOption(
    val key: String,
    val label: String,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MicroDailyReportScreen(
    viewModel: MicroDailyReportViewModel,
    onBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showFilter by remember { mutableStateOf(false) }
    val help = LocalHelpState.current
    var showHelp by remember(help.enabled) { mutableStateOf(help.enabled) }

    ShareTextEffect(
        shareText = uiState.shareText,
        shareError = uiState.shareError,
        onShareConsumed = viewModel::shareHandled,
        onErrorConsumed = viewModel::shareErrorHandled,
    )

    val allOptions =
        remember(uiState.days) {
            uiState.days
                .flatMap { it.cells }
                .distinctBy { it.key }
                .map { MicroFilterOption(it.key, shortMicroName(it.name)) }
                .sortedBy { it.label.lowercase() }
        }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.reports_entry_micros_label)) },
                navigationIcon = {
                    val backCd = stringResource(R.string.cd_back)
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = backCd)
                    }
                },
                actions = {
                    HelpToggleAction(visible = showHelp, onToggle = { showHelp = !showHelp })
                    if (allOptions.isNotEmpty()) {
                        val filterCd = stringResource(R.string.micro_filter_cd)
                        IconButton(onClick = { showFilter = true }) {
                            Icon(Icons.Default.FilterList, contentDescription = filterCd)
                        }
                    }
                    val shareCd = stringResource(R.string.report_share_cd)
                    IconButton(onClick = viewModel::shareReport, enabled = !uiState.sharing) {
                        Icon(Icons.Default.Share, contentDescription = shareCd)
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            HelpPanel(
                visible = showHelp,
                text = stringResource(R.string.help_text_reports_micros),
                onDismiss = { showHelp = false },
                modifier = Modifier.padding(16.dp, 16.dp, 16.dp, 0.dp),
            )
            if (uiState.selectedKeys.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.micro_showing_count, uiState.selectedKeys.size, allOptions.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = { viewModel.setSelectedKeys(emptySet()) },
                    ) { Text(stringResource(R.string.micro_clear_button)) }
                }
            }
            when {
                uiState.loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                uiState.error != null -> {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(uiState.error.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                uiState.days.isEmpty() -> {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(stringResource(R.string.reports_no_days), style = MaterialTheme.typography.titleMedium)
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(uiState.days, key = { it.date }) { day ->
                            val selected = uiState.selectedKeys
                            val rows =
                                if (selected.isEmpty()) {
                                    groupedMicroRows(day.cells)
                                } else {
                                    day.cells.filter { it.key in selected }.map { microMetricRow(it) }
                                }
                            NutritionDayCard(
                                date = day.date,
                                subtitle = itemCountLabel(day.totalConsumedItems),
                                rows = rows,
                                issues = day.issues,
                                emptyMessage =
                                    if (selected.isEmpty()) {
                                        stringResource(R.string.micro_no_data_logged)
                                    } else {
                                        stringResource(R.string.micro_none_selected_logged)
                                    },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showFilter) {
        MicroFilterDialog(
            options = allOptions,
            selected = uiState.selectedKeys,
            onDismiss = { showFilter = false },
            onApply = { keys ->
                viewModel.setSelectedKeys(keys)
                showFilter = false
            },
        )
    }
}

@Composable
private fun MicroFilterDialog(
    options: List<MicroFilterOption>,
    selected: Set<String>,
    onDismiss: () -> Unit,
    onApply: (Set<String>) -> Unit,
) {
    var working by remember { mutableStateOf(selected) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.micro_filter_cd)) },
        text = {
            Column {
                Row {
                    TextButton(
                        onClick = { working = options.map { it.key }.toSet() },
                    ) { Text(stringResource(R.string.micro_select_all)) }
                    TextButton(onClick = { working = emptySet() }) { Text(stringResource(R.string.micro_clear_button)) }
                }
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                    items(options, key = { it.key }) { option ->
                        val isChecked = option.key in working
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clickable {
                                        working = if (isChecked) working - option.key else working + option.key
                                    },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = isChecked, onCheckedChange = null)
                            Spacer(Modifier.width(8.dp))
                            Text(option.label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(working) }) { Text(stringResource(R.string.micro_apply)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
