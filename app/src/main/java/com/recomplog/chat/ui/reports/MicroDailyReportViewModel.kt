package com.recomplog.chat.ui.reports

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.recomplog.chat.data.ExportReportType
import com.recomplog.chat.data.MicroDailyFetch
import com.recomplog.chat.data.MicroDayEntry
import com.recomplog.chat.data.ReportClient
import com.recomplog.chat.data.ReportShareFetch
import com.recomplog.chat.data.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class MicroDailyUiState(
    val loading: Boolean = true,
    val days: List<MicroDayEntry> = emptyList(),
    val error: String? = null,
    /** Micronutrient keys to show, or empty to show all (grouped alphabetically). */
    val selectedKeys: Set<String> = emptySet(),
    val sharing: Boolean = false,
    val shareText: String? = null,
    val shareError: String? = null,
)

private const val DEFAULT_DAYS = 7

class MicroDailyReportViewModel(
    application: Application,
    private val settingsRepository: SettingsRepository,
    private val reportClient: ReportClient,
) : AndroidViewModel(application) {
    private fun str(resId: Int): String = getApplication<Application>().getString(resId)

    private val _uiState = MutableStateFlow(MicroDailyUiState())
    val uiState: StateFlow<MicroDailyUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(loading = true, error = null)
            val settings = settingsRepository.settings.first()
            val fetch = reportClient.fetchMicros(DEFAULT_DAYS)
            _uiState.value =
                when (fetch) {
                    is MicroDailyFetch.Ok ->
                        _uiState.value.copy(
                            loading = false,
                            days = fetch.days.sortedByDescending { it.date },
                            error = null,
                        )
                    is MicroDailyFetch.Failed -> _uiState.value.copy(loading = false, error = fetch.message)
                }
        }
    }

    fun setSelectedKeys(keys: Set<String>) {
        _uiState.value = _uiState.value.copy(selectedKeys = keys)
    }

    fun shareReport() {
        if (_uiState.value.sharing) return
        _uiState.value = _uiState.value.copy(sharing = true)
        viewModelScope.launch {
            val settings = settingsRepository.settings.first()
            _uiState.value =
                when (
                    val fetch =
                        reportClient.shareText(ExportReportType.MICROS, DEFAULT_DAYS)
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
            if (modelClass.isAssignableFrom(MicroDailyReportViewModel::class.java)) {
                return MicroDailyReportViewModel(application, settingsRepository, reportClient) as T
            }
            throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
        }
    }
}
