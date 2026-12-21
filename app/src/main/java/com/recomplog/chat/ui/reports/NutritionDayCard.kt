package com.recomplog.chat.ui.reports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.recomplog.chat.R

/** One entry in a [NutritionDayCard]'s body: either a metric row or a section header. */
sealed class DayRow {
    data class Metric(
        val label: String,
        val value: String,
    ) : DayRow()

    data class Section(
        val label: String,
    ) : DayRow()
}

/** "N items" / "1 item" label for a [NutritionDayCard] header. */
@Composable
fun itemCountLabel(count: Long): String = pluralStringResource(R.plurals.day_card_item_count, count.toInt(), count)

/**
 * One date-headed entry of a report: date/label header (+ optional [subtitle], + a
 * warning icon when [issues] is non-empty, tap for a friendly-text popup) and a
 * label/value row per tracked metric, optionally broken into [DayRow.Section]
 * headers. Shared by the macro, extended-macro, micronutrient, and measurements
 * report screens.
 */
@Composable
fun NutritionDayCard(
    date: String,
    rows: List<DayRow>,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    issues: List<String> = emptyList(),
    emptyMessage: String = stringResource(R.string.micro_no_data_logged),
) {
    var showIssues by remember { mutableStateOf(false) }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = date,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (issues.isNotEmpty()) {
                    val qualityIssuesCd = stringResource(R.string.day_card_quality_issues_cd)
                    IconButton(
                        onClick = { showIssues = true },
                        modifier = Modifier.semantics { contentDescription = qualityIssuesCd },
                    ) {
                        Icon(
                            Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
            if (rows.isEmpty()) {
                Text(
                    text = emptyMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    rows.forEach { row ->
                        when (row) {
                            is DayRow.Section ->
                                Text(
                                    text = row.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
                                )
                            is DayRow.Metric ->
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = row.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(text = row.value, style = MaterialTheme.typography.bodyMedium)
                                }
                        }
                    }
                }
            }
        }
    }

    if (showIssues) {
        AlertDialog(
            onDismissRequest = { showIssues = false },
            title = { Text(stringResource(R.string.day_card_quality_dialog_title, date)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    issues.forEach { kind ->
                        Text(IssueDescriptions.describe(kind), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showIssues = false }) { Text(stringResource(R.string.action_ok)) }
            },
        )
    }
}
