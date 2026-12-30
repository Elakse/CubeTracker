package com.elakse.cube.core

import kotlin.math.roundToInt

/** The maths behind Insights. Its twin is the web's CT/assets/insights-model.js: both must give the same answers. */
object Insight {
    /** The value a share [p] of the times is under. */
    fun quantile(values: DoubleArray, p: Double): Double? { val v = values.filter { it.isFinite() }.sorted(); return if (v.isEmpty()) null else v[(p * (v.size - 1)).roundToInt()] }

    /** The mean if no solve had gone over [cap]. A DNF counts as the cap: it is the worst thing the cap forbids. */
    fun capped(values: DoubleArray, cap: Double): Double? = if (values.isEmpty()) null else values.sumOf { minOf(it, cap) } / values.size

    /** The lowest point of a rolling average: its value and the solve that completed it. */
    class Low(val value: Double, val at: Int)
    fun lowest(series: DoubleArray): Low? = series.indices.filter { series[it].isFinite() }.minByOrNull { series[it] }?.let { Low(series[it], it) }

    /** An hour without solving begins another session. */
    const val GAP = 60 * 60_000L
    /** Solves with less than [gap] between them, oldest first. A solve without a date stays with the one before. */
    fun sessions(times: List<Long?>, gap: Long = GAP): List<IntRange> {
        val out = ArrayList<IntRange>(); var last: Long? = null
        times.forEachIndexed { i, t ->
            val before = last
            if (out.isEmpty() || (t != null && before != null && t - before > gap)) out += i..i else out[out.lastIndex] = out.last().first..i
            if (t != null) last = t
        }
        return out
    }

    /** How far each stretch of [size] solves is from its session's own mean, in percent: under 0 is faster. [best] is -1 when nothing can be said yet. */
    class Form(val stretches: List<Double?>, val best: Int, val sessions: Int, val size: Int) { val from get() = best * size + 1; val to get() = (best + 1) * size }

    /** Only sessions of at least [least] solves say anything, and each stretch leans on its neighbours so one bad solve does not draw a mountain. */
    fun form(values: DoubleArray, sessions: List<IntRange>, size: Int = 10, count: Int = 10, least: Int = 30): Form {
        val raw = List(count) { ArrayList<Double>() }; var used = 0
        for (s in sessions) {
            if (s.last - s.first + 1 < least) continue
            val m = Stats.mean(values.copyOfRange(s.first, s.last + 1)) ?: continue
            used++
            for (i in s.first..minOf(s.last, s.first + size * count - 1)) if (values[i].isFinite()) raw[(i - s.first) / size] += values[i] / m - 1
        }
        val all = raw.mapIndexed { i, own -> if (own.size < size) null else 100 * (raw.getOrNull(i - 1).orEmpty() + own + raw.getOrNull(i + 1).orEmpty()).average() }.dropLastWhile { it == null }
        return Form(all, all.indices.filter { all[it] != null }.minByOrNull { all[it]!! } ?: -1, used, size)
    }

    /** Mean time of each weekday, Monday first ([days] counts from 0); null for a day with fewer than [least] solves. */
    fun weekdays(values: DoubleArray, days: List<Int?>, least: Int = 20): List<Double?> =
        List(7) { d -> values.indices.filter { days[it] == d && values[it].isFinite() }.takeIf { it.size >= least }?.map { values[it] }?.average() }

    /** This long between two turns is long enough to have had to think. */
    const val PAUSE = 600
    /** How a virtual cube was turned: turns a second, turns and pauses a solve, and the share of the time spent paused. */
    class Turning(val solves: Int, val speed: Double, val turns: Double, val paused: Double, val pauses: Double)
    /** [solves] is each solve's time in ms and the moment of each of its turns. */
    fun turning(solves: List<Pair<Int, List<Int>>>): Turning? {
        var n = 0; var time = 0L; var turns = 0; var paused = 0L; var pauses = 0
        for ((ms, at) in solves) {
            if (ms <= 0 || at.size < 2) continue
            n++; time += ms; turns += at.size
            for (i in 1 until at.size) (at[i] - at[i - 1]).let { if (it >= PAUSE) { paused += it; pauses++ } }
        }
        return if (n == 0) null else Turning(n, turns * 1000.0 / time, turns.toDouble() / n, paused.toDouble() / time, pauses.toDouble() / n)
    }
}
