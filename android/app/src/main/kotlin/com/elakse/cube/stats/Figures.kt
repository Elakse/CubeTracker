package com.elakse.cube.stats

import com.elakse.cube.core.Insight
import com.elakse.cube.core.Replay
import com.elakse.cube.core.Stats
import com.elakse.cube.core.Titles
import com.elakse.cube.data.History
import com.elakse.cube.design.Fmt
import java.time.LocalDate
import java.time.YearMonth

/** What Insights says about the last [range] solves (0 for all) and about the whole library. Worked out off the main thread, once for the front and its screens. */
class Figures(val history: History, val range: Int) {
    /** A line: where each point is along the chart, 0 to 1, and its value. */
    class Line(val at: FloatArray, val value: DoubleArray)
    /** An average now, the best it has been and when. */
    class Form(val name: String, val now: Double, val best: Double?, val date: Long?)
    /** One session: when, how many, and between which times eight of every ten solves fell. */
    class Session(val date: Long?, val count: Int, val low: Double, val high: Double, val mean: Double)
    class Day(val date: LocalDate, val count: Int)
    /** What the rank asks for next: the way back when it rusted, otherwise the next one. */
    class Goal(val at: Double, val words: String, val done: String)

    private val from = if (range == 0) 0 else maxOf(0, history.size - range)
    val values: DoubleArray = history.values.copyOfRange(from, history.size)
    /** Whether there is enough to draw anything. */
    val any = values.count { it.isFinite() } >= 2
    val mean = Stats.mean(values)
    /** The solves just before these, as many or at least half: fewer would say nothing about progress. */
    val before: DoubleArray? = if (range == 0) null else history.values.copyOfRange(maxOf(0, from - values.size), from).takeIf { it.size >= maxOf(10, values.size / 2) }
    val shift: Double? = before?.let(Stats::mean)?.let { was -> mean?.let { it - was } }

    // ---- Progress ----
    val window = if (values.size >= 300) 100 else if (values.size >= 40) 12 else 5
    /** The rolling average over the range. It starts before it, so the line is there from the left edge. */
    private val rolling: DoubleArray = minOf(from, window - 1).let { lead -> Stats.rolling(history.values.copyOfRange(from - lead, history.size), window).copyOfRange(lead, lead + values.size) }
    val lowest = Insight.lowest(rolling)
    val trend: Line = run {
        val n = rolling.size; val step = maxOf(1, n / 320); val at = (0 until n).filter { (it % step == 0 || it == n - 1 || it == lowest?.at) && rolling[it].isFinite() }
        Line(FloatArray(at.size) { place(at[it]) }, DoubleArray(at.size) { rolling[at[it]] })
    }
    val forms: List<Form> = listOf(1, 5, 12, 100, 1000).filter { history.size >= it }.map { n ->
        val low = Insight.lowest(if (n == 1) history.values else Stats.rolling(history.values, n))
        Form(if (n == 1) "single" else "ao$n", if (n == 1) history.values.last() else Stats.average(history.values, n) ?: Double.POSITIVE_INFINITY, low?.value, low?.let { history.solves[it.at].date })
    }

    // ---- Consistency ----
    val bins = Stats.distribution(values, BARS)
    val binsBefore = before?.let { Stats.over(bins, it) }
    val low = Insight.quantile(values, .1) ?: 0.0
    val high = Insight.quantile(values, .9) ?: 0.0

    // ---- Session ----
    private val parts = Insight.sessions(List(values.size) { history.solves[from + it].date })
    val form = Insight.form(values, parts)
    val sessions: List<Session> = parts.filter { it.last - it.first >= 9 }.takeLast(8).reversed().mapNotNull { s ->
        val v = values.copyOfRange(s.first, s.last + 1); Stats.mean(v)?.let { Session(history.solves[from + s.first].date, v.size, Insight.quantile(v, .1)!!, Insight.quantile(v, .9)!!, it) }
    }

    // ---- Activity ----
    private val today = LocalDate.now()
    /** Solves of each day since the first of the oldest month shown. */
    private val counts = HashMap<LocalDate, Int>().also { map ->
        val first = minOf(YearMonth.from(today).minusMonths(MONTHS - 1L).atDay(1), today.minusWeeks(WEEKS + 1L))
        for (i in history.size - 1 downTo 0) { val day = Fmt.day(history.solves[i].date ?: continue); if (day < first.minusDays(3)) break; map.merge(day, 1, Int::plus) }
    }
    /** What counts as a busy day here: nine of every ten days with solves have fewer. */
    val busy = counts.values.sorted().let { if (it.isEmpty()) 1 else it[(it.size - 1) * 9 / 10] }
    fun on(day: LocalDate) = counts[day] ?: 0
    /** From 0, none, to 4. */
    fun shade(count: Int) = if (count == 0) 0 else (1 + (count.toFloat() / busy * 3.2f).toInt()).coerceAtMost(4)
    val month: Int = (0..27).sumOf { on(today.minusDays(it.toLong())) }
    val monthDays: Int = (0..27).count { on(today.minusDays(it.toLong())) > 0 }
    /** This week and the ones before it. */
    val weeks: List<Int> = List(WEEKS) { w -> val monday = today.minusDays(today.dayOfWeek.value - 1L).minusWeeks(w.toLong()); (0..6).sumOf { on(monday.plusDays(it.toLong())) } }
    val weekdays: List<Double?> = Insight.weekdays(values, List(values.size) { i -> history.solves[from + i].date?.let { Fmt.day(it).dayOfWeek.value - 1 } })

    // ---- Turning ----
    val turning: Insight.Turning?
    /** The stretches of the last solve that were turned without a pause, as shares of its time. */
    val bursts: List<Pair<Float, Float>>

    // ---- Rank ----
    val latest: DoubleArray = history.values.takeLast(Titles.WINDOW).toDoubleArray()
    /** How many of those are a DNF, which leaves the rank waiting until they are out. */
    val spoilt = latest.count { !it.isFinite() }
    val rankBins = Stats.distribution(latest, BARS)
    val goal: Goal? = history.profile.status.let { s ->
        if (s.rusty) Goal(s.threshold!! + s.step!!, "to shine again", "It shines again") else Titles.LADDER.getOrNull(s.level)?.let { Goal(it, "to sub ${Titles.label(it)}", "Sub ${Titles.label(it)}") }
    }

    init {
        // Only what was turned against the clock: turns of the whole cube and those of inspection are left out.
        val solves = if (history.kind.virtual) (from until history.size).mapNotNull { i -> history.solves[i].let { s -> s.replay?.let { r -> s.rawMs to Replay.of(r).let { p -> p.moves.indices.filter { it >= p.inspection && p.moves[it][0] !in "xyz" }.map { p.at[it] } } } } } else emptyList()
        turning = Insight.turning(solves)
        bursts = solves.lastOrNull { it.second.size > 1 }?.let { (ms, at) ->
            val out = ArrayList<Pair<Float, Float>>(); var start = at[0]
            for (i in 1 until at.size) if (at[i] - at[i - 1] >= Insight.PAUSE) { out += start.toFloat() / ms to at[i - 1].toFloat() / ms; start = at[i] }
            out += start.toFloat() / ms to at.last().toFloat() / ms; out
        }.orEmpty()
    }
    private fun place(i: Int) = if (values.size < 2) .5f else i / (values.size - 1f)
    fun dateAt(at: Float) = history.solves.getOrNull(from + Math.round(at * (values.size - 1)))?.date
    /** The share of solves under a goal, now and before. */
    fun share(goal: Double) = values.count { it < goal }.toDouble() / values.size.coerceAtLeast(1)
    fun shareBefore(goal: Double) = before?.let { b -> b.count { it < goal }.toDouble() / b.size }

    companion object {
        const val MONTHS = 4; const val WEEKS = 4; private const val BARS = 24
        /** The last ones worked out, so a screen of Insights opens with them already there. */
        @Volatile private var last: Figures? = null
        fun ready(history: History, range: Int) = last?.takeIf { it.history === history && it.range == range }
        fun of(history: History, range: Int) = ready(history, range) ?: Figures(history, range).also { last = it }
    }
}
