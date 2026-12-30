package com.elakse.cube.core

import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToLong

enum class Penalty(val code: String) {
    None(""), Plus2("+2"), Dnf("DNF");
    companion object { fun of(code: String?) = entries.firstOrNull { it.code == code } ?: None }
}

/** Times are seconds as Double; a DNF is infinite, so it sorts last and never beats anything. */
object Times {
    const val MAX_MS = 86_400_000

    data class Parsed(val rawMs: Int, val penalty: Penalty)

    /** "12.34", "1:02.34", "14.34+" (the +2 is already included), "DNF" or "DNF(12.34)". */
    fun parse(value: String): Parsed {
        var t = value.trim()
        if (t.equals("DNF", true)) return Parsed(0, Penalty.Dnf)
        var penalty = Penalty.None
        val dnf = Regex("DNF\\((.+)\\)", RegexOption.IGNORE_CASE).matchEntire(t)
        if (dnf != null) { penalty = Penalty.Dnf; t = dnf.groupValues[1] } else if (t.endsWith("+")) { penalty = Penalty.Plus2; t = t.dropLast(1) }
        require(Regex("(?:\\d+:)?\\d+(?:\\.\\d{1,3})?").matches(t)) { "Invalid time: $value" }
        val parts = t.split(":")
        require(parts.size == 1 || parts[1].toDouble() < 60) { "Invalid seconds: $value" }
        val seconds = if (parts.size == 2) parts[0].toDouble() * 60 + parts[1].toDouble() else parts[0].toDouble()
        val ms = (seconds * 1000).roundToLong() - if (penalty == Penalty.Plus2) 2000 else 0
        require(ms in 0..MAX_MS) { "Time is out of range: $value" }
        return Parsed(ms.toInt(), penalty)
    }

    /** Digits typed as on a stackmat: "1234" is 12.34, "10234" is 1:02.34. */
    fun typed(digits: String): Double {
        val n = digits.padStart(3, '0')
        val seconds = n.dropLast(2)
        return (seconds.dropLast(2).ifEmpty { "0" }).toInt() * 60 + seconds.takeLast(2).toInt() + n.takeLast(2).toInt() / 100.0
    }

    /** A clock that is still running: always two decimals, cut and never rounded up, so it cannot show more than the time it will stop at. */
    fun running(ms: Long): String = format(ms / 10 / 100.0)

    fun format(seconds: Double?, digits: Int = 2): String {
        if (seconds == null || seconds.isNaN()) return "–"
        if (seconds.isInfinite()) return "DNF"
        val unit = 10.0.pow(digits)
        val ticks = (seconds * unit).roundToLong()
        val minute = (60 * unit).toLong()
        if (ticks < minute) return String.format(Locale.US, "%.${digits}f", ticks / unit)
        val rest = String.format(Locale.US, "%.${digits}f", (ticks % minute) / unit)
        return "${ticks / minute}:${rest.padStart(if (digits > 0) 3 + digits else 2, '0')}"
    }
}
