package com.recomplog.chat.ui.reports

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.recomplog.chat.R

/**
 * Friendly text for the per-day data-quality issue kind tags returned by the
 * `report/nutrition-daily` endpoints (same vocabulary as `recomplog report brief`).
 */
object IssueDescriptions {
    private val KNOWN =
        mapOf(
            "no_nutrition" to R.string.issue_no_nutrition,
            "incomplete_macros" to R.string.issue_incomplete_macros,
            "incomplete_extended_macros" to R.string.issue_incomplete_extended_macros,
            "composition_residual" to R.string.issue_composition_residual,
            "unit_mismatch" to R.string.issue_unit_mismatch,
            "invalid_scale" to R.string.issue_invalid_scale,
            "no_micronutrients" to R.string.issue_no_micronutrients,
            "legacy_micro_units" to R.string.issue_legacy_micro_units,
            "micro_unit_mismatch" to R.string.issue_micro_unit_mismatch,
        )

    @Composable
    fun describe(kind: String): String = KNOWN[kind]?.let { stringResource(it) } ?: humanize(kind)

    private fun humanize(kind: String): String =
        kind
            .split('_')
            .filter { it.isNotEmpty() }
            .joinToString(" ") { it.replaceFirstChar(Char::uppercase) }
}
