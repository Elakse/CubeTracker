package com.elakse.cube.core

import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.random.Random

/** Where a category stands on the ladder of sub-X titles, earned with the best mean of 500 in a row. */
data class TitleStatus(
    val count: Int, val best: Double, val current: Double,
    val threshold: Double?, val step: Double?, val level: Int, val rusty: Boolean, val puzzle: Puzzle = Puzzle.Three,
) {
    /** The next rank to earn, or null past the last one. */
    val next: Double? get() = puzzle.ladder.getOrNull(level)
    val ready get() = count >= Titles.WINDOW
}

/** Everything needed to tell whether the next solve is special, kept up to date solve by solve. */
data class Profile(
    val best: Double, val worst: Double, val sum: Double, val valid: Int,
    val averages: Map<Int, Double>, val status: TitleStatus,
)

data class RecordBroken(val window: Int, val value: Double, val improvement: Double, val bars: List<Double>)

data class Moment(
    val records: List<RecordBroken> = emptyList(), val barrier: Double? = null, val barrierUp: Boolean = false, val step: Double = 0.0,
    val title: Double? = null, val rusty: Boolean = false, val recovered: Boolean = false, val worst: Boolean = false,
    val status: TitleStatus, val time: Double,
)

enum class Effect { None, Ripple, Accident, Shatter, Settle, Prism, Breach, Seal, Unlock, Oxidation, Polish, Thud }

/** What the player sees: one effect, one big figure and at most one line. */
data class Reward(
    val effect: Effect, val hero: String = "", val line: String = "", val old: String = "",
    val level: Int = 0, val rusty: Boolean = false, val big: Boolean = false,
    val bars: List<Double> = emptyList(), val records: List<Pair<String, String>> = emptyList(),
) {
    val hasCard get() = hero.isNotEmpty() || line.isNotEmpty()
}

object Titles {
    const val WINDOW = 500
    /** What the piece of each level is made of, from the ground through fire and crystal to the sky. Its pictures carry the same name. */
    private val MATERIAL = listOf("clay", "stone", "bronze", "steel", "gold", "ember", "obsidian", "sapphire", "prism", "aurora", "nebula", "eclipse")
    private val RUST = listOf("Your lookahead called.", "Not a fidget toy. Turn it.", "Peanut butter lube?", "Your PB looks like an alibi.")
    private val WORST = listOf("The scenic route.", "Fastest to forget.", "Rematch?")
    private val accidents: List<String> by lazy { Titles::class.java.getResource("/cube/accidents.txt")!!.readText().trim().lines() }
    private val AVERAGES = listOf(5, 12, 100)
    private const val NEAR = 1e-9

    fun material(level: Int) = MATERIAL[level - 1]
    /** A threshold as it is said: 8, 1.75, 60, 1:30. */
    fun label(seconds: Double): String {
        val s = Math.round(seconds * 1000) / 1000.0; fun plain(v: Double) = if (v % 1.0 == 0.0) v.toInt().toString() else v.toString()
        return if (s <= 60) plain(s) else plain(Math.round(s % 60 * 1000) / 1000.0).let { "${(s / 60).toInt()}:${if (s % 60 < 10) "0" else ""}$it" }
    }

    /** Distance between ordinary barriers, and the slack before rust, for someone averaging [mean]. */
    fun interval(mean: Double, puzzle: Puzzle = Puzzle.Three): Double = when {
        puzzle == Puzzle.Two && mean < 10 -> 0.25   // there half a second is a whole rank
        mean < 20 -> 0.5
        mean < 30 -> 1.0
        mean < 120 -> 5.0
        mean < 600 || !mean.isFinite() -> 20.0
        else -> { val raw = mean / 30; val power = 10.0.pow(floor(log10(raw))); listOf(1, 2, 5, 10).first { it * power >= raw - NEAR } * power }
    }

    private fun status(puzzle: Puzzle, count: Int, best: Double, current: Double): TitleStatus {
        val threshold = puzzle.ladder.lastOrNull { best < it - NEAR }
        val step = threshold?.let { interval(it, puzzle) }
        val rusty = threshold != null && step != null && current.isFinite() && current > threshold + step + NEAR
        return TitleStatus(count, best, current, threshold, step, if (threshold == null) 0 else puzzle.ladder.indexOf(threshold) + 1, rusty, puzzle)
    }

    fun status(values: DoubleArray, puzzle: Puzzle = Puzzle.Three): TitleStatus {
        var sum = 0.0; var dnfs = 0
        var best = Double.POSITIVE_INFINITY; var current = Double.POSITIVE_INFINITY
        for (i in values.indices) {
            if (values[i].isFinite()) sum += values[i] else dnfs++
            if (i >= WINDOW) { val old = values[i - WINDOW]; if (old.isFinite()) sum -= old else dnfs-- }
            if (i >= WINDOW - 1) { current = if (dnfs > 0) Double.POSITIVE_INFINITY else sum / WINDOW; best = minOf(best, current) }
        }
        return status(puzzle, values.size, best, current)
    }

    fun profile(values: DoubleArray, puzzle: Puzzle = Puzzle.Three): Profile {
        val finite = values.filter { it.isFinite() }
        return Profile(
            finite.minOrNull() ?: Double.POSITIVE_INFINITY, finite.maxOrNull() ?: Double.NEGATIVE_INFINITY, finite.sum(), finite.size,
            AVERAGES.associateWith { Stats.best(Stats.rolling(values, it)) ?: Double.POSITIVE_INFINITY }, status(values, puzzle),
        )
    }

    /** The profile once the last of [values] is added to [before]. */
    fun append(before: Profile, values: DoubleArray): Profile {
        val v = values.last()
        val window = if (values.size >= WINDOW) values.copyOfRange(values.size - WINDOW, values.size) else null
        val current = window?.average() ?: Double.POSITIVE_INFINITY
        val ok = v.isFinite()
        return Profile(
            minOf(before.best, v), if (ok) maxOf(before.worst, v) else before.worst, before.sum + if (ok) v else 0.0, before.valid + if (ok) 1 else 0,
            before.averages.mapValues { (n, best) -> minOf(best, Stats.average(values, n) ?: Double.POSITIVE_INFINITY) },
            status(before.status.puzzle, values.size, minOf(before.status.best, current), current),
        )
    }

    /** What the last of [values] achieved compared with [before]. */
    fun moment(before: Profile, values: DoubleArray, after: Profile): Moment {
        val v = values.last()
        val records = buildList {
            if (v.isFinite() && before.best.isFinite() && v < before.best - NEAR) add(RecordBroken(1, v, before.best - v, emptyList()))
            for (n in AVERAGES) {
                val average = Stats.average(values, n) ?: continue
                val best = before.averages.getValue(n)
                if (average.isFinite() && best.isFinite() && average < best - NEAR) add(RecordBroken(n, average, best - average, values.takeLast(minOf(n, 12))))
            }
        }
        val now = after.status; val was = before.status
        val step = interval(if (after.valid > 0) after.sum / after.valid else Double.POSITIVE_INFINITY, now.puzzle)
        var barrier: Double? = null; var up = false
        if (now.ready && was.ready && now.current.isFinite() && was.current.isFinite()) {
            if (now.current < was.current) {
                val edge = floor((was.current + NEAR) / step) * step
                if (edge > 0 && now.current < edge - NEAR) barrier = (floor((now.current + NEAR) / step) + 1) * step
            } else {
                val edge = (floor((was.current + NEAR) / step) + 1) * step
                if (now.current >= edge - NEAR) { barrier = floor((now.current + NEAR) / step) * step; up = true }
            }
        }
        val title = now.threshold?.takeIf { was.threshold == null || it < was.threshold }
        val rusty = now.rusty && !was.rusty
        return Moment(records, barrier, up, step, title, rusty, !now.rusty && was.rusty,
            records.isEmpty() && barrier == null && title == null && !rusty && v.isFinite() && before.valid > 0 && v > before.worst + NEAR, now, v)
    }

    /** Reaching a rank. */
    fun rankUp(level: Int, puzzle: Puzzle = Puzzle.Three) = Reward(Effect.Unlock, "Sub ${label(puzzle.ladder[level - 1])}", level = level, big = true)

    /** Priority: accident, title, records, rust, recovery, barrier, slowest, ordinary. */
    fun reward(m: Moment, random: Random = Random): Reward {
        val f = Times::format
        return when {
            m.time.isFinite() && m.time < m.status.puzzle.fastest -> Reward(Effect.Accident, line = accidents.random(random))
            m.title != null -> rankUp(m.status.level, m.status.puzzle)
            m.records.size > 1 -> Reward(Effect.Prism, "×${m.records.size}", big = true, records = m.records.map { (if (it.window == 1) "single" else "ao${it.window}") to f(it.value, 2) })
            m.records.size == 1 -> m.records[0].let { r ->
                val old = f(r.value + r.improvement, 2)
                if (r.window == 1) Reward(Effect.Shatter, f(r.value, 2), "−${f(r.improvement, 2)}", old, big = true)
                else Reward(Effect.Settle, f(r.value, 2), "ao${r.window}  −${f(r.improvement, 2)}", old, big = true, bars = r.bars)
            }
            m.rusty -> Reward(Effect.Oxidation, "Sub ${label(m.status.threshold!!)}", RUST.random(random), level = m.status.level, rusty = true)
            m.recovered -> Reward(Effect.Polish, "Sub ${label(m.status.threshold!!)}", "Shiny again.", level = m.status.level)
            m.barrier != null -> if (m.barrierUp) Reward(Effect.Seal, "${label(m.barrier)}+", "It also goes out.") else Reward(Effect.Breach, "Sub ${label(m.barrier)}")
            m.worst -> Reward(Effect.Thud, line = WORST.random(random))
            m.time.isFinite() -> Reward(Effect.Ripple)
            else -> Reward(Effect.None)
        }
    }

    /** Bars shown while a title is still being built. */
    fun progress(status: TitleStatus) = (status.count.toDouble() / WINDOW).coerceIn(0.0, 1.0)
}
