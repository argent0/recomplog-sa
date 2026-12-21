package com.recomplog.chat.ui.reports

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.recomplog.chat.R
import com.recomplog.chat.data.BodyMeasurement
import com.recomplog.chat.data.ExportReportType
import com.recomplog.chat.data.MeasurementMedian
import com.recomplog.chat.data.MeasurementMediansFetch
import com.recomplog.chat.data.MeasurementRegression
import com.recomplog.chat.data.MeasurementRegressionFetch
import com.recomplog.chat.data.MeasurementsFetch
import com.recomplog.chat.data.ReportClient
import com.recomplog.chat.data.ReportShareFetch
import com.recomplog.chat.data.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class MeasurementsUiState(
    val loading: Boolean = true,
    val current: List<BodyMeasurement> = emptyList(),
    /** Rolling medians, same shape as `body measurement medians --days N`. */
    val medians: List<MeasurementMedian> = emptyList(),
    val error: String? = null,
    val sharing: Boolean = false,
    val shareText: String? = null,
    val shareError: String? = null,
)

/**
 * Plot mode's OLS regression + 95% CI data, fetched lazily (only once the user opens Plot) and
 * cached — most screen visits never touch it, and it's a separate network round trip from
 * [MeasurementsUiState].
 */
data class RegressionUiState(
    val loading: Boolean = false,
    val regression: MeasurementRegression? = null,
    val error: String? = null,
)

private const val DAYS = 7
private const val WINDOW = 7

class MeasurementsViewModel(
    application: Application,
    private val settingsRepository: SettingsRepository,
    private val reportClient: ReportClient,
) : AndroidViewModel(application) {
    private fun str(resId: Int): String = getApplication<Application>().getString(resId)

    private val _uiState = MutableStateFlow(MeasurementsUiState())
    val uiState: StateFlow<MeasurementsUiState> = _uiState.asStateFlow()

    private val _regressionState = MutableStateFlow(RegressionUiState())
    val regressionState: StateFlow<RegressionUiState> = _regressionState.asStateFlow()

    init {
        refresh()
    }

    /** Fetches the Plot view's regression data on first use only; a no-op once cached or in flight. */
    fun loadRegressionIfNeeded() {
        if (_regressionState.value.regression != null || _regressionState.value.loading) return
        viewModelScope.launch {
            _regressionState.value = RegressionUiState(loading = true)
            val settings = settingsRepository.settings.first()
            _regressionState.value =
                when (val fetch = reportClient.fetchMeasurementRegression(DAYS)) {
                    is MeasurementRegressionFetch.Ok -> RegressionUiState(regression = fetch.regression)
                    is MeasurementRegressionFetch.Failed -> RegressionUiState(error = fetch.message)
                }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(loading = true, error = null)
            val settings = settingsRepository.settings.first()
            val measurementsFetch = reportClient.fetchMeasurements(DAYS)
            val mediansFetch = reportClient.fetchMeasurementMedians(DAYS, WINDOW)
            _uiState.value =
                when {
                    measurementsFetch is MeasurementsFetch.Failed ->
                        _uiState.value.copy(loading = false, error = measurementsFetch.message)
                    mediansFetch is MeasurementMediansFetch.Failed ->
                        _uiState.value.copy(loading = false, error = mediansFetch.message)
                    measurementsFetch is MeasurementsFetch.Ok && mediansFetch is MeasurementMediansFetch.Ok ->
                        _uiState.value.copy(
                            loading = false,
                            current = measurementsFetch.measurements,
                            medians = mediansFetch.medians,
                            error = null,
                        )
                    else -> _uiState.value.copy(loading = false, error = str(R.string.reports_unexpected_result))
                }
        }
    }

    fun shareReport() {
        if (_uiState.value.sharing) return
        _uiState.value = _uiState.value.copy(sharing = true)
        viewModelScope.launch {
            val settings = settingsRepository.settings.first()
            _uiState.value =
                when (
                    val fetch =
                        reportClient.shareText(ExportReportType.MEASUREMENTS, DAYS)
                ) {
                    is ReportShareFetch.Ok -> _uiState.value.copy(sharing = false, shareText = fetch.content)
                    is ReportShareFetch.Failed -> _uiState.value.copy(sharing = false, shareError = fetch.message)
                }
        }
    }

    fun shareHandled() {
        _uiState.value = _uiState.value.copy(shareText = null)
    }

    fun shareErrorHandled() {
        _uiState.value = _uiState.value.copy(shareError = null)
    }

    class Factory(
        private val application: Application,
        private val settingsRepository: SettingsRepository,
        private val reportClient: ReportClient,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(MeasurementsViewModel::class.java)) {
                return MeasurementsViewModel(application, settingsRepository, reportClient) as T
            }
            throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
        }
    }
}
