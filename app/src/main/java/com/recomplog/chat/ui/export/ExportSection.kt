package com.recomplog.chat.ui.export

import android.content.Intent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.recomplog.chat.R
import com.recomplog.chat.data.ExportFormat
import com.recomplog.chat.data.ExportLogType
import com.recomplog.chat.data.ExportReportType

/**
 * Body of the Export screen (see [ExportScreen]). Picks log type, format, and range, runs the export,
 * then launches Android's share sheet on success.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportSection(viewModel: ExportViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val exportChooserTitleTemplate = stringResource(R.string.export_share_chooser_title)

    LaunchedEffect(state.share) {
        val share = state.share ?: return@LaunchedEffect
        val intent =
            Intent(Intent.ACTION_SEND).apply {
                type = share.mimeType
                putExtra(Intent.EXTRA_STREAM, share.uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        context.startActivity(Intent.createChooser(intent, exportChooserTitleTemplate.format(share.filename)))
        viewModel.shareHandled()
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.export_intro),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(12.dp))

        ChoiceRow(
            label = stringResource(R.string.export_kind_label),
            options =
                listOf(
                    ExportKind.LOG to stringResource(R.string.export_kind_log),
                    ExportKind.REPORT to stringResource(R.string.export_kind_report),
                ),
            selected = state.kind,
            onSelect = viewModel::setKind,
        )
        Spacer(modifier = Modifier.height(8.dp))
        when (state.kind) {
            ExportKind.LOG ->
                ChoiceRow(
                    label = stringResource(R.string.export_log_label),
                    options =
                        listOf(
                            ExportLogType.FOOD to stringResource(R.string.export_log_food),
                            ExportLogType.BODY to stringResource(R.string.export_log_body),
                        ),
                    selected = state.logType,
                    onSelect = viewModel::setLogType,
                )
            ExportKind.REPORT ->
                ChoiceRow(
                    label = stringResource(R.string.export_report_label),
                    options =
                        listOf(
                            ExportReportType.MACROS to stringResource(R.string.export_report_macros),
                            ExportReportType.EXTENDED to stringResource(R.string.export_report_extended),
                            ExportReportType.MICROS to stringResource(R.string.export_report_micros),
                            ExportReportType.MEASUREMENTS to stringResource(R.string.export_report_measurements),
                        ),
                    selected = state.reportType,
                    onSelect = viewModel::setReportType,
                )
        }
        Spacer(modifier = Modifier.height(8.dp))
        ChoiceRow(
            label = stringResource(R.string.export_format_label),
            options =
                listOf(
                    ExportFormat.CSV to stringResource(R.string.export_format_csv),
                    ExportFormat.TSV to stringResource(R.string.export_format_tsv),
                    ExportFormat.TEXT to stringResource(R.string.export_format_text),
                ),
            selected = state.format,
            onSelect = viewModel::setFormat,
        )
        Spacer(modifier = Modifier.height(8.dp))
        ChoiceRow(
            label = stringResource(R.string.export_range_label),
            options = ExportRangePreset.entries.map { it to stringResource(it.labelRes) },
            selected = state.rangePreset,
            onSelect = viewModel::setRangePreset,
        )
        if (state.rangePreset == ExportRangePreset.CUSTOM) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = state.customDays,
                onValueChange = viewModel::setCustomDays,
                label = { Text(stringResource(R.string.export_days_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = viewModel::runExport,
            enabled = !state.isRunning,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (state.isRunning) stringResource(R.string.export_button_running) else stringResource(R.string.export_button))
        }
        state.statusMessage?.let { message ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                message,
                style = MaterialTheme.typography.bodySmall,
                color = if (state.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun <T> ChoiceRow(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Column {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { (value, text) ->
                FilterChip(
                    selected = value == selected,
                    onClick = { onSelect(value) },
                    label = { Text(text) },
                )
            }
        }
    }
}
