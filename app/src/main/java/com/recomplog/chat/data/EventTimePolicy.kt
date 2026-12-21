package com.recomplog.chat.data

/**
 * Local-midnight refuse for consumption event times (same policy as CLI/RCL).
 *
 * On the phone, event time is the draft `HH:MM` in the session document TZ.
 * `00:00` is refused unless [allowMidnight] is set on that item.
 */
object EventTimePolicy {
    const val MIDNIGHT_REFUSED_MESSAGE =
        "refusing consumption at local midnight (often a missing time-of-day). " +
            "Use a real clock time, or allow midnight on this item if you really mean 00:00 (discouraged)."

    /** True when the consumption time normalizes to local civil midnight. */
    fun isLocalMidnightTime(time: String): Boolean = RclEmit.normalizeTime(time) == "00:00"

    /**
     * @throws IllegalArgumentException when time is midnight and allow is false
     */
    fun refuseMidnight(
        time: String,
        allowMidnight: Boolean,
    ) {
        if (!allowMidnight && isLocalMidnightTime(time)) {
            throw IllegalArgumentException(MIDNIGHT_REFUSED_MESSAGE)
        }
    }
}
