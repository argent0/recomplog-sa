package com.recomplog.chat.data

/**
 * Sleep duration strings as stored/emitted in RCL (`7h 30m`, `7:30`, bare minutes).
 */
object SleepDuration {
    fun formatMinutes(total: Int): String {
        require(total >= 0) { "duration cannot be negative" }
        val h = total / 60
        val m = total % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }

    fun parseToMinutes(raw: String): Int? {
        val s = raw.trim().lowercase()
        if (s.isEmpty()) return null
        s.toIntOrNull()?.let { n ->
            require(n >= 0) { "duration cannot be negative" }
            return n
        }
        if (':' in s) {
            val parts = s.split(':')
            require(parts.size == 2 || parts.size == 3) { "invalid duration '$raw'" }
            val h = parts[0].trim().toIntOrNull()
            val m = parts[1].trim().toIntOrNull()
            require(h != null && m != null && h >= 0 && m >= 0) { "invalid duration '$raw'" }
            return h * 60 + m
        }
        val compact = s.replace(" ", "")
        val match = Regex("""^(?:(\d+)h)?(?:(\d+)m)?$""").matchEntire(compact)
        if (match != null && compact.isNotEmpty() && compact.any { it.isDigit() }) {
            val h = match.groupValues[1].toIntOrNull() ?: 0
            val m = match.groupValues[2].toIntOrNull() ?: 0
            return h * 60 + m
        }
        throw IllegalArgumentException("invalid duration '$raw'")
    }

    /** Blank → null; otherwise RCL canonical `Xh Ym`. */
    fun normalize(raw: String): String? {
        val t = raw.trim()
        if (t.isEmpty()) return null
        val mins = parseToMinutes(t) ?: return null
        return formatMinutes(mins)
    }
}
