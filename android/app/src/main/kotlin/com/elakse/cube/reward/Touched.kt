package com.elakse.cube.reward

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

// ---- What the stops that begin under the finger share ----

/** Where a stop is born: under the finger, or at the foot of the screen when nothing was touched. */
internal fun Digits.from(screen: Size) = touch ?: Offset(screen.width / 2, screen.height)

/** The time gives way as the wave reaches it and swings back. [arrives] says when the wave is that many dp away. */
internal fun Digits.nudged(t: Float, from: Offset, density: Float, arrives: (Float) -> Float): DigitPose {
    val way = (place?.center ?: return DigitPose()) - from; val far = way.getDistance(); if (far < 1f) return DigitPose()
    val s = t - arrives((far / density - 60).coerceAtLeast(0f)); if (s <= 0f) return DigitPose()
    val push = 9 * exp(-s * 9) * sin(s * 20); return DigitPose(dx = way.x / far * push, dy = way.y / far * push)
}

/** Room to read the time: 0 on it and 1 once clear of it, for what crosses the whole screen. */
internal fun Scene.quiet(x: Float, y: Float) = soft(.5f, 1f, hypot((x - middle.x) / (time.width / 2 + tall * .5f * unit), (y - middle.y) / (tall * .85f * unit)))
