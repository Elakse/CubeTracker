package com.elakse.cube.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A picture holding many frames of a piece, left to right and down. The middle frame of [Sway] and [Rusty] is the piece at
 * rest. [Sway] turns it 26 degrees to each side; [Turn] is the way round behind it.
 */
enum class Sheet(val suffix: String, val across: Int, val down: Int, val frames: Int) {
    Sway("-sway", 6, 6, 35), Turn("-turn", 6, 5, 30), Rusty("-rusty-sway", 5, 3, 13);
    val rest get() = if (this == Turn) -1 else frames / 2
}

/** One frame of a [Sheet]. */
data class Shot(val sheet: Sheet, val frame: Int) { val still get() = frame == sheet.rest }

/** Two neighbouring frames and how far between them the piece is. */
data class Between(val a: Shot, val b: Shot, val mix: Float)

/** Which frames show a piece from where. */
object Turntable {
    private const val ARC = 26f
    /** Where the frames of [Sheet.Turn] stand: wide apart behind the piece, close together where they meet the front. */
    private val BEHIND = FloatArray(Sheet.Turn.frames) { val s = (it + 1f) / (Sheet.Turn.frames + 1) * 2 - 1; 180 + 154 * (.9f * (1.5f * s - .5f * s * s * s) + .1f * s) }
    private val PATH = floatArrayOf(ARC) + BEHIND + floatArrayOf(360 - ARC)

    /** [at] goes from 0, the piece seen from its right, through .5, square to you, to 1, seen from its left. */
    fun sway(at: Float, sheet: Sheet = Sheet.Sway): Between {
        val x = at.coerceIn(0f, 1f) * (sheet.frames - 1); val i = x.toInt().coerceAtMost(sheet.frames - 2)
        return Between(Shot(sheet, i), Shot(sheet, i + 1), x - i)
    }

    /** Any direction, in degrees; 0 is the front. */
    fun around(degrees: Float): Between {
        var yaw = ((degrees % 360) + 360) % 360; if (yaw >= 360 - ARC) yaw -= 360
        if (yaw <= ARC) return sway((yaw / ARC + 1) / 2)
        val i = (PATH.indexOfFirst { it > yaw } - 1).coerceAtLeast(0)
        fun shot(j: Int) = when { j == 0 -> Shot(Sheet.Sway, Sheet.Sway.frames - 1); j > Sheet.Turn.frames -> Shot(Sheet.Sway, 0); else -> Shot(Sheet.Turn, j - 1) }
        // Far apart, so they swap quickly instead of ghosting.
        val v = (((yaw - PATH[i]) / (PATH[i + 1] - PATH[i]) - .33f) / .34f).coerceIn(0f, 1f)
        return Between(shot(i), shot(i + 1), v * v * (3 - 2 * v))
    }
}

/** The turn that brings a new title's piece home, by seconds since it began. */
object Unlocking {
    /** The piece is home after [TURN]; everything is over by [LAST]. */
    const val TURN = 1.25f
    const val LAST = 2.1f
    private fun soft(t: Float) = t.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
    fun yaw(t: Float) = 360 * (1 - (1 - (t / TURN).coerceIn(0f, 1f)).pow(3.2f))
    fun size(t: Float) = .72f + .28f * (1 - (1 - (t / .7f).coerceIn(0f, 1f)).pow(3))
    fun shown(t: Float) = soft(t / .22f)
    /** How much of its shadow and light has reached the banner. */
    fun near(t: Float) = soft(t / (TURN * .8f))
}

/** How a piece chases where it should look. A rusty one has seized up: it holds until the pull is strong enough, then gives all at once. */
class Swing(private val rusty: Boolean) {
    /** See [Turntable.sway]. */
    var at = REST; private set
    private var goal: Float? = null

    private fun holds(target: Float) = abs(target - at) <= if (abs(target - REST) < .015f) .03f else STUCK
    /** True when nothing would move, so nobody needs to ask again until [target] changes. */
    fun settled(target: Float) = if (rusty) goal == null && holds(target) else abs(target - at) < .001f

    fun step(target: Float, seconds: Float) {
        if (!rusty) { at += (target - at) * (1 - exp(-seconds * FOLLOW)); if (abs(target - at) < .001f) at = target; return }
        if (goal == null && !holds(target)) goal = target
        val to = goal ?: return
        at += (to - at) * (1 - exp(-seconds * SLIP))
        if (abs(to - at) < .008f) { at = to; goal = null }
    }

    companion object { const val REST = .5f; private const val FOLLOW = 12f; private const val STUCK = .22f; private const val SLIP = 16f }
}

/**
 * How far the phone has turned left or right from the way it was being held, from its rotation as a quaternion.
 * What counts as straight follows the hand slowly, so any comfortable position ends up being it.
 */
class Lean {
    private var home: FloatArray? = null
    fun reset() { home = null }

    /** [now] is w, x, y, z. The answer goes from -1 to 1, positive with the phone's right side away from you. */
    fun read(now: FloatArray, seconds: Float): Float {
        val from = home ?: now.copyOf().also { home = it }
        val turned = times(floatArrayOf(from[0], -from[1], -from[2], -from[3]), now)
        var angle = 2 * atan2(turned[2], turned[0]); if (angle > PI) angle -= (2 * PI).toFloat(); if (angle < -PI) angle += (2 * PI).toFloat()
        val over = angle - angle.coerceIn(-SPAN, SPAN)
        // Past the end the reference is dragged along, so turning back is felt at once.
        var next = if (over == 0f) from else times(from, floatArrayOf(cos(over / 2), 0f, sin(over / 2), 0f))
        val k = 1 - exp(-seconds / DRIFT); val near = if (next.indices.sumOf { (next[it] * now[it]).toDouble() } < 0) -1f else 1f
        next = FloatArray(4) { next[it] + (now[it] * near - next[it]) * k }
        val long = sqrt(next.sumOf { (it * it).toDouble() }).toFloat(); home = FloatArray(4) { next[it] / long }
        return ((angle - over) / SPAN).let { if (abs(it) < .012f) 0f else it }
    }

    private fun times(a: FloatArray, b: FloatArray) = floatArrayOf(
        a[0] * b[0] - a[1] * b[1] - a[2] * b[2] - a[3] * b[3], a[0] * b[1] + a[1] * b[0] + a[2] * b[3] - a[3] * b[2],
        a[0] * b[2] - a[1] * b[3] + a[2] * b[0] + a[3] * b[1], a[0] * b[3] + a[1] * b[2] - a[2] * b[1] + a[3] * b[0],
    )

    companion object {
        /** Turning the phone this far, in radians, shows all there is to see: a little less than the piece itself turns. */
        const val SPAN = .40f
        /** Seconds the reference takes to catch up with the hand. */
        const val DRIFT = 7f
    }
}
