package com.elakse.cube.intro

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

internal val BRAND = Color(0xFFFF0059); internal val INK = Color(0xFF121212)

// ---- Time ----
internal fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
internal fun at(t: Float, a: Float, b: Float) = ((t - a) / (b - a)).coerceIn(0f, 1f)
internal fun soft(t: Float) = t * t * (3 - 2 * t)
internal fun mix(a: Color, b: Color, t: Float) = Color(lerp(a.red, b.red, t), lerp(a.green, b.green, t), lerp(a.blue, b.blue, t))

/** Starts and stops slowly. */
internal fun ease(t: Float) = if (t < .5f) 4 * t * t * t else 1 - (2 - 2 * t).let { it * it * it } / 2
/** Arrives fast and comes to rest without a bump. */
internal fun rest(t: Float) = 1 - (1 - t).let { it * it * it * it }

// ---- The logo. Lengths are in units of the mark: its face is 200 wide, its centre is 0,0 and y points down, as in CT/assets/logo. ----

/** Where the letters start and the word ends from the middle of the Q, and the line they stand on. */
internal const val FIRST = 198.4f; internal const val SECOND = 399.4f; internal const val WIDE = 565.4f; internal const val BASE = 100f
/** The Q: its hole, how round it is outside, and where the bar across its corner begins and ends, along the diagonal. */
internal const val HOLE = 98f; internal const val ROUND = 36f; internal const val INNER = 22f; internal const val REACH = 176f
/** The bar takes less room than the foot of the piece: the Q and its letters stand this much closer, each, and the foot pushes them apart. */
internal const val SNUG = 23.3f
/** The middle of the finished word, which ends up in the middle of the screen. */
internal const val MIDDLE = (WIDE - 100) / 2

/** Pixels per unit: the finished word takes most of a phone's width. */
internal val DrawScope.unit get() = minOf(size.width * .25f, size.height * .2f) / 200
/** Draws in units of the mark, from the middle of the screen. */
internal inline fun DrawScope.centred(scale: Float, dx: Float = 0f, dy: Float = 0f, block: DrawScope.() -> Unit) = withTransform({ translate(size.width / 2 + dx, size.height / 2 + dy); scale(scale, scale, Offset.Zero) }, block)

internal fun Path.box(x: Float, y: Float, side: Float, round: Float) = side.coerceAtLeast(0f).let { addRoundRect(RoundRect(Rect(Offset(x, y), it / 2), CornerRadius(round.coerceIn(0f, it / 2)))) }

/** The Q ([foot] 0), the piece (1) or anything between, on [ground]. */
internal fun DrawScope.mark(hole: Float, foot: Float, round: Float, gap: Float, legs: Float, ink: Color = INK, ground: Color = BRAND) {
    val tail = if (legs > 0) tail(foot, lerp(96f, REACH, legs)) else null
    if (tail != null) drawPath(tail, ink)
    if (gap > 0) drawPath(Path().apply { box(0f, 0f, 200 + gap * 2, round + gap) }, ground)
    ring(ink, hole, round)
    // The bar crosses the hole too, whatever the gap has covered.
    if (hole > 0 && gap > 0 && tail != null) clipPath(Path().apply { box(0f, 0f, hole, hole * .17f) }) { drawPath(tail, ink) }
}
/** The finished logo on whatever is behind it, since nothing covers the gap. */
internal fun DrawScope.logo(ink: Color = INK) { letters(ink); clipPath(GAP, ClipOp.Difference) { drawPath(FOOT_PATH, ink) }; ring(ink, 0f, 20f) }
private val GAP = Path().apply { box(0f, 0f, 244f, 42f) }
internal fun ringPath(hole: Float, round: Float) = Path().apply { fillType = PathFillType.EvenOdd; box(0f, 0f, 200f, round); if (hole > 0) box(0f, 0f, hole, hole * .17f) }
internal fun DrawScope.ring(color: Color, hole: Float, round: Float, alpha: Float = 1f) = drawPath(ringPath(hole, round), color, alpha)

/** Drawn for this Q, with its strokes and corners: the B is 200 tall on a line at 0, and the o is the Q's ring, smaller. */
internal object Letters {
    val B = outline("M14 -200H127Q136.91 -200 145.5 -195.04Q154.09 -190.09 159.04 -181.5Q164 -172.91 164 -163V-128Q164 -122.5 162.4 -117.24Q160.8 -111.98 157.75 -107.42Q157.16 -106.55 157.08 -105.51Q157 -104.46 157.44 -103.52Q157.88 -102.57 158.72 -101.95Q165.92 -96.73 169.96 -88.81Q174 -80.89 174 -72V-37Q174 -27.09 169.04 -18.5Q164.09 -9.91 155.5 -4.96Q146.91 0 137 0H14Q10.25 0 7 -1.88Q3.75 -3.75 1.88 -7Q0 -10.25 0 -14V-186Q0 -189.75 1.88 -193Q3.75 -196.25 7 -198.12Q10.25 -200 14 -200ZM64 -160H102Q105.75 -160 109 -158.12Q112.25 -156.25 114.12 -153Q116 -149.75 116 -146V-134Q116 -130.25 114.12 -127Q112.25 -123.75 109 -121.88Q105.75 -120 102 -120H64Q60.25 -120 57 -121.88Q53.75 -123.75 51.88 -127Q50 -130.25 50 -134V-146Q50 -149.75 51.88 -153Q53.75 -156.25 57 -158.12Q60.25 -160 64 -160ZM64 -80H110Q113.75 -80 117 -78.12Q120.25 -76.25 122.12 -73Q124 -69.75 124 -66V-54Q124 -50.25 122.12 -47Q120.25 -43.75 117 -41.88Q113.75 -40 110 -40H64Q60.25 -40 57 -41.88Q53.75 -43.75 51.88 -47Q50 -50.25 50 -54V-66Q50 -69.75 51.88 -73Q53.75 -76.25 57 -78.12Q60.25 -80 64 -80Z")
    val o = outline("M35 -154H131Q140.38 -154 148.5 -149.31Q156.62 -144.62 161.31 -136.5Q166 -128.38 166 -119V-35Q166 -25.62 161.31 -17.5Q156.62 -9.38 148.5 -4.69Q140.38 0 131 0H35Q25.62 0 17.5 -4.69Q9.38 -9.38 4.69 -17.5Q0 -25.62 0 -35V-119Q0 -128.38 4.69 -136.5Q9.38 -144.62 17.5 -149.31Q25.62 -154 35 -154ZM66 -111H100Q104.29 -111 108 -108.86Q111.71 -106.71 113.86 -103Q116 -99.29 116 -95V-59Q116 -54.71 113.86 -51Q111.71 -47.29 108 -45.14Q104.29 -43 100 -43H66Q61.71 -43 58 -45.14Q54.29 -47.29 52.14 -51Q50 -54.71 50 -59V-95Q50 -99.29 52.14 -103Q54.29 -106.71 58 -108.86Q61.71 -111 66 -111Z")
}
/** A drawing of straight lines and quadratic curves (M, L, H, V, Q and Z, absolute), as a path in which what is inside something else is a hole. */
private fun outline(data: String) = Path().apply {
    fillType = PathFillType.EvenOdd; var x = 0f; var y = 0f
    for (m in Regex("([MLHVQZ])([^MLHVQZ]*)").findAll(data)) {
        val n = Regex("-?[\\d.]+").findAll(m.groupValues[2]).map { it.value.toFloat() }.toList()
        when (m.groupValues[1]) { "M" -> moveTo(n[0], n[1]); "Z" -> close(); "Q" -> quadraticTo(n[0], n[1], n[2], n[3]); "H" -> lineTo(n[0], y); "V" -> lineTo(x, n[0]); else -> lineTo(n[0], n[1]) }
        if (m.groupValues[1] == "V") y = n[0] else if (n.isNotEmpty()) { x = if (n.size > 2) n[2] else n[0]; if (n.size > 1) y = n.last() }
    }
}
/** Both letters in their places: next to the Q when [apart] is 0 and next to the piece when it is 1. */
internal fun DrawScope.letters(ink: Color = INK, apart: Float = 1f) { letter(Letters.B, FIRST - SNUG * (1 - apart), ink); letter(Letters.o, SECOND - SNUG * (1 - apart), ink) }
internal fun DrawScope.letter(which: Path, at: Float, ink: Color = INK, scale: Float = 1f) = withTransform({ translate(at, BASE); scale(scale, scale, Offset.Zero) }) { drawPath(which, ink) }

// The two shapes of the tail, as distances from one point, so either can become the other.
private const val HUB = 98f; private const val N = 360
private fun angle(i: Int) = i * 2 * PI.toFloat() / N
private fun around(points: List<Offset>) = FloatArray(N) { i ->
    val dx = cos(angle(i)); val dy = sin(angle(i)); var far = 0f
    points.forEachIndexed { j, p ->
        val a = p - Offset(HUB, HUB); val e = points[(j + 1) % points.size] - p; val d = dx * e.y - dy * e.x
        if (abs(d) > 1e-6f) { val s = (a.x * e.y - a.y * e.x) / d; val u = (a.x * dy - a.y * dx) / d; if (s > 0 && u in 0f..1f) far = maxOf(far, s) }
    }
    far
}
/** The foot of the piece: the outline in the logo's own file. */
private val FOOT = around(buildList {
    var p = Offset(96f, 37f); add(p)
    for (c in listOf(floatArrayOf(118f, 25.5f, 143f, 15.6f, 155.2f, 19.2f), floatArrayOf(159.1f, 20.4f, 163.3f, 22.9f, 165f, 26.8f), floatArrayOf(169.2f, 36.2f, 175.5f, 133.8f, 173.6f, 146.4f), floatArrayOf(172.5f, 153.5f, 169.6f, 159.2f, 164.4f, 164.4f),
        floatArrayOf(159.2f, 169.6f, 153.5f, 172.5f, 146.4f, 173.6f), floatArrayOf(133.8f, 175.5f, 36.2f, 169.2f, 26.8f, 165f), floatArrayOf(22.9f, 163.3f, 20.4f, 159.1f, 19.2f, 155.2f), floatArrayOf(15.6f, 143f, 25.5f, 118f, 37f, 96f))) {
        val from = p; val a = Offset(c[0], c[1]); val b = Offset(c[2], c[3]); p = Offset(c[4], c[5])
        for (i in 1..10) { val t = i / 10f; val q = 1 - t; add(from * (q * q * q) + a * (3 * q * q * t) + b * (3 * q * t * t) + p * (t * t * t)) }
    }
})
private fun leg(reach: Float): FloatArray {
    val r = 32f; val s = .70710678f
    fun end(u: Float, from: Int) = (0..24).map { val a = (from + it * 7.5f) * PI.toFloat() / 180; u + cos(a) * r to sin(a) * r }
    return around((end(reach - r, -90) + end(INNER + r, 90)).map { (u, v) -> Offset((u - v) * s, (u + v) * s) })
}
private val LEG = leg(REACH)
internal fun tail(foot: Float, reach: Float): Path {
    val leg = if (reach == REACH) LEG else leg(reach)
    return Path().apply { for (i in 0 until N) { val r = lerp(leg[i], FOOT[i], foot); val x = HUB + cos(angle(i)) * r; val y = HUB + sin(angle(i)) * r; if (i == 0) moveTo(x, y) else lineTo(x, y) }; close() }
}
private val FOOT_PATH = tail(1f, REACH)
