package com.elakse.cube.timer

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What a sideways drag anywhere else on the Timer takes along: the distance as it goes, and the speed when it is let go, both in pixels. */
class Slide(val onDrag: (Float) -> Unit, val onThrow: (Float) -> Unit)

/**
 * Something on the Timer that can be tapped and dragged: the scramble and the cube. A finger that stays still on it is still
 * the timer's, so nowhere on the screen fails to start a solve. [onThrow] gets how far a drag went and its speed, in pixels.
 */
class Handle(val zone: () -> Rect, val onTap: () -> Unit, val onDrag: (Offset) -> Unit = {}, val onThrow: (gone: Offset, speed: Offset) -> Unit = { _, _ -> })

/** Feeds raw touches to the engine. While it runs, any touch anywhere stops it. */
@Composable
fun Modifier.timerTouch(engine: TimerEngine, enabled: Boolean = true, handles: List<Handle> = emptyList(), slide: Slide? = null): Modifier {
    val along by rememberUpdatedState(slide); val grips by rememberUpdatedState(handles); val scope = rememberCoroutineScope()
    return if (!enabled) this else pointerInput(engine) {
        awaitPointerEventScope {
            var held: Finger? = null
            while (true) {
                val first = awaitPointerEvent(PointerEventPass.Initial)
                val owned = engine.busy
                val event = if (owned) first else awaitPointerEvent(PointerEventPass.Main)
                for (c in event.changes) {
                    val finger = held
                    if (c.changedToDown() && !c.isConsumed && finger == null) {
                        val free = !owned && engine.rested(c.uptimeMillis)
                        val on = if (free) grips.firstOrNull { it.zone().contains(c.position) } else null
                        held = if (on != null) Handling(engine, on, scope, c) else Timing(engine, along?.takeIf { free }, c)
                        c.consume()
                    }
                    else if (finger != null && c.id == finger.id) { if (c.pressed) finger.move(c, this) else { held = null; finger.up(c) }; c.consume() }
                    else if (owned) c.consume()
                }
                if (event.changes.none { it.pressed }) held = null
            }
        }
    }
}

/** The one finger that counts, from landing to leaving. */
private abstract class Finger(down: PointerInputChange) {
    val id = down.id
    protected val from = down.position; protected val landed = down.uptimeMillis
    abstract fun move(c: PointerInputChange, on: AwaitPointerEventScope)
    abstract fun up(c: PointerInputChange)
}

/** A finger on the timer itself. */
private class Timing(private val engine: TimerEngine, private val slide: Slide?, down: PointerInputChange) : Finger(down) {
    private var sliding = false; private var slid = 0f; private val speed = VelocityTracker()
    init { engine.down(down.position, down.uptimeMillis) }
    override fun move(c: PointerInputChange, on: AwaitPointerEventScope) {
        if (sliding) { val d = c.positionChange().x; slid += d; speed.addPosition(c.uptimeMillis, Offset(slid, 0f)); slide?.onDrag?.invoke(d); return }
        if (slide == null || c.uptimeMillis - landed >= 600) return
        val far = with(on) { SWIPE.toPx() }; val gone = c.position - from
        if (abs(gone.x) <= far || abs(gone.y) >= far) return
        // The Timer is the first tab: only what is at its right can be brought in.
        if (gone.x < 0) { engine.cancel(); sliding = true }
    }
    override fun up(c: PointerInputChange) { if (sliding) slide?.onThrow?.invoke(speed.calculateVelocity().x) else engine.up(c.uptimeMillis) }
}

/** A finger on a [Handle]: it is a tap, a drag or, once it has been still for a moment, the timer's. */
private class Handling(private val engine: TimerEngine, private val handle: Handle, scope: CoroutineScope, down: PointerInputChange) : Finger(down) {
    private var asked = false; private var dragging = false
    private val speed = VelocityTracker().also { it.addPosition(down.uptimeMillis, down.position) }
    // With a timer that needs no holding, a slow tap would already start it: there the handle keeps every touch.
    private val patience: Job? = if (engine.holds) scope.launch { delay(PATIENCE_MS); if (!engine.busy) { asked = true; engine.down(from, SystemClock.uptimeMillis()) } } else null

    override fun move(c: PointerInputChange, on: AwaitPointerEventScope) {
        speed.addPosition(c.uptimeMillis, c.position)
        if (!dragging) {
            if (engine.phase == Phase.Ready || (c.position - from).getDistance() < on.viewConfiguration.touchSlop) return
            dragging = true; patience?.cancel(); if (asked) { asked = false; if (engine.busy) engine.cancel() else engine.up(c.uptimeMillis) }
        }
        handle.onDrag(c.positionChange())
    }
    override fun up(c: PointerInputChange) {
        patience?.cancel(); val started = asked && engine.phase == Phase.Ready
        if (asked) engine.up(c.uptimeMillis)
        if (dragging) handle.onThrow(c.position - from, speed.calculateVelocity().let { Offset(it.x, it.y) }) else if (!started) handle.onTap()
    }
}

/** How far a finger goes for it to be a swipe. */
internal val SWIPE = 36.dp
/** How long a finger can rest on a [Handle] before the timer takes it. */
private const val PATIENCE_MS = 130L
