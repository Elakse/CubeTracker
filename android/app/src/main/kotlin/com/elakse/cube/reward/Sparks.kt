package com.elakse.cube.reward

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * One grain thrown at [at] seconds for [life] of them. Where it starts is in the units of whoever draws it; speeds are in dp a
 * second. [drag] slows it, [pull] is gravity, and [sway] and [rate] make it drift from side to side.
 */
internal class Spark(val x: Float, val y: Float, val vx: Float, val vy: Float, val at: Float, val life: Float, val size: Float, val drag: Float = 0f, val pull: Float = 0f, val sway: Float = 0f, val rate: Float = 0f)

/** A handful of grains, from [hot] to [cold]. Light adds up unless they are [solid]; [stretch] draws them out along their way. */
internal class Sparks(private val cold: Color, private val hot: Color, private val solid: Boolean = false, private val stretch: Float = 0f, make: (Random) -> List<Spark>) {
    private val grains = make(Random(11)); private val turns = Random(5).let { r -> FloatArray(grains.size) { r.nextFloat() } }

    /** Draws them [t] seconds in, thrown from [from], with [scale] pixels for each unit of where they start. */
    fun DrawScope.draw(t: Float, from: Offset, scale: Float) {
        val u = 1.dp.toPx()
        grains.forEachIndexed { i, g ->
            val s = t - g.at; val part = s / g.life; if (part <= 0f || part >= 1f) return@forEachIndexed
            val k = maxOf(.001f, g.drag); val slow = exp(-k * s); val turn = turns[i]; val angle = s * g.rate + turn * 6.3f
            val at = from + Offset(g.x, g.y) * scale + Offset(g.vx * (1 - slow) / k + sin(angle) * g.sway, g.vy * (1 - slow) / k + .5f * g.pull * s * s) * u
            val way = Offset(g.vx * slow + cos(angle) * g.sway * g.rate, g.vy * slow + g.pull * s) * (u * stretch)
            val tone = lerp(hot, cold, ((part + turn * .35f - .15f) / .8f).coerceIn(0f, 1f)).copy(alpha = (part / .06f).coerceAtMost(1f) * (1 - part) * .95f)
            drawLine(tone, at - way, at + way + Offset(.01f, 0f), g.size * 1.6f * u, StrokeCap.Round, blendMode = if (solid) BlendMode.SrcOver else BlendMode.Plus)
        }
    }
}
