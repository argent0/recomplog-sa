package com.recomplog.chat.ui.sessions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.recomplog.chat.data.DraftRepository
import com.recomplog.chat.data.RclEmit
import com.recomplog.chat.data.SessionEntity
import com.recomplog.chat.data.SessionRepository
import com.recomplog.chat.standalone.EngineClient
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SessionInfoUiState(
    val session: SessionEntity? = null,
    val rclText: String = "",
)

class SessionInfoViewModel(
    private val sessionId: String,
    private val sessionRepository: SessionRepository,
    private val draftRepository: DraftRepository,
    private val engine: EngineClient,
) : ViewModel() {
    val uiState: StateFlow<SessionInfoUiState> =
        combine(
            sessionRepository.observeSession(sessionId),
            draftRepository.observeDocument(sessionId),
        ) { session, document ->
            val rcl =
                if (document != null) {
                    runCatching { RclEmit.emitSource(document) }.getOrDefault("")
                } else {
                    ""
                }
            SessionInfoUiState(session = session, rclText = rcl)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SessionInfoUiState())

    init {
        refreshStatus()
    }

    fun refreshStatus() {
        viewModelScope.launch {
            val status = engine.uuidStatus(sessionId)
            sessionRepository.applyUuidStatus(sessionId, status)
        }
    }

    class Factory(
        private val sessionId: String,
        private val sessionRepository: SessionRepository,
        private val draftRepository: DraftRepository,
        private val engine: EngineClient,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(SessionInfoViewModel::class.java)) {
                return SessionInfoViewModel(
                    sessionId,
                    sessionRepository,
                    draftRepository,
                    engine,
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
        }
    }
}
