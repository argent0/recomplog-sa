package com.recomplog.chat.ui.sessions

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.recomplog.chat.R

enum class ComposerMode {
    MEAL,
    SCALE,
    SLEEP,
    ;

    val icon: ImageVector
        get() =
            when (this) {
                MEAL -> Icons.Default.Restaurant
                SCALE -> Icons.Default.MonitorWeight
                SLEEP -> Icons.Default.Bedtime
            }
}

@Composable
fun ComposerMode.label(): String =
    when (this) {
        ComposerMode.MEAL -> stringResource(R.string.mode_meal)
        ComposerMode.SCALE -> stringResource(R.string.chat_scale_label)
        ComposerMode.SLEEP -> stringResource(R.string.chat_sleep_label)
    }

enum class BodyField {
    WEIGHT_KG,
    BODY_FAT,
    MUSCLE,
    VISCERAL,
    RMR,
    TOTAL_SLEEP,
    REM,
    DEEP,
    AWAKE,
    HR,
    HYPOPNEA,
    RR,
    BEDTIME,
    WAKE,
    TIME_IN_BED,
    LIGHT,
    EFFICIENCY,
    SCORE,
    QUALITY,
    AWAKENINGS,
    NOTES,
}
