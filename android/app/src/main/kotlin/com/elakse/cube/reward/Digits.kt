package com.elakse.cube.reward

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.design.Label
import com.elakse.cube.design.palette
import kotlin.math.roundToInt

/** What an effect is doing to the time. Distances are in dp and [turn] in degrees around [pivot]. */
@Immutable
data class DigitPose(val alpha: Float = 1f, val dy: Float = 0f, val dx: Float = 0f, val scaleX: Float = 1f, val scaleY: Float = 1f, val blur: Float = 0f, val turn: Float = 0f, val pivot: TransformOrigin = TransformOrigin.Center)

/** The time on screen, lent to the effect that celebrates it: whoever writes it says where it is, and the effect moves it with [pose]. */
@Stable
class Digits {
    var text by mutableStateOf(""); var size by mutableFloatStateOf(100f)
    /** Where it stands on the whole screen, or null when there is none and the effect has to bring its own. */
    var place by mutableStateOf<Rect?>(null)
    /** Where the finger that stopped the clock landed, or null when nothing was touched. */
    var touch by mutableStateOf<Offset?>(null)
    var pose by mutableStateOf(REST)
    fun rest() { pose = REST }
    private companion object { val REST = DigitPose() }
}

/** For the text that is lent. */
fun Modifier.lent(digits: Digits?): Modifier = if (digits == null) this else onGloballyPositioned { c ->
    // Its own size, whatever a parent is scaling it to for a moment.
    val middle = c.boundsInRoot().center; val size = Size(c.size.width.toFloat(), c.size.height.toFloat())
    digits.place = Rect(middle - Offset(size.width / 2, size.height / 2), size)
}.posed { digits.pose }

internal fun Modifier.posed(pose: () -> DigitPose) = graphicsLayer {
    val p = pose(); alpha = p.alpha; translationX = p.dx.dp.toPx(); translationY = p.dy.dp.toPx(); scaleX = p.scaleX; scaleY = p.scaleY; rotationZ = p.turn; transformOrigin = p.pivot
    renderEffect = if (p.blur > .1f) BlurEffect(p.blur.dp.toPx(), p.blur.dp.toPx()) else null
}

/** The same figures drawn by an effect, in the same place: for the ones it repaints, and where there is no timer behind. */
@Composable
internal fun Copy(text: String, size: Float, middle: Offset, modifier: Modifier = Modifier, color: Color = palette.ink) =
    Box(Modifier.offset { IntOffset(middle.x.roundToInt(), middle.y.roundToInt()) }.wrapContentSize(unbounded = true, align = Alignment.TopStart)) {
        Box(Modifier.graphicsLayer { translationX = -this.size.width / 2; translationY = -this.size.height / 2 }) { Label(text, size.sp, modifier, weight = 500, color = color, tight = true) }
    }
