package com.elakse.cube.stats

import com.elakse.cube.core.Stats
import com.elakse.cube.data.History
import com.elakse.cube.design.Fmt
import java.time.LocalDate

/** Everything the Stats screen shows for the last [range] solves (0 for all), worked out off the main thread. */
class Figures(val history: History, val range: Int) {
    class Line(val at: FloatArray, val value: DoubleArray)
    class Record(val value: Double, val date: Long?)

    private val from = if (range == 0) 0 else maxOf(0, history.size - range)
    val values: DoubleArray = history.values.copyOfRange(from, history.size)
    val mean = Stats.mean(values)
    /** Vertical limits that leave the odd very slow solve out of the picture. */
    val low: Double; val high: Double
    val dots: Line
    val lines: Map<Int, Line>
    val bins = Stats.distribution(values)
    val records: List<Record> = Stats.records(history.values).takeLast(6).reversed().map { Record(history.values[it], history.solves[it].date) }
    val weekdays = IntArray(7)
    /** Solves a day for the last [WEEKS] weeks, Monday first, ending this week. */
    val days = IntArray(WEEKS * 7)
    val firstDay: LocalDate = LocalDate.now().let { it.minusDays(it.dayOfWeek.value - 1L).minusWeeks(WEEKS - 1L) }

    init {
        val ok = values.filter { it.isFinite() }.sorted()
        low = if (ok.isEmpty()) 0.0 else ok[(ok.size * .005).toInt()] * .97
        high = if (ok.isEmpty()) 1.0 else maxOf(ok[((ok.size - 1) * .975).toInt()] * 1.03, low + .5)
        val n = values.size; val skip = maxOf(1, n / 900)
        val picked = (0 until n step skip).filter { values[it] in low..high }
        dots = Line(FloatArray(picked.size) { place(picked[it], n) }, DoubleArray(picked.size) { values[picked[it]] })
        lines = WINDOWS.associateWith { w ->
            // Start before the range so the line is there from its left edge.
            val lead = minOf(from, w - 1)
            val series = Stats.rolling(history.values.copyOfRange(from - lead, history.size), w).copyOfRange(lead, lead + n)
            val step = maxOf(1, n / 320); val at = (0 until n step step).filter { series[it].isFinite() }
            Line(FloatArray(at.size) { place(at[it], n) }, DoubleArray(at.size) { series[at[it]] })
        }
        for (i in from until history.size) history.solves[i].date?.let { weekdays[Fmt.day(it).dayOfWeek.value - 1]++ }
        val start = firstDay.toEpochDay()
        for (i in history.size - 1 downTo 0) { val d = (Fmt.day(history.solves[i].date ?: continue).toEpochDay() - start).toInt(); if (d < -30) break; if (d in days.indices) days[d]++ }
    }
    private fun place(i: Int, n: Int) = if (n < 2) .5f else i / (n - 1f)
    fun consistency(target: Double) = Stats.consistency(values, target)

    companion object { val WINDOWS = listOf(5, 12, 100); const val WEEKS = 16 }
}
