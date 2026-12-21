package com.recomplog.chat.ui.reports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.recomplog.chat.R
import com.recomplog.chat.data.MacroTotals
import com.recomplog.chat.data.NutritionDayEntry
import com.recomplog.chat.ui.help.HelpPanel
import com.recomplog.chat.ui.help.HelpToggleAction
import com.recomplog.chat.ui.help.LocalHelpState
import java.util.Locale

/** One tracked metric column: label resource, formatted unit suffix, decimals, and how to pull it from [MacroTotals]. */
data class MacroColumn(
    val labelRes: Int,
    val unit: String,
    val decimals: Int,
    val select: (MacroTotals) -> Double?,
)

val macroColumns =
    listOf(
        MacroColumn(R.string.macro_calories, "kcal", 0) { it.energyKcal },
        MacroColumn(R.string.macro_protein, "g", 1) { it.proteinG },
        MacroColumn(R.string.macro_carbs, "g", 1) { it.carbohydratesG },
        MacroColumn(R.string.macro_fat, "g", 1) { it.fatG },
        MacroColumn(R.string.macro_fiber, "g", 1) { it.fiberG },
        MacroColumn(R.string.macro_sugars, "g", 1) { it.sugarsG },
    )

val extendedMacroColumns =
    listOf(
        MacroColumn(R.string.macro_saturated_fat, "g", 1) { it.saturatedFatG },
        MacroColumn(R.string.macro_trans_fat, "g", 1) { it.transFatG },
        MacroColumn(R.string.macro_monounsaturated_fat, "g", 1) { it.monounsaturatedFatG },
        MacroColumn(R.string.macro_polyunsaturated_fat, "g", 1) { it.polyunsaturatedFatG },
        MacroColumn(R.string.macro_cholesterol, "mg", 0) { it.cholesterolMg },
        MacroColumn(R.string.macro_added_sugars, "g", 1) { it.addedSugarsG },
    )

@Composable
private fun formatColumn(
    column: MacroColumn,
    totals: MacroTotals,
): DayRow.Metric {
    val value = column.select(totals)
    val text = if (value == null) "–" else "${String.format(Locale.US, "%.${column.decimals}f", value)} ${column.unit}"
    return DayRow.Metric(stringResource(column.labelRes), text)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NutritionDailyReportScreen(
    title: String,
    columns: List<MacroColumn>,
    viewModel: NutritionDailyReportViewModel,
    onBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val help = LocalHelpState.current
    var showHelp by remember(help.enabled) { mutableStateOf(help.enabled) }

    ShareTextEffect(
        shareText = uiState.shareText,
        shareError = uiState.shareError,
        onShareConsumed = viewModel::shareHandled,
        onErrorConsumed = viewModel::shareErrorHandled,
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    val backCd = stringResource(R.string.cd_back)
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = backCd)
                    }
                },
                actions = {
                    HelpToggleAction(visible = showHelp, onToggle = { showHelp = !showHelp })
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
                text = stringResource(R.string.help_text_reports_daily),
                onDismiss = { showHelp = false },
                modifier = Modifier.padding(16.dp, 16.dp, 16.dp, 0.dp),
            )
            Box(modifier = Modifier.weight(1f)) {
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
                            items(uiState.days, key = { it.date }) { day: NutritionDayEntry ->
                                NutritionDayCard(
                                    date = day.date,
                                    subtitle = itemCountLabel(day.totalConsumedItems),
                                    rows = columns.map { formatColumn(it, day.totals) },
                                    issues = day.issues,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
