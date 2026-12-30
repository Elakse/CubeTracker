package com.elakse.cube.reward

import android.graphics.RuntimeShader
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp

/** A ring on water: how far it has got, how strong it is, and the length and width of its waves, in dp. */
internal class Ring(val reach: Float, val power: Float, val wave: Float = 34f, val width: Float = 52f)

/** Rings on still water: what everything that lands or breaks sends out. */
internal class Rings {
    private val water = RuntimeShader(Shaders.RINGS); private val brush = ShaderBrush(water); private val sent = FloatArray(24)

    fun DrawScope.draw(from: Offset, tone: Color, dark: Boolean, vararg rings: Ring) {
        if (rings.none { it.power > 0f }) return
        for (i in 0 until 6) { val r = rings.getOrNull(i); sent[i * 4] = r?.reach ?: 0f; sent[i * 4 + 1] = r?.power ?: 0f; sent[i * 4 + 2] = r?.wave ?: 1f; sent[i * 4 + 3] = r?.width ?: 1f }
        water.setFloatUniform("uW", sent); water.setFloatUniform("uTone", tone.red, tone.green, tone.blue); water.setFloatUniform("uAt", from.x, from.y)
        water.setFloatUniform("uUnit", 1.dp.toPx()); water.setFloatUniform("uDark", if (dark) 1f else 0f)
        drawRect(brush)
    }
}

// ---- Time ----
/** Arrives fast and settles. */
internal fun out(t: Float) = t.coerceIn(0f, 1f).let { 1 - (1 - it) * (1 - it) * (1 - it) }
/** Starts slowly. */
internal fun into(t: Float) = t.coerceIn(0f, 1f).let { it * it * it }
/** Slow at both ends. */
internal fun both(t: Float) = t.coerceIn(0f, 1f).let { if (it < .5f) 4 * it * it * it else 1 - (2 - 2 * it).let { u -> u * u * u } / 2 }
internal fun part(t: Float, from: Float, to: Float) = ((t - from) / (to - from)).coerceIn(0f, 1f)
internal fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t
