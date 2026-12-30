package com.elakse.cube.reward

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import com.elakse.cube.design.Palette
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin

// ---- The stop of Seconds: a wave leaves the finger and every mark it passes turns to look at it ----

private const val GAP = 40f
/** How far the wave gets in the end, and how soon, in dp. */
private const val REACH = 2300f; private const val PACE = 1.15f
private fun front(t: Float) = REACH * (1 - exp(-t * PACE))

/** When the wave gets [at] dp away. */
internal fun compassArrives(at: Float) = -ln(1 - (at / REACH).coerceIn(0f, .95f)) / PACE

@Composable
internal fun Compass(scene: Scene, from: Offset, p: Palette, clock: () -> Float) = Canvas(Modifier.fillMaxSize()) {
    val u = scene.unit; val gap = GAP * u; val wave = front(clock()) * u
    var y = from.y % gap - gap / 2
    while (y < size.height + gap) {
        var x = from.x % gap - gap / 2
        while (x < size.width + gap) {
            val dx = x - from.x; val dy = y - from.y; val far = hypot(dx, dy).coerceAtLeast(1f); val s = (wave - far) / (1500 * u)
            val alpha = if (s <= 0f) 0f else out(s / .05f) * (1 - soft(.12f, .54f, s)) * scene.quiet(x, y)
            if (alpha > .01f) {
                val turn = atan2(dy, dx) + (1 - (s / .4f).coerceAtMost(1f)).pow(5) * 2 * PI.toFloat() * .3f; val long = (4 + 8 * exp(-s * 6)) * u; val push = 16 * exp(-s * 7) * u
                val at = Offset(x + dx / far * push, y + dy / far * push); val arm = Offset(cos(turn) * long, sin(turn) * long)
                drawLine(p.accent.copy(alpha = alpha), at - arm, at + arm, (2.2f + 1.3f * exp(-s * 8)) * u, StrokeCap.Round)
            }
            x += gap
        }
        y += gap
    }
}
