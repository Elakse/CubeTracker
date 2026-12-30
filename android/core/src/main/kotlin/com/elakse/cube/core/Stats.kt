package com.elakse.cube.core

import kotlin.math.ceil
import kotlin.math.floor

/** Averages and series over solve values, oldest first. A trimmed average drops the best and worst 5 %, rounded up. */
object Stats {
    private fun trim(n: Int) = ceil(n * 0.05).toInt()

    /** Trimmed average of the last [n] values, or null when there are not enough. */
    fun average(values: DoubleArray, n: Int, end: Int = values.size): Double? {
        if (end < n) return null
        val w = values.copyOfRange(end - n, end).also { it.sort() }
        val t = trim(n)
        var sum = 0.0
        for (i in t until n - t) sum += w[i]
        return sum / (n - 2 * t)
    }

    /** The average ending at each value; NaN until the window is full. */
    fun rolling(values: DoubleArray, n: Int): DoubleArray {
        val sorted = DoubleArray(n + 1)
        var size = 0
        val t = trim(n)
        fun place(v: Double): Int { var lo = 0; var hi = size; while (lo < hi) { val m = (lo + hi) ushr 1; if (sorted[m] < v) lo = m + 1 else hi = m }; return lo }
        return DoubleArray(values.size) { i ->
            if (i >= n) { val p = place(values[i - n]); System.arraycopy(sorted, p + 1, sorted, p, size - p - 1); size-- }
            val p = place(values[i])
            System.arraycopy(sorted, p, sorted, p + 1, size - p); sorted[p] = values[i]; size++
            if (i + 1 < n) Double.NaN else {
                var sum = 0.0
                for (k in t until n - t) sum += sorted[k]
                sum / (n - 2 * t)
            }
        }
    }

    fun best(series: DoubleArray): Double? = series.filter { !it.isNaN() && it.isFinite() }.minOrNull()
    fun mean(values: DoubleArray): Double? { var s = 0.0; var n = 0; for (v in values) if (v.isFinite()) { s += v; n++ }; return if (n > 0) s / n else null }
    fun median(values: DoubleArray): Double? {
        val v = values.filter { it.isFinite() }.sorted()
        if (v.isEmpty()) return null
        return if (v.size % 2 == 1) v[v.size / 2] else (v[v.size / 2 - 1] + v[v.size / 2]) / 2
    }

    /** Where [value] stands among [sorted] times: 0 for the best, 1 for the worst, null when there is nothing to compare with. */
    fun standing(sorted: DoubleArray, value: Double): Double? {
        if (sorted.size < 2 || !value.isFinite()) return null
        // Equal times share the middle of their run, so a repeated time has one colour.
        var lo = 0; var hi = sorted.size
        while (lo < hi) { val m = (lo + hi) ushr 1; if (sorted[m] < value) lo = m + 1 else hi = m }
        val first = lo; hi = sorted.size
        while (lo < hi) { val m = (lo + hi) ushr 1; if (sorted[m] <= value) lo = m + 1 else hi = m }
        return (((first + lo - 1).coerceAtLeast(0)) / 2.0 / (sorted.size - 1)).coerceIn(0.0, 1.0)
    }

    data class Consistency(val share: Double, val hits: Int, val window: Int, val line: DoubleArray)

    /** Share strictly under [target], and the same share rolling over a tenth of the range (20 to 500 solves). */
    fun consistency(values: DoubleArray, target: Double): Consistency {
        val n = values.size
        val window = minOf(maxOf(Math.round(n / 10.0).toInt(), 20), 500, maxOf(1, n - 1))
        var all = 0; var inside = 0
        val line = ArrayList<Double>(maxOf(0, n - window + 1))
        for (i in values.indices) {
            if (values[i] < target) { all++; inside++ }
            if (i >= window && values[i - window] < target) inside--
            if (i >= window - 1) line += inside.toDouble() / window
        }
        return Consistency(if (n == 0) 0.0 else all.toDouble() / n, all, window, line.toDoubleArray())
    }

    data class Bin(val from: Double, val count: Int)
    private val EDGES = listOf(0.1, 0.25, 0.5, 1.0, 2.0, 2.5, 5.0, 10.0, 15.0, 30.0, 60.0, 120.0, 300.0)

    /** At most [most] bins on round edges; the few slowest solves fall in the last one. */
    fun distribution(values: DoubleArray, most: Int = 11): List<Bin> {
        val v = values.filter { it.isFinite() }.sorted()
        if (v.isEmpty()) return emptyList()
        val low = v.first(); val high = v[((v.size - 1) * 0.985).toInt()]
        val step = EDGES.first { floor(high / it) - floor(low / it) + 1 <= most || it == EDGES.last() }
        val first = floor(low / step).toInt()
        val bins = IntArray((floor(high / step).toInt() - first + 1).coerceIn(1, most))
        for (x in v) bins[(floor(x / step).toInt() - first).coerceIn(0, bins.lastIndex)]++
        return bins.mapIndexed { i, c -> Bin((first + i) * step, c) }
    }

    /** Other times over the same [bins], to lay one spread over the other. */
    fun over(bins: List<Bin>, values: DoubleArray): List<Bin> {
        if (bins.isEmpty()) return emptyList()
        val step = if (bins.size > 1) bins[1].from - bins[0].from else Double.POSITIVE_INFINITY
        val counts = IntArray(bins.size)
        for (x in values) if (x.isFinite()) counts[floor((x - bins[0].from) / step + 1e-9).coerceIn(0.0, bins.lastIndex.toDouble()).toInt()]++
        return bins.mapIndexed { i, b -> Bin(b.from, counts[i]) }
    }

    /** Round values to rule a chart with, at most [most] strictly between two limits. */
    fun ticks(low: Double, high: Double, most: Int = 4): List<Double> {
        if (!(high > low)) return emptyList()
        val step = EDGES.firstOrNull { (high - low) / it <= most } ?: ((high - low) / most)
        return generateSequence(floor(low / step).toLong() + 1) { it + 1 }.map { it * step }.takeWhile { it < high }.toList()
    }

    /** Index of every solve that was a new best single, oldest first. */
    fun records(values: DoubleArray): List<Int> {
        var best = Double.POSITIVE_INFINITY
        return values.indices.filter { i -> (values[i] < best).also { if (it) best = values[i] } }
    }

    /** Least-squares line over 0..1 as (start, end). */
    fun regression(y: DoubleArray): Pair<Double, Double>? {
        if (y.size < 2) return null
        val mx = (y.size - 1) / 2.0; val my = y.average()
        var num = 0.0; var den = 0.0
        for (i in y.indices) { num += (i - mx) * (y[i] - my); den += (i - mx) * (i - mx) }
        val slope = num / den
        return (my - slope * mx) to (my + slope * mx)
    }
}
