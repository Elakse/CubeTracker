package com.elakse.cube.timer

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.elakse.cube.data.TimerStyle
import com.elakse.cube.design.Glyph
import com.elakse.cube.reward.out
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

internal const val LIMIT = 15
private const val TAU = 2 * PI.toFloat()

/** Where a style draws: around [middle], where the time is, on a circle of radius [r]. One [u] is a dp. */
internal class Dial(val scope: DrawScope, val middle: Offset, val r: Float, val u: Float, val tone: Color, val faint: Color) {
    fun at(angle: Float, far: Float) = middle + Offset(cos(angle) * far, sin(angle) * far)
    fun ring(far: Float, width: Float, alpha: Float, color: Color = tone) { if (alpha > .004f && far > 0f) scope.drawCircle(color.copy(alpha = color.alpha * alpha.coerceIn(0f, 1f)), far, middle, style = Stroke(width * u)) }
    fun line(angle: Float, from: Float, to: Float, width: Float, alpha: Float, color: Color = tone) { if (alpha > .004f) scope.drawLine(color.copy(alpha = color.alpha * alpha.coerceIn(0f, 1f)), at(angle, from), at(angle, to), width * u, StrokeCap.Round) }
}

/**
 * How the timer moves in each style; the stop, which happens to the time itself, is an act of RewardStage.
 * To add a style: a name in [TimerStyle] and a line in [look]. What it does not draw is Water's.
 */
internal open class TimerLook(val glyph: Glyph) {
    /** [s] seconds of inspection have gone. */
    open fun Dial.inspection(s: Float) {
        val beat = s % 1; val late = s >= LIMIT; val left = if (late) 1f else 1 - s / LIMIT
        ring(r, 1.2f, .25f * out(s / .4f), faint)
        val size = Size(r * 2, r * 2)
        scope.drawArc(tone, -90f, -360f * left * out(s / .5f), false, middle - Offset(r, r), size, style = Stroke((if (late) 3f + 2 * (1 - beat) else 3f) * u, cap = StrokeCap.Round))
        if (s >= 12) ring(r + out(beat) * 90 * u, 2.4f * (1 - beat), .7f * (1 - beat))
    }
    /** The clock has just begun, [t] seconds ago. */
    open fun Dial.start(t: Float) { for (i in 0 until 3) { val k = out((t - i * .09f) / .8f); if (k > 0f) ring(r * .5f + k * r * 2.2f, 3f * (1 - k) + .3f, (1 - k) * (.7f - i * .18f)) } }
    /** The inspection ran out [t] seconds ago. */
    open fun Dial.expiry(t: Float) { val k = out(t / MOTION); ring(r * (1 - .45f * k), 4f * (1 - k) + .3f, 1 - k) }
}

/** Fifteen marks, one for each second: each leaves when its second is up, and the start sends the rest off. */
private object SecondsLook : TimerLook(Glyph.Marks) {
    private fun angle(i: Float) = (i + .5f) / LIMIT * TAU - TAU / 4
    override fun Dial.inspection(s: Float) {
        val beat = s % 1; val long = 16 * u
        for (i in 0 until LIMIT) {
            val a = angle(i.toFloat())
            if (s >= LIMIT) { val push = 9 * (1 - beat) * (1 - beat) * u; line(a, r + push, r + long + push, 3.5f, .45f + .55f * (1 - beat)); continue }
            val left = i + 1 - s; val now = left <= 1
            if (left > 0) line(a, r + if (now) 6 * (1 - left) * u else 0f, r + long + if (now) long * .8f * (1 - left) * (1 - left) else 0f, if (now) 4.5f else 3.5f, out((s - i * .025f) / .3f))
            else { val gone = out(-left / .45f); line(a, r + (6 + 60 * gone) * u, r + long + (6 + 60 * gone) * u, 3.5f * (1 - gone) + .5f, (1 - gone) * .8f); line(a, r + 5 * u, r + 8 * u, 2.5f, .3f * gone, faint) }
        }
    }
    override fun Dial.start(t: Float) {
        val far = hypot(scope.size.width, scope.size.height) / 2; val stretch = 40 * u * sin(PI.toFloat() * (t / .8f).coerceIn(0f, 1f))
        for (i in 0 until LIMIT * 2) { val k = out((t - (i % 3) * .03f) / .8f); line(angle(i / 2f), r + k * far, r + 16 * u + k * far + stretch, 3.5f * (1 - k) + .4f, 1 - k) }
    }
    override fun Dial.expiry(t: Float) { val k = (t / MOTION).coerceIn(0f, 1f); for (i in 0 until LIMIT) { val from = r * (1 + .3f * k * k); line(angle(i.toFloat()), from, from + 14 * (1 - k) * u, 3.5f * (1 - k) + .3f, 1 - k) } }
}

/** A thread that is used up as the seconds pass: the warnings pluck it and the start lets it go. */
private object ThreadLook : TimerLook(Glyph.Thread) {
    private val path = Path()
    private fun Dial.loop(start: Float, part: Float, sway: Float, width: Float, alpha: Float) {
        val steps = ceil(180 * part).toInt().coerceAtLeast(2); path.rewind()
        for (i in 0..steps) {
            val k = i / steps.toFloat() * part
            val p = at(start + k * TAU - TAU / 4, r + sway * u * (if (part < 1) sin(PI.toFloat() * k / part) else 1f) * sin(k * TAU * 12))
            if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
        }
        scope.drawPath(path, tone.copy(alpha = tone.alpha * alpha.coerceIn(0f, 1f)), style = Stroke(width * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    override fun Dial.inspection(s: Float) {
        val beat = s % 1; val late = s >= LIMIT; val pluck = if (s >= 12) 7 * exp(-beat * 4.5f) else if (s >= 8 && s < 9) 5 * exp(-beat * 4) else 0f
        val part = if (late) 1f else (1 - s / LIMIT).coerceAtLeast(.002f); val start = if (late) 0f else (1 - part) * TAU
        ring(r, 1.2f, .25f * out(s / .4f), faint)
        loop(start, part * out(s / .5f).coerceAtLeast(.01f), pluck * cos(beat * 46), 2.6f + if (s >= 12) 1.5f * exp(-beat * 5) else 0f, 1f)
        if (!late) scope.drawCircle(tone, (5 + pluck * .4f) * u, at(start - TAU / 4, r))
    }
    override fun Dial.start(t: Float) { for (i in 0 until 3) { val k = out((t - i * .05f) / .75f); ring(r * (1 + k * (1.5f + i * .35f)), (3 - i * .8f) * (1 - k), (1 - k) * (1 - i * .25f)) } }
    override fun Dial.expiry(t: Float) { val k = (t / MOTION).coerceIn(0f, 1f); loop(0f, 1f, 14 * exp(-t * 4) * cos(t * 40), 2.6f * (1 - k) + .2f, 1 - k) }
}

private val WaterLook = TimerLook(Glyph.Ripples)
internal val TimerStyle.look get() = when (this) { TimerStyle.Water -> WaterLook; TimerStyle.Seconds -> SecondsLook; TimerStyle.Thread -> ThreadLook }
