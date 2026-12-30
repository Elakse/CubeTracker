package com.elakse.cube.timer

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import com.elakse.cube.App
import com.elakse.cube.core.Category
import com.elakse.cube.core.Effect
import com.elakse.cube.core.Kind
import com.elakse.cube.core.Penalty
import com.elakse.cube.core.Reward
import com.elakse.cube.core.Solve
import com.elakse.cube.core.Times
import com.elakse.cube.core.Titles
import com.elakse.cube.data.History
import com.elakse.cube.data.InspectionVoice
import com.elakse.cube.feel.Cue
import com.elakse.cube.feel.Feel
import com.elakse.cube.reward.Digits
import com.elakse.cube.video.Camera
import kotlinx.coroutines.CoroutineScope

/** What every timer feels like in the hand, from the finger landing to the clock stopping. */
abstract class TimedFeel(private val feel: Feel) : TimerEngine.Events {
    override fun holding() = feel.swell(TimerEngine.HOLD_MS.toInt())
    override fun letGo() = feel.hush()
    override fun ready() = feel.play(Cue.Ready)
    override fun started() = feel.play(Cue.Go)
    override fun finished(rawMs: Int, penalty: Penalty) = feel.play(Cue.Finish)
}

/** The Timer screen's memory: the attempt in progress, the last result and what it earned. */
@Stable
class TimerModel(private val app: App, scope: CoroutineScope, private val feel: Feel, val camera: Camera) : TimedFeel(feel) {
    /** A time so short it was probably an accident: nothing is saved until the person decides. */
    class Pending(val rawMs: Int, val penalty: Penalty, val scramble: String, val line: String)

    val engine = TimerEngine(scope, { app.prefs.value.let { TimerEngine.Rules(it.inspection, it.tapToStart) } }, this)
    val virtual = VirtualTimer(app, scope, feel) { puzzle, solve -> app.store.history(Category.virtualId(puzzle))?.let { save(it, solve) } }
    private val voice = InspectionVoice(app)
    var last by mutableStateOf<Pair<String, String>?>(null); private set
    var pending by mutableStateOf<Pending?>(null); private set
    var reward by mutableStateOf<Reward?>(null)
    var rewards by mutableIntStateOf(0); private set
    /** The time on screen, for whatever celebrates it. */
    val digits = Digits()
    var typed by mutableStateOf("")
    var typedPenalty by mutableStateOf(Penalty.None)

    /** The library being timed by hand, if the chosen one is. */
    private val timed get() = app.store.state.value.active?.takeIf { it.kind == Kind.Physical }
    override fun mayStart() = pending == null && timed?.let { app.scrambles.current(it.event).value.isNotEmpty() } == true
    override fun attemptBegan(inspecting: Boolean) { reward = null; if (inspecting) feel.play(Cue.Land); if (!inspecting || app.prefs.value.videoInspection) camera.record() }
    override fun attemptDropped() { voice.stop(); camera.discard() }
    override fun started() { super.started(); voice.stop(); if (app.prefs.value.inspection && !app.prefs.value.videoInspection) camera.record() }
    override fun cue(second: Int) { feel.play(Cue.Call); if (app.prefs.value.voice) voice.say(second) }

    override fun finished(rawMs: Int, penalty: Penalty) {
        super.finished(rawMs, penalty); voice.stop()
        val history = timed ?: return
        val scramble = app.scrambles.current(history.event).value
        if (rawMs > 0 && rawMs / 1000.0 < shortest(history)) { camera.hold(); pending = Pending(rawMs, penalty, scramble, Titles.reward(accident(history, rawMs)).line) }
        else save(history, Solve(rawMs, penalty, scramble, System.currentTimeMillis()), engine.touch)
    }

    private fun accident(history: History, rawMs: Int) = Titles.moment(history.profile, history.values + minOf(rawMs / 1000.0, history.puzzle.fastest / 2), history.profile)

    /** Below this a time is taken for an accidental touch. */
    private fun shortest(history: History): Double {
        val valid = history.values.filter { it.isFinite() }
        return if (valid.size < 5) minOf(1.0, history.puzzle.fastest) else minOf(history.puzzle.fastest, valid.takeLast(100).average() * 0.35)
    }

    private fun save(history: History, solve: Solve, from: Offset? = null) {
        digits.touch = from
        val before = history.profile
        val after = app.store.add(history.id, solve) ?: return
        last = history.id to solve.id
        val limit = app.prefs.value.videoMax
        if (history.kind == Kind.Physical) {
            if (limit > 0 && solve.rawMs > limit * 1000) camera.discard() else camera.keep(solve.id)
            app.scrambles.next(history.event)
        }
        reward = if (app.prefs.value.effects) Titles.reward(Titles.moment(before, after.values, after.profile)).takeIf { it.effect != Effect.None } else null
        rewards++
    }

    /** Another scramble in place of the one on screen. */
    fun skip() { reward = null; timed?.let { app.scrambles.next(it.event) }; feel.play(Cue.Away) }

    fun keep() { val p = pending ?: return; pending = null; timed?.let { save(it, Solve(p.rawMs, p.penalty, p.scramble, System.currentTimeMillis())) } }
    fun discard() { pending = null; camera.discard(); engine.reset() }

    fun solve(): Solve? = last?.let { (category, id) -> app.store.history(category)?.solves?.lastOrNull { it.id == id } }
    fun judge(penalty: Penalty) { val s = solve() ?: return; app.store.replace(last!!.first, s.copy(penalty = penalty)); reward = null }
    /** Removes the last result and returns how to bring it back. */
    fun drop(): (() -> Unit)? { val s = solve() ?: return null; val category = last!!.first; reward = null; last = null; engine.reset(); return app.store.remove(category, s) }
    fun clear() { last = null; pending = null; reward = null; engine.cancel() }

    // ---- Typed times ----
    fun type(digit: Int) { if (typed.isEmpty()) { last = null; reward = null }; typed = (typed + digit).trimStart('0').take(6) }
    fun erase() { typed = typed.dropLast(1) }
    fun enter() {
        val history = timed ?: return
        if (typed.isEmpty() && typedPenalty != Penalty.Dnf) return
        val raw = if (typed.isEmpty()) 0 else Math.round(Times.typed(typed) * 1000).toInt()
        val solve = Solve(raw, typedPenalty, app.scrambles.current(history.event).value, System.currentTimeMillis())
        typed = ""; typedPenalty = Penalty.None; feel.play(Cue.Finish); save(history, solve)
    }
}
