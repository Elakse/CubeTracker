package com.elakse.cube.timer

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import com.elakse.cube.design.palette
import kotlin.math.hypot

/** Light that spreads from the finger while it holds; once it covers the screen the timer is armed. */
@Composable
fun Flood(phase: Phase, from: Offset) {
    val reach = remember { Animatable(0f) }
    val colour by animateColorAsState(if (phase == Phase.Ready) palette.ready else palette.holding, tween(140), label = "flood")
    LaunchedEffect(phase) {
        when (phase) {
            Phase.Holding -> { reach.snapTo(0f); reach.animateTo(1f, tween(TimerEngine.HOLD_MS.toInt(), easing = FastOutSlowInEasing)) }
            Phase.Ready -> reach.animateTo(1f, tween(120))
            else -> reach.animateTo(0f, tween(260, easing = FastOutSlowInEasing))
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        if (reach.value <= 0f) return@Canvas
        val far = maxOf(hypot(from.x, from.y), hypot(size.width - from.x, from.y), hypot(from.x, size.height - from.y), hypot(size.width - from.x, size.height - from.y))
        drawCircle(colour, far * reach.value, from)
    }
}
