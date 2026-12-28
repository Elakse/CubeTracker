package com.elakse.cube.timer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.App
import com.elakse.cube.core.Effect
import com.elakse.cube.core.Penalty
import com.elakse.cube.core.Puzzle
import com.elakse.cube.core.Solve
import com.elakse.cube.core.Times
import com.elakse.cube.core.VirtualAttempt
import com.elakse.cube.cube.Cross
import com.elakse.cube.cube.CubePicture
import com.elakse.cube.cube.Orbit
import com.elakse.cube.cube.Turner
import com.elakse.cube.cube.lens
import com.elakse.cube.cube.turnable
import com.elakse.cube.data.History
import com.elakse.cube.design.Glyph
import com.elakse.cube.design.Grid
import com.elakse.cube.design.Icon
import com.elakse.cube.design.IconKey
import com.elakse.cube.design.Label
import com.elakse.cube.design.MainKey
import com.elakse.cube.design.palette
import com.elakse.cube.ui.LocalState
import com.elakse.cube.ui.settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** The virtual cube's side of the Timer. An unfinished solve waits, clock running, while the person looks at other screens. */
@Stable
class VirtualTimer(private val app: App, private val scope: CoroutineScope, private val touch: Touch, private val onSolved: (Puzzle, Solve) -> Unit) {
    val turner = Turner(scope); val orbit = Orbit(free = true)
    private var attempt: VirtualAttempt? = null
    private var puzzle: Puzzle? = null
    private var coming: Job? = null
    /** When the clock started, while it runs. */
    var startedAt by mutableStateOf<Long?>(null); private set
    /** The result, until the next scramble. */
    var result by mutableStateOf<Int?>(null); private set
    var ready by mutableStateOf(false); private set
    val running get() = startedAt != null

    fun open(puzzle: Puzzle) { if (this.puzzle != puzzle) { this.puzzle = puzzle; next() } }
    fun next() {
        val puzzle = puzzle ?: return
        coming?.cancel(); ready = false; startedAt = null; attempt = null
        coming = scope.launch {
            val fresh = VirtualAttempt(app.scrambles.take(puzzle), Cross.turns[app.prefs.value.cube.cross].orEmpty())
            attempt = fresh; result = null; turner.show(fresh.cube); orbit.reset(); ready = true
        }
    }
    fun turned(move: String, began: Long, now: Long) {
        val now = maxOf(now, began); val a = attempt ?: return
        a.turn(move, began, now); startedAt = a.startedAt
        val raw = a.rawMs
        touch.feel(if (raw == null) Touch.Kind.Go else Touch.Kind.Stop)
        if (raw != null) { startedAt = null; ready = false; result = raw; onSolved(puzzle!!, Solve(raw, Penalty.None, a.scramble, System.currentTimeMillis(), replay = a.replay().text)) }
    }
}

/** Time, cube and what to do next. The first turn starts the clock and the last one stops it. */
@Composable
fun ColumnScope.VirtualPane(model: TimerModel, history: History) {
    val cube = model.virtual; val settings = settings(); val state = LocalState.current; val p = palette
    LaunchedEffect(history.puzzle) { cube.open(history.puzzle) }
    // A swipe from the edge is an easy slip while turning; leaving a running solve takes the button.
    BackHandler(cube.running) {}
    val since = cube.startedAt
    val text = if (since == null) Times.format((cube.result ?: 0) / 1000.0) else if (settings.hideTime) "···" else Times.format(ticking { it - since } / 1000.0, 1)
    Box(Modifier.fillMaxWidth().height(96.dp), Alignment.Center) { BigTime(text, if (since == null && cube.result == null) p.faint else p.ink, 92) }
    Box(Modifier.fillMaxWidth().height(28.dp).padding(horizontal = Grid.margin), Alignment.Center) {
        model.reward?.takeIf { it.effect == Effect.Thud || it.effect == Effect.Accident }?.let { Label(it.line, 18.sp, weight = 600, color = p.trend) }
    }
    val look = settings.cube.copy(shadow = false)
    Box(Modifier.weight(1f).fillMaxWidth().systemGestureExclusion().turnable(cube.turner, cube.orbit, { lens(look, cube.orbit, it) }, !cube.ready, cube::turned)) {
        CubePicture(cube.turner.pose, look, cube.orbit, Modifier.fillMaxSize())
    }
    Row(Modifier.fillMaxWidth().height(Grid.bar).padding(horizontal = 20.dp), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
        if (cube.result != null) {
            if (model.solve() != null) IconKey(Glyph.Trash, "Delete", box = Grid.bar) { model.drop()?.let { state.undo.action = it }; cube.next() }
            MainKey("Next scramble", { model.reward = null; cube.next() }, Modifier.weight(1f)) { ink -> Icon(Glyph.Shuffle, color = ink) }
        } else IconKey(Glyph.Shuffle, "New scramble", box = Grid.bar) { cube.next() }
    }
}
