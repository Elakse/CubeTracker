package com.elakse.cube.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Every hue around, paler towards the middle. [rgb] is 0xRRGGBB. */
@Composable
fun ColourWheel(rgb: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val change by rememberUpdatedState(onChange)
    Canvas(modifier.aspectRatio(1f).semantics { contentDescription = "Colour" }.pointerInput(Unit) {
        awaitEachGesture {
            val r = size.width / 2f
            fun at(p: Offset) { val x = p.x - r; val y = p.y - r; change(Color.hsv(((atan2(y, x) * 180 / PI).toFloat() + 360) % 360, (hypot(x, y) / (r * RIM)).coerceIn(0f, 1f), 1f).toArgb() and 0xFFFFFF) }
            val down = awaitFirstDown(); down.consume(); at(down.position)
            drag(down.id) { it.consume(); at(it.position) }
        }
    }) {
        val r = size.width / 2; val c = Offset(r, r); val rim = r * RIM
        drawCircle(Brush.sweepGradient(List(13) { Color.hsv(it * 30f % 360, 1f, 1f) }, c), rim, c)
        drawCircle(Brush.radialGradient(listOf(Color.White, Color.White.copy(alpha = 0f)), c, rim), rim, c)
        val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(rgb or (0xFF shl 24), it) }; val a = hsv[0] * PI / 180
        val knob = c + Offset((cos(a) * hsv[1] * rim).toFloat(), (sin(a) * hsv[1] * rim).toFloat())
        drawCircle(Color.Black.copy(alpha = .25f), 19.dp.toPx(), knob + Offset(0f, 2.dp.toPx()))
        drawCircle(Color(rgb or (0xFF shl 24)), 17.dp.toPx(), knob); drawCircle(Color.White, 17.dp.toPx(), knob, style = Stroke(3.5.dp.toPx()))
    }
}
/** The wheel's edge, leaving room for the knob. */
private const val RIM = .88f
