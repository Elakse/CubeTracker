package com.elakse.cube.timer

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.elakse.cube.data.TimerStyle
import com.elakse.cube.design.LocalMotion
import com.elakse.cube.design.palette

/** What the timer is going through, for its style to draw. */
enum class Moment { Inspection, Start, Expiry }

/** How long a start or an expiry moves, in seconds. */
internal const val MOTION = .9f

/** Draws around the time, in the middle of the space it is given, what is happening since [since] (uptime). It never says the time, which may be hidden. */
@Composable
fun TimerMotion(style: TimerStyle, moment: Moment?, since: Long, flooded: Boolean = false) {
    if (moment == null || !LocalMotion.current) return
    key(style, moment, since) {
        fun gone() = (SystemClock.uptimeMillis() - since).coerceAtLeast(0) / 1000f
        var t by remember { mutableFloatStateOf(gone()) }
        LaunchedEffect(Unit) { while (moment == Moment.Inspection || t < MOTION) withFrameNanos { t = gone() } }
        val p = palette; val look = style.look
        Canvas(Modifier.fillMaxSize()) {
            if (moment != Moment.Inspection && t >= MOTION) return@Canvas
            val tone = when { flooded -> p.onFlood; moment == Moment.Expiry || (moment == Moment.Inspection && t >= LIMIT) -> p.danger; moment == Moment.Inspection && t >= 12 -> p.gold; else -> p.accent }
            val dial = Dial(this, center, minOf(size.width * .40f, 164.dp.toPx()), 1.dp.toPx(), tone, if (flooded) p.onFlood else p.muted)
            with(look) { when (moment) { Moment.Inspection -> dial.inspection(t); Moment.Start -> dial.start(t); Moment.Expiry -> dial.expiry(t) } }
        }
    }
}

/** The moment the engine is in, and since when. */
internal val TimerEngine.moment: Pair<Moment, Long>? get() = when {
    inspecting -> Moment.Inspection to inspectingSince
    phase == Phase.Running -> Moment.Start to startedAt
    phase == Phase.Stopped && expiredAt > 0 -> Moment.Expiry to expiredAt
    else -> null
}
