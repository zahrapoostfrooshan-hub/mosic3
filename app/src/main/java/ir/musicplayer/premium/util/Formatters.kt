package ir.musicplayer.premium.util

import java.util.Locale

object Formatters {
    fun duration(ms: Long): String {
        val total = ms.coerceAtLeast(0L) / 1000
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        else String.format(Locale.US, "%d:%02d", m, s)
    }

    /** Splits a total length into whole hours and minutes (minutes rounded up to at least 1 when > 0). */
    fun hoursMinutes(ms: Long): Pair<Int, Int> {
        val totalMin = (ms.coerceAtLeast(0L) / 60_000L).toInt()
        val minutes = if (totalMin == 0 && ms > 0) 1 else totalMin
        return Pair(minutes / 60, minutes % 60)
    }
}
