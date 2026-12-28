package com.elakse.cube.design

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Short dates and figures, written the same way everywhere. */
object Fmt {
    private val zone = ZoneId.systemDefault()
    private val near = DateTimeFormatter.ofPattern("d MMM", Locale.US)
    private val far = DateTimeFormatter.ofPattern("d MMM yy", Locale.US)
    private val clock = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

    fun day(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
    fun hour(ms: Long): String = Instant.ofEpochMilli(ms).atZone(zone).format(clock)
    fun date(day: LocalDate?): String {
        val today = LocalDate.now()
        return when { day == null -> "–"; day == today -> "Today"; day == today.minusDays(1) -> "Yesterday"; day.year == today.year -> day.format(near); else -> day.format(far) }
    }
    fun date(ms: Long?) = date(ms?.let(::day))
    /** How long ago, in as few characters as say it. */
    fun ago(ms: Long): String { val min = (System.currentTimeMillis() - ms) / 60_000; return if (min < 1) "Now" else if (min < 60) "$min min ago" else if (min < 1440) "${min / 60} h ago" else date(ms) }
    fun count(n: Int): String = String.format(Locale.US, "%,d", n)
    fun size(bytes: Long): String = if (bytes < 1_000_000_000) "${bytes / 1_000_000} MB" else String.format(Locale.US, "%.1f GB", bytes / 1e9)
}
