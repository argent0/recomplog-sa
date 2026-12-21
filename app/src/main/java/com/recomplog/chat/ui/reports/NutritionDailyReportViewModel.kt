package com.recomplog.chat.ui.reports

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.recomplog.chat.data.ExportReportType
import com.recomplog.chat.data.NutritionDailyFetch
import com.recomplog.chat.data.NutritionDayEntry
import com.recomplog.chat.data.ReportClient
import com.recomplog.chat.data.ReportShareFetch
import com.recomplog.chat.data.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

enum class NutritionDailySection { MACROS, EXTENDED }

data class NutritionDailyUiState(
    val loading: Boolean = true,
    val days: List<NutritionDayEntry> = emptyList(),
    val error: String? = null,
    val sharing: Boolean = false,
    val shareText: String? = null,
    val shareError: String? = null,
)

private const val DEFAULT_DAYS = 7

class NutritionDailyReportViewModel(
    application: Application,
    private val section: NutritionDailySection,
    private val settingsRepository: SettingsRepository,
    private val reportClient: ReportClient,
) : AndroidViewModel(application) {
    private fun str(resId: Int): String = getApplication<Application>().getString(resId)

    private val _uiState = MutableStateFlow(NutritionDailyUiState())
    val uiState: StateFlow<NutritionDailyUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(loading = true, error = null)
            val settings = settingsRepository.settings.first()
            val fetch =
                when (section) {
                    NutritionDailySection.MACROS ->
                        reportClient.fetchMacros(DEFAULT_DAYS)
                    NutritionDailySection.EXTENDED ->
                        reportClient.fetchExtended(DEFAULT_DAYS)
                }
            _uiState.value =
                when (fetch) {
                    is NutritionDailyFetch.Ok ->
                        NutritionDailyUiState(loading = false, days = fetch.days.sortedByDescending { it.date })
                    is NutritionDailyFetch.Failed -> NutritionDailyUiState(loading = false, error = fetch.message)
                }
        }
    }

    fun shareReport() {
        if (_uiState.value.sharing) return
        val reportType =
            when (section) {
                NutritionDailySection.MACROS -> ExportReportType.MACROS
                NutritionDailySection.EXTENDED -> ExportReportType.EXTENDED
            }
        _uiState.value = _uiState.value.copy(sharing = true)
        viewModelScope.launch {
            val settings = settingsRepository.settings.first()
            _uiState.value =
                when (val fetch = reportClient.shareText(reportType, DEFAULT_DAYS)) {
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
        private val section: NutritionDailySection,
        private val settingsRepository: SettingsRepository,
        private val reportClient: ReportClient,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(NutritionDailyReportViewModel::class.java)) {
                return NutritionDailyReportViewModel(application, section, settingsRepository, reportClient) as T
            }
            throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
        }
    }
}
