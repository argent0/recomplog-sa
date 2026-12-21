package com.recomplog.chat.data

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.recomplog.chat.R

object SessionInfoFormat {
    fun windowOrDash(value: String?): String = value?.trim()?.takeIf { it.isNotEmpty() } ?: "—"

    /** [SessionEntity.hostState] is a local Room/Kotlin literal ("draft"/
     * "loaded"/"stale"), never host/server-originated — safe to localize
     * for display while the stored/queried value stays English. Plain
     * (non-Composable) resource-id mapping so it's unit-testable without a
     * Compose test harness; [hostLabel] is the thin Composable wrapper UI
     * code actually calls. */
    fun hostLabelRes(hostState: String): Int =
        when (hostState) {
            SessionEntity.HOST_STATE_STALE -> R.string.session_state_stale
            SessionEntity.HOST_STATE_LOADED -> R.string.session_state_loaded
            else -> R.string.session_state_draft
        }

    @Composable
    fun hostLabel(hostState: String): String = stringResource(hostLabelRes(hostState))
}
