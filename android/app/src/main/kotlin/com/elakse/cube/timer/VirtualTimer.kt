package com.elakse.cube.timer

import com.elakse.cube.design.Swap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.App
import com.elakse.cube.core.Alg
import com.elakse.cube.core.Cube
import com.elakse.cube.core.Effect
import com.elakse.cube.core.Penalty
import com.elakse.cube.core.Puzzle
import com.elakse.cube.core.Solve
import com.elakse.cube.core.Stats
import com.elakse.cube.core.Times
import com.elakse.cube.core.VirtualAttempt
import com.elakse.cube.cube.Cross
import com.elakse.cube.cube.CubePicture
import com.elakse.cube.cube.Fill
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
import com.elakse.cube.design.palette
import com.elakse.cube.design.press
import com.elakse.cube.feel.Cue
import com.elakse.cube.feel.Feel
import com.elakse.cube.ui.LocalState
import com.elakse.cube.ui.settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** The virtual cube's side of the Timer: its attempt, its clock and the cube being turned. */
@Stable
class VirtualTimer(private val app: App, private val scope: CoroutineScope, private val feel: Feel, private val onSolved: (Puzzle, Solve) -> Unit) {
    val turner = Turner(scope, feel); val orbit = Orbit()
    private var attempt: VirtualAttempt? = null
    private var puzzle: Puzzle? = null
    private var coming: Job? = null
    /** When the clock started, while it runs. */
    var startedAt by mutableStateOf<Long?>(null); private set
    /** The result, until the next scramble. */
    var result by mutableStateOf<Int?>(null); private set
    var ready by mutableStateOf(false); private set
    val running get() = startedAt != null

    fun open(puzzle: Puzzle) { if (this.puzzle != puzzle) { this.puzzle = puzzle; next(quiet = true) } }

    /** Brings another scramble. The cube makes it in front of the person, unless it is [quiet]. */
    fun next(quiet: Boolean = false) {
        val puzzle = puzzle ?: return
        coming?.cancel(); ready = false; startedAt = null; attempt = null; result = null
        coming = scope.launch {
            val hold = Cross.turns[app.prefs.value.cube.cross].orEmpty(); val fresh = VirtualAttempt(app.scrambles.take(puzzle), hold)
            if (!quiet && app.prefs.value.scrambleAnimation) { launch { orbit.home() }; turner.run(Cube().apply(hold), Alg.held(fresh.scramble, hold), TURN_MS) } else orbit.reset()
            attempt = fresh; turner.show(fresh.cube); ready = true
        }
    }

    /** Drops the attempt that is running and returns how to go on with it, its clock never having stopped. */
    fun stop(quiet: Boolean = false): (() -> Unit)? {
        val left = attempt ?: return null; val since = startedAt ?: return null
        next(quiet)
        return { coming?.cancel(); attempt = left; startedAt = since; result = null; turner.show(left.cube); ready = true }
    }

    fun turned(move: String, began: Long, now: Long) {
        val now = maxOf(now, began); val a = attempt ?: return
        val first = a.startedAt == null
        a.turn(move, began, now); startedAt = a.startedAt
        val raw = a.rawMs
        if (raw != null) { feel.play(Cue.Solved); startedAt = null; ready = false; result = raw; onSolved(puzzle!!, Solve(raw, Penalty.None, a.scramble, System.currentTimeMillis(), replay = a.replay().text)) }
        else if (first) feel.play(Cue.Go)
    }

    private companion object { /** A turn of the scramble, quick enough for all of it to take less than a second. */ const val TURN_MS = 34 }
}

/**
 * The virtual cube has the whole screen: a finger on a sticker turns it and anywhere else looks around. Before a solve there is
 * a way out, the key that mixes it and the navigation; while the clock runs, the way out and the key that stops it, both out of the fingers' way.
 */
@Composable
fun VirtualPane(model: TimerModel, history: History, onReturn: () -> Unit, onLeave: () -> Unit) {
    val cube = model.virtual; val settings = settings(); val state = LocalState.current; val p = palette
    LaunchedEffect(history.puzzle) { cube.open(history.puzzle) }
    fun stop() { cube.stop()?.let { state.undo.action = it } }
    // A swipe from the edge is an easy slip while turning; leaving a running solve takes the button.
    BackHandler { if (!cube.running) onLeave() }
    val look = settings.cube.copy(shadow = false); var place by remember { mutableStateOf(Rect.Zero) }
    val calm by animateFloatAsState(if (cube.running) 0f else 1f, tween(200), label = "calm")

    BoxWithConstraints(Modifier.fillMaxSize().systemGestureExclusion().turnable(cube.turner, cube.orbit, { place }, { lens(look, cube.orbit, it) }, !cube.ready, cube::turned)) {
        // Nearly as wide as the screen, so every sticker is an easy target, between the time and the key.
        val side = minOf(Fill.side(maxWidth * .89f), (maxHeight - ABOVE - BELOW) * 1.06f)
        CubePicture(cube.turner.pose, look, cube.orbit, Modifier.align(Alignment.Center).offset(y = (ABOVE - BELOW) / 2 - side * Fill.SINK).requiredSize(side).onPlaced { place = it.boundsInParent() })

        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 58.dp)) {
            val since = cube.startedAt
            val text = if (since == null) Times.format((cube.result ?: 0) / 1000.0) else if (settings.hideTime) "···" else Times.running(ticking { it - since })
            Box(Modifier.fillMaxWidth().height(100.dp), Alignment.Center) { BigTime(text, if (since == null && cube.result == null) p.faint else p.ink, 92, digits = model.digits) }
            Swap(model.reward?.takeIf { it.effect == Effect.Thud || it.effect == Effect.Accident }?.line, Modifier.align(Alignment.CenterHorizontally), Alignment.TopCenter) { if (it != null) Label(it, 18.sp, weight = 600, color = p.trend) }
        }

        Box(Modifier.fillMaxWidth().statusBarsPadding().height(60.dp).padding(horizontal = 12.dp)) {
            IconKey(Glyph.Back, "Leave the virtual cube", Modifier.align(Alignment.CenterStart), color = p.ink) { cube.stop(quiet = true)?.let { again -> state.undo.action = { again(); onReturn() } }; onLeave() }
            if (calm < 1f) Box(Modifier.align(Alignment.CenterEnd).graphicsLayer { alpha = 1f - calm; val s = .8f + .2f * (1f - calm); scaleX = s; scaleY = s }) { RoundKey("Stop", 52.dp, enabled = cube.running, onClick = ::stop) { Box(Modifier.size(17.dp).clip(RoundedCornerShape(5.dp)).background(p.ink)) } }
        }

        if (calm > 0f) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = Grid.nav + 16.dp).height(60.dp).graphicsLayer { alpha = calm; translationY = (1f - calm) * 30.dp.toPx() }) {
            val solved = cube.result != null; val on = !cube.running
            if (solved && model.solve() != null) IconKey(Glyph.Trash, "Delete", Modifier.align(Alignment.CenterStart), box = 52.dp) { if (on) { model.drop()?.let { state.undo.action = it }; cube.next() } }
            else Label("ao5 ${Times.format(remember(history) { Stats.average(history.values, 5) })}", 15.sp, Modifier.align(Alignment.CenterStart), weight = 600, color = p.muted)
            RoundKey(if (solved) "Next scramble" else "New scramble", 60.dp, Modifier.align(Alignment.Center), solid = true, enabled = on, onClick = { model.reward = null; cube.next() }) {
                Crossfade(solved, animationSpec = tween(160), label = "key") { done -> Icon(if (done) Glyph.Next else Glyph.Shuffle, size = 29.dp, color = p.onSolid, weight = 2.1f) }
            }
            Label("best ${Times.format(history.profile.best.takeIf { it.isFinite() })}", 15.sp, Modifier.align(Alignment.CenterEnd), weight = 600, color = p.accent)
        }
    }
}

/** The one key of the virtual cube, wherever it is. */
@Composable
private fun RoundKey(label: String, size: Dp, modifier: Modifier = Modifier, solid: Boolean = false, enabled: Boolean = true, onClick: () -> Unit, content: @Composable () -> Unit) =
    Box(modifier.size(size).press(label, enabled, cue = Cue.Release, down = Cue.Press, onClick = onClick).clip(RoundedCornerShape(size * .36f)).background(if (solid) palette.solid else palette.raise), Alignment.Center) { content() }

/** What the time takes at the top and the key at the bottom, with the phone's own bars. */
private val ABOVE = 196.dp; private val BELOW = 122.dp + Grid.nav
