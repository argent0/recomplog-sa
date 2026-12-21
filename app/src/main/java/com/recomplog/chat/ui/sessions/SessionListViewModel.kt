package com.recomplog.chat.ui.sessions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.recomplog.chat.data.SessionEntity
import com.recomplog.chat.data.SessionRepository
import com.recomplog.chat.data.SessionWithCount
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SessionListViewModel(
    private val repository: SessionRepository,
) : ViewModel() {
    val sessions: StateFlow<List<SessionWithCount>> =
        repository
            .observeSessions()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun createSession(
        title: String?,
        onCreated: (SessionEntity) -> Unit,
    ) {
        viewModelScope.launch {
            val session = repository.createSession(title)
            onCreated(session)
        }
    }

    fun renameSession(
        id: String,
        title: String,
    ) {
        viewModelScope.launch {
            runCatching { repository.renameSession(id, title) }
        }
    }

    class Factory(
        private val repository: SessionRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(SessionListViewModel::class.java)) {
                return SessionListViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
        }
    }
}
