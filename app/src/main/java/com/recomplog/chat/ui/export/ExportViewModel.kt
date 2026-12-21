package com.recomplog.chat.ui.export

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.recomplog.chat.R
import com.recomplog.chat.data.ExportClient
import com.recomplog.chat.data.ExportFormat
import com.recomplog.chat.data.ExportLogType
import com.recomplog.chat.data.ExportReportType
import com.recomplog.chat.data.ExportResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Range presets: previous week / two weeks / month / free-form. */
enum class ExportRangePreset(
    val days: Int?,
    val labelRes: Int,
) {
    PREVIOUS_WEEK(7, R.string.export_range_previous_week),
    TWO_WEEKS(14, R.string.export_range_two_weeks),
    MONTH(30, R.string.export_range_month),
    CUSTOM(null, R.string.export_range_custom),
}

/** raw log rows vs. a computed report. */
enum class ExportKind { LOG, REPORT }

data class ExportUiState(
    val kind: ExportKind = ExportKind.LOG,
    val logType: ExportLogType = ExportLogType.FOOD,
    val reportType: ExportReportType = ExportReportType.MACROS,
    val format: ExportFormat = ExportFormat.CSV,
    val rangePreset: ExportRangePreset = ExportRangePreset.PREVIOUS_WEEK,
    val customDays: String = "14",
    val isRunning: Boolean = false,
    val statusMessage: String? = null,
    val isError: Boolean = false,
    val share: ShareRequest? = null,
) {
    data class ShareRequest(
        val uri: Uri,
        val filename: String,
        val mimeType: String,
    )
}

/** Backs the standalone-only Export section on the Settings screen. */
class ExportViewModel(
    private val exportClient: ExportClient,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ExportUiState())
    val uiState: StateFlow<ExportUiState> = _uiState.asStateFlow()

    fun setKind(kind: ExportKind) {
        _uiState.value = _uiState.value.copy(kind = kind)
    }

    fun setLogType(logType: ExportLogType) {
        _uiState.value = _uiState.value.copy(logType = logType)
    }

    fun setReportType(reportType: ExportReportType) {
        _uiState.value = _uiState.value.copy(reportType = reportType)
    }

    fun setFormat(format: ExportFormat) {
        _uiState.value = _uiState.value.copy(format = format)
    }

    fun setRangePreset(preset: ExportRangePreset) {
        _uiState.value = _uiState.value.copy(rangePreset = preset)
    }

    fun setCustomDays(days: String) {
        _uiState.value = _uiState.value.copy(customDays = days.filter { it.isDigit() }.take(4))
    }

    fun runExport() {
        val state = _uiState.value
        val days = state.rangePreset.days ?: state.customDays.toIntOrNull()?.takeIf { it > 0 } ?: 7
        _uiState.value = state.copy(isRunning = true, statusMessage = null, isError = false)
        viewModelScope.launch {
            val result =
                when (state.kind) {
                    ExportKind.LOG -> exportClient.export(state.logType, state.format, days)
                    ExportKind.REPORT -> exportClient.exportReport(state.reportType, state.format, days)
                }
            when (result) {
                is ExportResult.Ok ->
                    _uiState.value =
                        _uiState.value.copy(
                            isRunning = false,
                            statusMessage = "${result.count} entries (${result.since} to ${result.until})",
                            isError = false,
                            share = ExportUiState.ShareRequest(result.uri, result.filename, result.mimeType),
                        )
                is ExportResult.Failed ->
                    _uiState.value =
                        _uiState.value.copy(
                            isRunning = false,
                            statusMessage = result.message,
                            isError = true,
                        )
            }
        }
    }

    /** Clears the pending share request once the composable has launched the share sheet. */
    fun shareHandled() {
        _uiState.value = _uiState.value.copy(share = null)
    }

    class Factory(
        private val exportClient: ExportClient,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(ExportViewModel::class.java)) {
                return ExportViewModel(exportClient) as T
            }
            throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
        }
    }
}
