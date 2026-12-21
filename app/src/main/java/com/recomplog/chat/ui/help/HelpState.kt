package com.recomplog.chat.ui.help

import androidx.compose.runtime.compositionLocalOf

/**
 * Global "show help" default (persisted in [com.recomplog.chat.data.SettingsRepository])
 * plus its setter, provided once from `RecomplogNavHost` so every screen can
 * seed its own local overlay toggle without threading `SettingsRepository`
 * through each screen's ViewModel.
 */
data class HelpState(
    val enabled: Boolean,
    val setEnabled: (Boolean) -> Unit,
)

val LocalHelpState =
    compositionLocalOf<HelpState> {
        error("LocalHelpState not provided — wrap content in RecomplogNavHost's CompositionLocalProvider")
    }
