package com.elakse.cube.timer

import android.os.SystemClock
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import com.elakse.cube.core.Penalty
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class Phase { Idle, Inspecting, Holding, Ready, Running, Stopped }

/**
 * The timer itself, with no idea of what is on screen. It measures with the times the
 * touch panel reports, so a slow frame never adds to a solve.
 */
@Stable
class TimerEngine(private val scope: CoroutineScope, private val rules: () -> Rules, private val events: Events) {
    class Rules(val inspection: Boolean, val tapToStart: Boolean)
    interface Events {
        /** False keeps the timer from starting, for example while the scramble is being made. */
        fun mayStart(): Boolean = true
        fun attemptBegan(inspecting: Boolean) {}
        fun attemptDropped() {}
        /** The finger has landed and the light begins to spread, or has left before time. */
        fun holding() {}
        fun letGo() {}
        fun ready() {}
        fun started() {}
        fun cue(second: Int) {}
        fun finished(rawMs: Int, penalty: Penalty)
    }

    var phase by mutableStateOf(Phase.Idle); private set
    /** Where the finger is, for the light that spreads from it. */
    var touch by mutableStateOf(Offset.Zero); private set
    var startedAt by mutableLongStateOf(0L); private set
    var inspectingSince by mutableLongStateOf(0L); private set
    /** When the inspection ran out without a start, or 0. */
    var expiredAt by mutableLongStateOf(0L); private set
    private var inspected by mutableStateOf(false)
    private var hold: Job? = null
    private var watch: Job? = null
    private var restartAt = 0L
    private var swallow = false

    /** The inspection is being counted, also while the finger is already down to start. */
    val inspecting get() = phase == Phase.Inspecting || (inspected && (phase == Phase.Holding || phase == Phase.Ready))
    val busy get() = phase == Phase.Inspecting || phase == Phase.Holding || phase == Phase.Ready || phase == Phase.Running
    /** Everything but the time steps aside. */
    val focused get() = phase == Phase.Ready || phase == Phase.Running || phase == Phase.Inspecting || (phase == Phase.Holding && inspected)

    /** Starting takes holding, and not just a touch. */
    val holds get() = rules().let { !it.tapToStart && !it.inspection }
    /** False for a moment after stopping, when a second hand can still be landing. */
    fun rested(time: Long) = time >= restartAt

    fun down(at: Offset, time: Long) {
        if (phase == Phase.Running) { touch = at; stop(time); swallow = true; return }
        if (phase == Phase.Holding || phase == Phase.Ready || time < restartAt || !events.mayStart()) { swallow = phase != Phase.Holding && phase != Phase.Ready; return }
        swallow = false; touch = at; expiredAt = 0L
        val r = rules()
        if (r.inspection && phase != Phase.Inspecting) { inspected = true; inspectingSince = time; phase = Phase.Inspecting; swallow = true; events.attemptBegan(true); watchInspection(); return }
        if (phase != Phase.Inspecting) { inspected = false; events.attemptBegan(false) }
        if (r.tapToStart) { phase = Phase.Ready; events.ready(); return }
        phase = Phase.Holding; events.holding()
        hold = scope.launch { delay(HOLD_MS); if (phase == Phase.Holding) { phase = Phase.Ready; events.ready() } }
    }

    fun up(time: Long) {
        hold?.cancel()
        if (swallow) { swallow = false; return }
        when (phase) {
            Phase.Holding -> { events.letGo(); if (inspected) phase = Phase.Inspecting else { phase = Phase.Idle; events.attemptDropped() } }
            Phase.Ready -> { watch?.cancel(); startedAt = time; penalty = if (inspected) judge(time) else Penalty.None; phase = Phase.Running; events.started() }
            else -> Unit
        }
    }

    private var penalty = Penalty.None
    private fun judge(time: Long) = (time - inspectingSince).let { if (it >= 17_000) Penalty.Dnf else if (it >= 15_000) Penalty.Plus2 else Penalty.None }

    private fun stop(time: Long) {
        phase = Phase.Stopped; restartAt = time + COOLDOWN_MS
        events.finished(((time - startedAt) / 10 * 10).toInt().coerceAtLeast(10), penalty)
    }

    private fun watchInspection() {
        watch?.cancel()
        watch = scope.launch {
            for (second in intArrayOf(8, 12, 15, 17)) {
                delay((inspectingSince + second * 1000L - SystemClock.uptimeMillis()).coerceAtLeast(0))
                if (second < 17) events.cue(second)
            }
            hold?.cancel(); swallow = true
            expiredAt = SystemClock.uptimeMillis(); phase = Phase.Stopped; restartAt = expiredAt + COOLDOWN_MS
            events.finished(0, Penalty.Dnf)
        }
    }

    /** Leaves an attempt without recording it. */
    fun cancel() { hold?.cancel(); watch?.cancel(); if (busy) { events.letGo(); events.attemptDropped() }; swallow = false; phase = Phase.Idle }
    fun reset() { if (!busy) phase = Phase.Idle }

    companion object { const val HOLD_MS = 350L; const val COOLDOWN_MS = 600L }
}
