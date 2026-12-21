package com.recomplog.chat.ui.reports

import android.content.Intent
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.recomplog.chat.R

/**
 * Consumes a report ViewModel's one-shot Share state: launches Android's
 * share sheet with [shareText] inline (`Intent.EXTRA_TEXT`, never a file
 * attachment — the Reports Share button only ever sends plain text), or
 * toasts [shareError]. No-op while both are null. Shared by all three report
 * screens (Nutrition daily, Micros, Measurements).
 */
@Composable
fun ShareTextEffect(
    shareText: String?,
    shareError: String?,
    onShareConsumed: () -> Unit,
    onErrorConsumed: () -> Unit,
) {
    val context = LocalContext.current
    val chooserTitle = stringResource(R.string.report_share_chooser_title)

    LaunchedEffect(shareText) {
        val text = shareText ?: return@LaunchedEffect
        val intent =
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
        onShareConsumed()
    }

    LaunchedEffect(shareError) {
        val message = shareError ?: return@LaunchedEffect
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        onErrorConsumed()
    }
}
