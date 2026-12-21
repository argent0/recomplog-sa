package com.recomplog.chat.data

import java.util.TimeZone
import kotlin.math.abs

/**
 * Format the device's current UTC offset as an RCL `TZ` token
 * (`-03`, `+05:30`). Hours are zero-padded to two digits when possible.
 */
fun deviceTzOffsetString(nowMillis: Long = System.currentTimeMillis()): String {
    val offsetMs = TimeZone.getDefault().getOffset(nowMillis)
    val totalMinutes = offsetMs / 60_000
    val sign = if (totalMinutes >= 0) "+" else "-"
    val absMinutes = abs(totalMinutes)
    val hours = absMinutes / 60
    val minutes = absMinutes % 60
    return if (minutes == 0) {
        "%s%02d".format(sign, hours)
    } else {
        "%s%02d:%02d".format(sign, hours, minutes)
    }
}
