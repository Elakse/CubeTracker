package com.elakse.cube.timer

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.elakse.cube.App
import com.elakse.cube.core.Category
import com.elakse.cube.core.Kind
import com.elakse.cube.core.Penalty
import com.elakse.cube.core.Reward
import com.elakse.cube.core.Effect
import com.elakse.cube.core.Solve
import com.elakse.cube.core.Times
import com.elakse.cube.core.Titles
import com.elakse.cube.data.History
import com.elakse.cube.data.InspectionVoice
import com.elakse.cube.video.Camera
import kotlinx.coroutines.CoroutineScope

/** What the phone does under the finger; the screen supplies it. */
fun interface Touch { fun feel(kind: Kind); enum class Kind { Ready, Go, Stop, Warn } }

/** The Timer screen's memory: the attempt in progress, the last result and what it earned. */
@Stable
class TimerModel(private val app: App, scope: CoroutineScope, private val touch: Touch, val camera: Camera) : TimerEngine.Events {
    /** A time so short it was probably an accident: nothing is saved until the person decides. */
    class Pending(val rawMs: Int, val penalty: Penalty, val scramble: String, val line: String)

    val engine = TimerEngine(scope, { app.prefs.value.let { TimerEngine.Rules(it.inspection, it.tapToStart) } }, this)
    val virtual = VirtualTimer(app, scope, touch) { puzzle, solve -> app.store.history(Category.virtualId(puzzle))?.let { save(it, solve) } }
    private val voice = InspectionVoice(app)
    var last by mutableStateOf<Pair<String, String>?>(null); private set
    var pending by mutableStateOf<Pending?>(null); private set
    var reward by mutableStateOf<Reward?>(null)
    var rewards by mutableIntStateOf(0); private set
    var typed by mutableStateOf("")
    var typedPenalty by mutableStateOf(Penalty.None)

    /** The library being timed by hand, if the chosen one is. */
    private val timed get() = app.store.state.value.active?.takeIf { it.kind == Kind.Physical }
    override fun mayStart() = pending == null && timed?.let { app.scrambles.current(it.puzzle).value.isNotEmpty() } == true
    override fun attemptBegan(inspecting: Boolean) { reward = null; if (!inspecting || app.prefs.value.videoInspection) camera.record() }
    override fun attemptDropped() { voice.stop(); camera.discard() }
    override fun ready() = touch.feel(Touch.Kind.Ready)
    override fun started() { voice.stop(); touch.feel(Touch.Kind.Go); if (app.prefs.value.inspection && !app.prefs.value.videoInspection) camera.record() }
    override fun cue(second: Int) { touch.feel(Touch.Kind.Warn); if (app.prefs.value.voice) voice.say(second) }

    override fun finished(rawMs: Int, penalty: Penalty) {
        touch.feel(Touch.Kind.Stop); voice.stop()
        val history = timed ?: return
        val scramble = app.scrambles.current(history.puzzle).value
        if (rawMs > 0 && rawMs / 1000.0 < shortest(history)) { camera.hold(); pending = Pending(rawMs, penalty, scramble, Titles.reward(accident(history, rawMs)).line) }
        else save(history, Solve(rawMs, penalty, scramble, System.currentTimeMillis()))
    }

    private fun accident(history: History, rawMs: Int) = Titles.moment(history.profile, history.values + minOf(rawMs / 1000.0, 1.0), history.profile)

    /** Below this a time is taken for an accidental touch. */
    private fun shortest(history: History): Double {
        val valid = history.values.filter { it.isFinite() }
        return if (valid.size < 5) 1.0 else minOf(Titles.ACCIDENT, valid.takeLast(100).average() * 0.35)
    }

    private fun save(history: History, solve: Solve) {
        val before = history.profile
        val after = app.store.add(history.id, solve) ?: return
        last = history.id to solve.id
        val limit = app.prefs.value.videoMax
        if (history.kind == Kind.Physical) {
            if (limit > 0 && solve.rawMs > limit * 1000) camera.discard() else camera.keep(solve.id)
            app.scrambles.next(history.puzzle)
        }
        reward = if (app.prefs.value.effects) Titles.reward(Titles.moment(before, after.values, after.profile)).takeIf { it.effect != Effect.None } else null
        rewards++
    }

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
        val solve = Solve(raw, typedPenalty, app.scrambles.current(history.puzzle).value, System.currentTimeMillis())
        typed = ""; typedPenalty = Penalty.None; touch.feel(Touch.Kind.Stop); save(history, solve)
    }
}
