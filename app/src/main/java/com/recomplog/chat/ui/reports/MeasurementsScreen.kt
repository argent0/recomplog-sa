package com.recomplog.chat.ui.reports

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.recomplog.chat.R
import com.recomplog.chat.data.MeasurementLike
import com.recomplog.chat.data.MeasurementMedian
import com.recomplog.chat.data.MeasurementRegression
import com.recomplog.chat.data.RegressionSeries
import com.recomplog.chat.ui.help.HelpPanel
import com.recomplog.chat.ui.help.HelpToggleAction
import com.recomplog.chat.ui.help.LocalHelpState
import java.util.Locale

private fun fmt1(v: Double?): String = if (v == null) "–" else String.format(Locale.US, "%.1f", v)

private fun fmt2(v: Double): String = String.format(Locale.US, "%.2f", v)

/**
 * Rotates a short axis-tick label 90° (reading bottom-to-top) and swaps its measured
 * width/height so the layout box shrinks to the label's *height*, not its original width —
 * used to keep the y-axis label column narrow regardless of how wide the value text is.
 */
private fun Modifier.rotatedTickLabel(): Modifier =
    this
        .layout { measurable, constraints ->
            val placeable = measurable.measure(constraints.copy(minWidth = 0, maxHeight = constraints.maxWidth))
            layout(placeable.height, placeable.width) {
                placeable.place(
                    x = -(placeable.width / 2 - placeable.height / 2),
                    y = -(placeable.height / 2 - placeable.width / 2),
                )
            }
        }.graphicsLayer { rotationZ = -90f }

/**
 * Axis tick labels for a plot: day-of-month only if every date shares one calendar month
 * (e.g. "29"), else "M/D" (e.g. "8/29") — never a year, mirroring `report_html.rs`'s
 * `short_date_labels`. Falls back to the raw string for anything not in `YYYY-MM-DD` form.
 */
private fun shortDateLabels(dates: List<String>): List<String> {
    val parts = dates.map { it.split("-") }
    val valid = parts.filter { it.size == 3 }
    val sameMonth =
        valid.isEmpty() ||
            valid.first().let { first -> valid.all { it[0] == first[0] && it[1] == first[1] } }
    return parts.map { p ->
        if (p.size != 3) {
            p.joinToString("-")
        } else if (sameMonth) {
            p[2].toIntOrNull()?.toString() ?: p.joinToString("-")
        } else {
            val month = p[1].toIntOrNull()
            val day = p[2].toIntOrNull()
            if (month != null && day != null) "$month/$day" else p.joinToString("-")
        }
    }
}

@Composable
private fun measurementRows(m: MeasurementLike): List<DayRow> {
    val rows = mutableListOf<DayRow>()
    m.weightKg?.let { rows += DayRow.Metric(stringResource(R.string.measurements_metric_weight), "${fmt1(it)} kg") }
    m.bodyFatPct?.let { rows += DayRow.Metric(stringResource(R.string.measurements_metric_bodyfat), "${fmt1(it)} %") }
    m.skeletalMusclePct?.let { rows += DayRow.Metric(stringResource(R.string.measurements_metric_muscle), "${fmt1(it)} %") }
    m.visceralFatLevel?.let { rows += DayRow.Metric(stringResource(R.string.measurements_metric_visceral), it.toString()) }
    m.restingMetabolismKcal?.let { rows += DayRow.Metric(stringResource(R.string.measurements_metric_rmr), "$it kcal") }
    return rows
}

/**
 * One row per calendar day: keeps the first (most recent) entry per date — [measurements] must
 * already be sorted newest-first per date, as the server returns them. Medians are already
 * one row per day, so this is only needed for the raw (non-median) list.
 */
private fun <T : MeasurementLike> collapseToLatestPerDay(measurements: List<T>): List<T> = measurements.distinctBy { it.date }

private data class TableColumn<T>(
    val labelRes: Int,
    val width: Dp,
    val cell: (T) -> String,
)

private val baseTableColumns =
    listOf<TableColumn<MeasurementLike>>(
        TableColumn(R.string.measurements_col_date, 88.dp) { it.date },
        TableColumn(R.string.measurements_col_weight_short, 56.dp) { fmt1(it.weightKg) },
        TableColumn(R.string.measurements_col_bf_short, 52.dp) { fmt1(it.bodyFatPct) },
        TableColumn(R.string.measurements_col_muscle_short, 60.dp) { fmt1(it.skeletalMusclePct) },
        TableColumn(R.string.measurements_col_visceral_short, 48.dp) { it.visceralFatLevel?.toString() ?: "–" },
        TableColumn(R.string.measurements_col_rmr_short, 64.dp) { it.restingMetabolismKcal?.toString() ?: "–" },
    )

private val medianExtraColumn: TableColumn<MeasurementLike> =
    TableColumn(R.string.measurements_col_n, 32.dp) { (it as? MeasurementMedian)?.n?.toString() ?: "–" }

/** The three mutually exclusive ways to view a measurement series. */
private enum class DisplayMode { Cards, Table, Plot }

@Composable
private fun DisplayMode.label(): String =
    when (this) {
        DisplayMode.Cards -> stringResource(R.string.display_mode_cards)
        DisplayMode.Table -> stringResource(R.string.display_mode_table)
        DisplayMode.Plot -> stringResource(R.string.display_mode_plot)
    }

/** Fixed colors matching `report html`'s `regressionChart` — always green regardless of metric. */
private val RegressionLineColor = Color(0xFF81C784)
private val RegressionBandColor = Color(0x5981C784)

/**
 * One plottable body-composition field: label/unit for display, the extractor into
 * [MeasurementRegression], and an observed-point color. The first three colors match
 * `report_html.rs`'s hardcoded hex for weight/body-fat/muscle% (`#5b9fd4`/`#d4a05b`/`#7bd45b`)
 * for visual continuity between phone and desktop; the rest are new but palette-consistent
 * since `report html` never charts them.
 */
private enum class PlotMetric(
    val labelRes: Int,
    val unit: String,
    val extractor: (MeasurementRegression) -> RegressionSeries?,
    val color: Color,
) {
    Weight(R.string.measurements_metric_weight, "kg", { it.weightKg }, Color(0xFF5B9FD4)),
    BodyFat(R.string.measurements_metric_bodyfat, "%", { it.bodyFatPct }, Color(0xFFD4A05B)),
    MuscleMass(R.string.measurements_metric_muscle, "%", { it.skeletalMusclePct }, Color(0xFF7BD45B)),
    Visceral(R.string.measurements_metric_visceral, "", { it.visceralFatLevel }, Color(0xFF9575CD)),
    Rmr(R.string.measurements_metric_rmr, "kcal", { it.restingMetabolismKcal }, Color(0xFFE57373)),
}

@Composable
private fun <T : MeasurementLike> MeasurementsTable(
    rows: List<T>,
    columns: List<TableColumn<MeasurementLike>>,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(modifier = Modifier.horizontalScroll(rememberScrollState()).padding(16.dp)) {
            Row {
                columns.forEach { col ->
                    Text(
                        text = stringResource(col.labelRes),
                        modifier = Modifier.width(col.width),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            rows.forEach { m ->
                Row(modifier = Modifier.padding(vertical = 4.dp)) {
                    columns.forEach { col ->
                        Text(
                            text = col.cell(m),
                            modifier = Modifier.width(col.width),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun <T : MeasurementLike> MeasurementCards(
    entries: List<T>,
    subtitleFor: (T) -> String?,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(entries, key = { it.id }) { m ->
            NutritionDayCard(
                date = m.date,
                subtitle = subtitleFor(m),
                rows = measurementRows(m),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MetricPicker(
    selected: PlotMetric,
    onSelect: (PlotMetric) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
    ) {
        OutlinedTextField(
            value = stringResource(selected.labelRes),
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text(stringResource(R.string.measurements_metric_label)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier =
                Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable, true)
                    .fillMaxWidth(),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            PlotMetric.entries.forEach { metric ->
                DropdownMenuItem(
                    text = { Text(stringResource(metric.labelRes)) },
                    onClick = {
                        onSelect(metric)
                        expanded = false
                    },
                )
            }
        }
    }
}

/**
 * One metric's scatter + OLS regression line + 95% CI band, mirroring `report html`'s
 * `regressionChart` draw order exactly: CI band, then regression line (both fixed green,
 * regardless of metric), then observed points in [PlotMetric.color] with no connecting line
 * between them. X positions are evenly spaced by index (categorical, like Chart.js's labels
 * array) — gaps from filtered-out null days are simply absent columns, not stretched
 * proportionally to elapsed time.
 */
@Composable
private fun MeasurementPlot(
    series: RegressionSeries?,
    metric: PlotMetric,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            val metricLabel = stringResource(metric.labelRes)
            val title =
                if (series?.rSquared != null) {
                    "$metricLabel · R² = ${fmt2(series.rSquared)}"
                } else {
                    metricLabel
                }
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            val n = series?.values?.size ?: 0
            if (n < 2) {
                Text(
                    if (n ==
                        0
                    ) {
                        stringResource(R.string.measurements_no_data)
                    } else {
                        stringResource(R.string.measurements_not_enough_trend)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                checkNotNull(series)
                val allY = series.values + series.ciLo.filterNotNull() + series.ciHi.filterNotNull()
                val minV = allY.min()
                val maxV = allY.max()
                val pad = ((maxV - minV).takeIf { it > 0.0 } ?: 1.0) * 0.1
                val yMin = minV - pad
                val yMax = maxV + pad
                val unitSuffix = if (metric.unit.isNotEmpty()) " ${metric.unit}" else ""
                val description =
                    stringResource(R.string.measurements_plot_cd, metricLabel, n, fmt1(minV), fmt1(maxV), unitSuffix)
                // Same 3 indices drive both the vertical grid lines and the x-axis tick labels
                // below, so the two stay aligned.
                val tickIndices = if (n > 2) listOf(0, n / 2, n - 1) else listOf(0, n - 1)
                val gridColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f)

                Row(modifier = Modifier.fillMaxWidth().height(200.dp)) {
                    Column(
                        modifier = Modifier.width(20.dp).fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(fmt1(yMax), style = MaterialTheme.typography.labelSmall, modifier = Modifier.rotatedTickLabel())
                        Text(
                            fmt1((yMin + yMax) / 2.0),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.rotatedTickLabel(),
                        )
                        Text(fmt1(yMin), style = MaterialTheme.typography.labelSmall, modifier = Modifier.rotatedTickLabel())
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Canvas(
                        modifier =
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .semantics { contentDescription = description },
                    ) {
                        fun yToPx(value: Double): Float {
                            val t = ((value - yMin) / (yMax - yMin)).toFloat()
                            return size.height * (1f - t)
                        }

                        fun xToPx(i: Int): Float = size.width * (i.toFloat() / (n - 1).toFloat())

                        for (fraction in listOf(0f, 0.5f, 1f)) {
                            val y = size.height * fraction
                            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5f)
                        }
                        for (i in tickIndices) {
                            val x = xToPx(i)
                            drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.5f)
                        }

                        val ciLo = series.ciLo
                        val ciHi = series.ciHi
                        if (ciLo.all { it != null } && ciHi.all { it != null }) {
                            val band = Path()
                            for (i in 0 until n) {
                                val point = Offset(xToPx(i), yToPx(ciHi[i]!!))
                                if (i == 0) band.moveTo(point.x, point.y) else band.lineTo(point.x, point.y)
                            }
                            for (i in n - 1 downTo 0) {
                                band.lineTo(xToPx(i), yToPx(ciLo[i]!!))
                            }
                            band.close()
                            drawPath(band, color = RegressionBandColor)
                        }

                        var prev: Offset? = null
                        for (i in 0 until n) {
                            val regY = series.reg.getOrNull(i)
                            if (regY == null) {
                                prev = null
                                continue
                            }
                            val point = Offset(xToPx(i), yToPx(regY))
                            prev?.let { drawLine(RegressionLineColor, it, point, strokeWidth = 4f) }
                            prev = point
                        }

                        for (i in 0 until n) {
                            drawCircle(metric.color, radius = 6f, center = Offset(xToPx(i), yToPx(series.values[i])))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth().padding(start = 28.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    val xLabels = shortDateLabels(series.dates)
                    tickIndices.forEach { i ->
                        Text(xLabels[i], style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeasurementsScreen(
    viewModel: MeasurementsViewModel,
    onBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val regressionState by viewModel.regressionState.collectAsStateWithLifecycle()
    var mode by remember { mutableStateOf(DisplayMode.Cards) }
    var showMedians by remember { mutableStateOf(false) }
    var plotMetric by remember { mutableStateOf(PlotMetric.Weight) }
    val help = LocalHelpState.current
    var showHelp by remember(help.enabled) { mutableStateOf(help.enabled) }

    LaunchedEffect(mode) {
        if (mode == DisplayMode.Plot) {
            viewModel.loadRegressionIfNeeded()
        }
    }

    ShareTextEffect(
        shareText = uiState.shareText,
        shareError = uiState.shareError,
        onShareConsumed = viewModel::shareHandled,
        onErrorConsumed = viewModel::shareErrorHandled,
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.measurements_title)) },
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
                text = stringResource(R.string.help_text_measurements),
                onDismiss = { showHelp = false },
                modifier = Modifier.padding(16.dp, 8.dp, 16.dp, 0.dp),
            )
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    DisplayMode.entries.forEachIndexed { index, entry ->
                        SegmentedButton(
                            selected = mode == entry,
                            onClick = { mode = entry },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = DisplayMode.entries.size),
                            label = { Text(entry.label()) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = showMedians,
                        enabled = mode != DisplayMode.Plot,
                        onClick = { showMedians = !showMedians },
                        label = { Text(stringResource(R.string.measurements_median_chip)) },
                    )
                    if (mode == DisplayMode.Plot) {
                        Text(
                            stringResource(R.string.measurements_trend_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (mode == DisplayMode.Plot) {
                    Spacer(modifier = Modifier.height(8.dp))
                    MetricPicker(selected = plotMetric, onSelect = { plotMetric = it })
                }
            }

            val activeCount = if (showMedians) uiState.medians.size else uiState.current.size
            when {
                mode == DisplayMode.Plot -> {
                    when {
                        regressionState.loading -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                        regressionState.error != null -> {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(24.dp),
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(regressionState.error.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        else -> {
                            val series = regressionState.regression?.let { plotMetric.extractor(it) }
                            Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                                MeasurementPlot(series, plotMetric)
                            }
                        }
                    }
                }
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
                activeCount == 0 -> {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(stringResource(R.string.measurements_no_data), style = MaterialTheme.typography.titleMedium)
                    }
                }
                showMedians -> {
                    if (mode == DisplayMode.Table) {
                        Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                            MeasurementsTable(uiState.medians, baseTableColumns + medianExtraColumn)
                        }
                    } else {
                        val medianN = stringResource(R.string.measurements_median_n)
                        MeasurementCards(uiState.medians) { medianN.format(it.n) }
                    }
                }
                else -> {
                    if (mode == DisplayMode.Table) {
                        Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                            MeasurementsTable(collapseToLatestPerDay(uiState.current), baseTableColumns)
                        }
                    } else {
                        MeasurementCards(uiState.current) { null }
                    }
                }
            }
        }
    }
}
