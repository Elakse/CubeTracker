package com.elakse.cube.reward

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.elakse.cube.design.Palette
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.ln

// ---- The stop of Thread: threads stretched from side to side, and one blow that crosses them ----

private const val GAP = 26f; private const val STEP = 6f; private const val PACE = 2.1f

/** How far the blow would get, in pixels: well past the farthest corner. */
internal fun clothReach(from: Offset, screen: Size) = 1.5f * hypot(maxOf(from.x, screen.width - from.x), maxOf(from.y, screen.height - from.y))
/** When the blow is [at] away, in the unit of [reach]. */
internal fun clothArrives(at: Float, reach: Float) = -ln(1 - (at / reach).coerceIn(0f, .95f)) / PACE

@Composable
internal fun Cloth(scene: Scene, from: Offset, p: Palette, clock: () -> Float) {
    val rest = remember { Path() }
    Canvas(Modifier.fillMaxSize()) {
        val t = clock(); val u = scene.unit; val gap = GAP * u; val step = STEP * u; val front = clothReach(from, size) * (1 - exp(-t * PACE)); val left = 1 - soft(.62f, 1.12f, t); val high = 18 * exp(-t * .8f) * u
        rest.rewind()
        var y = from.y % gap - gap / 2
        while (y < size.height + gap) {
            val dy = y - from.y; var last = Offset.Zero; var x = -step; var first = true
            while (x <= size.width + step) {
                val far = hypot(x - from.x, dy).coerceAtLeast(1f); val off = ((front - far) / u - 26) / 34; val lit = exp(-off * off); val at = Offset(x, y + high * lit * dy / far)
                if (first) rest.moveTo(at.x, at.y) else {
                    rest.lineTo(at.x, at.y)
                    if (lit > .03f) drawLine(p.accent.copy(alpha = .9f * lit * left * scene.quiet(at.x, at.y)), last, at, (.9f + 2.6f * lit) * u, StrokeCap.Round)
                }
                first = false; last = at; x += step
            }
            y += gap
        }
        drawPath(rest, p.accent.copy(alpha = .05f * left), style = Stroke(.9f * u))
    }
}
