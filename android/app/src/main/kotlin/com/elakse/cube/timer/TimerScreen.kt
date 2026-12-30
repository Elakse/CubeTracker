package com.elakse.cube.timer

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.core.Effect
import com.elakse.cube.core.Kind
import com.elakse.cube.core.Penalty
import com.elakse.cube.core.Event
import com.elakse.cube.core.Puzzle
import com.elakse.cube.core.Solve
import com.elakse.cube.core.Times
import com.elakse.cube.cube.Fill
import com.elakse.cube.cube.Orbit
import com.elakse.cube.cube.ScrambleCube
import com.elakse.cube.cube.orbit
import com.elakse.cube.data.History
import com.elakse.cube.design.Glyph
import com.elakse.cube.design.Grid
import com.elakse.cube.design.Icon
import com.elakse.cube.design.IconKey
import com.elakse.cube.design.Label
import com.elakse.cube.design.PenaltyKeys
import com.elakse.cube.design.arrive
import com.elakse.cube.design.palette
import com.elakse.cube.design.press
import com.elakse.cube.feel.Cue
import com.elakse.cube.feel.LocalFeel
import com.elakse.cube.reward.Digits
import com.elakse.cube.reward.lent
import com.elakse.cube.ui.LocalApp
import com.elakse.cube.ui.LocalState
import com.elakse.cube.ui.Page
import com.elakse.cube.ui.settings
import com.elakse.cube.ui.workspace
import com.elakse.cube.video.CameraEye
import kotlin.math.abs
import kotlin.math.ceil
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun TimerScreen(model: TimerModel) {
    val state = LocalState.current; val space = workspace(); val history = space.active; val app = LocalApp.current
    val kind = history?.kind ?: Kind.Physical
    LaunchedEffect(history?.id) { if (model.last != null && model.last?.first != history?.id) model.clear(); if (history != null && kind != Kind.Phone) state.library = history.id }
    DisposableEffect(Unit) { onDispose { state.immersed = false; state.steady = false } }
    val view = LocalView.current
    DisposableEffect(view) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }
    if (history != null && kind == Kind.Phone) {
        // The way to the other tabs stays until the clock starts; the drags are the cube's all along.
        val running = model.virtual.running
        LaunchedEffect(running) { state.steady = true; state.immersed = running }
        Box(Modifier.fillMaxSize().arrive(rise = 0.dp)) { VirtualPane(model, history, { app.store.select(history.id) }) {
            val back = space.histories.firstOrNull { it.id == state.library } ?: space.histories.firstOrNull { it.kind == Kind.Physical }
            if (back != null) app.store.select(back.id) else state.categories = true
        } }
    } else Box(Modifier.fillMaxSize().arrive(rise = 0.dp)) { HandTimer(model, history, kind) }
}

/** The timer for a real cube: the scramble, the cube it makes, the time in the very middle and how it is going. Everything above the navigation starts it. */
@Composable
private fun HandTimer(model: TimerModel, history: History?, kind: Kind) {
    val app = LocalApp.current; val state = LocalState.current; val settings = settings()
    val event = history?.event ?: Event(Puzzle.Three)
    // Its own for each event, so one cube never shows a frame of another's.
    val scramble by key(event) { app.scrambles.current(event).collectAsState() }
    val engine = model.engine
    val focused = engine.focused
    val manual = settings.manual && kind == Kind.Physical
    val solve = model.solve()
    LaunchedEffect(focused) { state.steady = false; state.immersed = focused }
    BackHandler(engine.busy) { engine.cancel() }

    val around by animateFloatAsState(if (focused) 0f else if (engine.phase == Phase.Holding) .28f else 1f, tween(if (focused) 160 else 280), label = "around")
    val rise by animateFloatAsState(if (focused) 1f else 0f, spring(.85f, 260f), label = "rise")
    var written by remember { mutableStateOf(Rect.Zero) }; var shown by remember { mutableStateOf(Rect.Zero) }
    val orbit = remember { Orbit() }; val scope = rememberCoroutineScope(); val feel = LocalFeel.current; var coast by remember { mutableStateOf<Job?>(null) }
    fun flip() { feel.play(Cue.Select); app.prefs.update { it.copy(net = !it.net) } }
    val cube = Handle({ shown }, ::flip, { d -> coast?.cancel(); if (!settings.net) Orbit.perPixel(shown.width).let { k -> if (orbit.drag(d.x * k, d.y * k)) feel.play(Cue.Limit) } }) { _, v -> if (!settings.net) coast = scope.launch { orbit.coast(v.x * Orbit.perPixel(shown.width)) } }

    // Another scramble with a tap on the one shown, or a sideways swipe over it.
    val far = with(LocalDensity.current) { SWIPE.toPx() }
    val other = Handle({ written }, model::skip) { gone, _ -> if (abs(gone.x) > far && abs(gone.x) > abs(gone.y)) model.skip() }

    val slide = Slide({ d -> state.tabs.dispatchRawDelta(-d) }) { v -> scope.launch { state.tabs.animateScrollToPage(if (v < -900f || (v < 300f && state.tabs.let { it.currentPage + it.currentPageOffsetFraction } > .4f)) 1 else 0) } }

    BoxWithConstraints(Modifier.fillMaxSize().timerTouch(engine, !manual && kind == Kind.Physical, listOf(other, cube), slide)) {
        val tall = maxHeight; val digits = with(LocalDensity.current) { (BIG.sp.toDp()) * CAP }
        Flood(engine.phase, engine.touch)
        engine.moment.let { TimerMotion(settings.timerStyle, it?.first, it?.second ?: 0, flooded = engine.phase == Phase.Ready) }
        Column(if (manual) Modifier.fillMaxSize().statusBarsPadding() else Modifier.fillMaxWidth().height((tall - digits) / 2).statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.graphicsLayer { alpha = around; translationY = -24.dp.toPx() * rise }) {
                Box(Modifier.fillMaxWidth().height(56.dp).padding(start = 12.dp, end = 12.dp)) {
                    Row(Modifier.align(Alignment.CenterStart).height(48.dp).press("Library") { if (!focused) state.categories = true }.padding(horizontal = 12.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                        if (kind.virtual) Icon(kind.glyph, size = 21.dp, color = palette.muted)
                        Label(history?.name.orEmpty(), 21.sp, weight = 700, tight = true); Icon(Glyph.Down, size = 18.dp, color = palette.muted, weight = 2.3f)
                    }
                    if (settings.video && kind == Kind.Physical) CameraEye(model.camera, Modifier.align(Alignment.Center).size(48.dp).press("Camera") { state.open(Page.VideoSetup) })
                    IconKey(Glyph.Gear, "Settings", Modifier.align(Alignment.CenterEnd)) { if (!focused) state.open(Page.Settings) }
                }
                if (kind == Kind.Physical) ScrambleText(scramble, Modifier.padding(horizontal = 16.dp).onGloballyPositioned { written = it.boundsInRoot() }.semantics { onClick("New scramble") { model.skip(); true } }, onClick = if (manual) model::skip else null)
            }
            if (kind == Kind.Physical) {
                Making(model, scramble, event.puzzle.size, orbit, Modifier.onGloballyPositioned { shown = it.boundsInRoot() }.semantics { onClick("Flat net") { flip(); true } }.then(if (manual) Modifier.orbit(orbit) { _, _ -> flip() } else Modifier), Modifier.weight(1f).fillMaxWidth().graphicsLayer { alpha = around; val s = 1f - .12f * rise; scaleX = s; scaleY = s })
                if (manual) {
                    Box(Modifier.fillMaxWidth().height(92.dp), Alignment.Center) { Face(model, true) }
                    Keypad(model, Modifier.fillMaxWidth().height(minOf(tall * .36f, 312.dp)).padding(horizontal = 12.dp))
                    Spacer(Modifier.navigationBarsPadding().height(Grid.nav))
                }
            }
        }
        if (kind == Kind.Computer) ComputerPane(Modifier.align(Alignment.Center))
        else if (!manual) Box(Modifier.align(Alignment.Center).fillMaxWidth().graphicsLayer { val s = 1f + .1f * rise; scaleX = s; scaleY = s }, Alignment.Center) { Face(model, false) }
        if (!manual) Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().graphicsLayer { alpha = around }.navigationBarsPadding().padding(bottom = Grid.nav + 20.dp)) {
            if (kind == Kind.Physical) Judge(model, solve, Modifier.fillMaxWidth().height(Grid.bar).padding(horizontal = 20.dp))
            Averages(history, Modifier.padding(horizontal = 16.dp).padding(top = 26.dp))
        }
    }
}

/** The cube the scramble makes, to look around by dragging and to flatten with a tap: just as far from the scramble as from the time. A dry remark takes its place for a moment. */
@Composable
private fun Making(model: TimerModel, scramble: String, size: Int, orbit: Orbit, touch: Modifier, modifier: Modifier) = BoxWithConstraints(modifier, Alignment.Center) {
    val settings = settings()
    val remark = model.pending?.line ?: model.reward?.takeIf { it.effect == Effect.Thud || it.effect == Effect.Accident }?.line.orEmpty()
    val aside by animateFloatAsState(if (remark.isNotEmpty()) 1f else 0f, tween(260), label = "remark")
    val side = minOf(Fill.side(150.dp), maxHeight)
    // The last line of the scramble has some air of its own below the letters.
    val lift = (LINE - CAP) / 2 * 11
    ScrambleCube(scramble, size, settings.cube, settings.net, settings.scrambleAnimation, orbit, Modifier.offset(y = (if (settings.net) 0.dp else -side * Fill.SINK) - lift.dp).size(if (settings.net) side * 1.22f else side, side).then(touch).graphicsLayer { alpha = 1f - .9f * aside })
    // It is still read while it goes.
    var said by remember { mutableStateOf(remark) }; if (remark.isNotEmpty()) said = remark
    if (aside > 0f) Label(said, 27.sp, Modifier.padding(horizontal = 36.dp).graphicsLayer { alpha = aside; translationY = (1f - aside) * 14.dp.toPx() }, weight = 700, color = palette.trend, align = TextAlign.Center, lines = 4, height = 34.sp)
}

/** What can be done with the time that has just been made. Its place stays when there is none. */
@Composable
private fun Judge(model: TimerModel, solve: Solve?, modifier: Modifier) = Box(modifier) {
    val state = LocalState.current
    AnimatedContent(if (model.pending != null) 2 else if (solve != null && model.engine.phase == Phase.Stopped) 1 else 0, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(90)) }, label = "judge") { which ->
        when (which) {
            1 -> Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
                PenaltyKeys(solve?.penalty ?: Penalty.None, model::judge)
                Box(Modifier.weight(1f).height(Grid.bar).press("Delete") { model.drop()?.let { state.undo.action = it } }, Alignment.Center) { Icon(Glyph.Trash, color = palette.muted) }
            }
            2 -> Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally)) {
                IconKey(Glyph.Trash, "Discard", box = Grid.bar, onClick = model::discard); IconKey(Glyph.Check, "Keep", color = palette.accent, box = Grid.bar, onClick = model::keep)
            }
            else -> Spacer(Modifier.fillMaxWidth().height(Grid.bar))
        }
    }
}

/** The size of the time, and the part of it that a figure is tall. */
private const val BIG = 100; private const val CAP = .727f

/** Made on the computer and only looked at here: its times, figures and replays are all in place. */
@Composable
private fun ComputerPane(modifier: Modifier) = Column(modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
    Icon(Kind.Computer.glyph, size = 60.dp, color = palette.faint, weight = 1.2f); Label("Solved on the computer", 17.sp, color = palette.muted)
}

/** The one big figure. */
@Composable
private fun Face(model: TimerModel, manual: Boolean) {
    val engine = model.engine; val settings = settings(); val p = palette
    val colour by animateColorAsState(if (engine.phase == Phase.Ready) p.onFlood else if (engine.phase == Phase.Holding) p.ink else if (manual && model.typed.isEmpty() && model.last == null) p.faint else p.ink, tween(120), label = "face")
    val pending = model.pending; val solve = model.solve()
    val text = when {
        manual && model.typed.isNotEmpty() -> Times.format(Times.typed(model.typed)) + if (model.typedPenalty == Penalty.Plus2) "+" else ""
        manual && model.typedPenalty == Penalty.Dnf -> "DNF"
        engine.phase == Phase.Running && settings.hideTime -> "···"
        engine.phase == Phase.Running -> Times.running(ticking { it - engine.startedAt })
        engine.phase == Phase.Inspecting -> { val left = 15 - ticking { it - engine.inspectingSince } / 1000.0; if (left > 0) ceil(left).toInt().toString() else if (left > -2) "+2" else "DNF" }
        engine.phase == Phase.Holding || engine.phase == Phase.Ready -> "0.00"
        pending != null -> Times.format(pending.rawMs / 1000.0)
        solve != null -> Times.format(solve.value) + if (solve.penalty == Penalty.Plus2) "+" else ""
        else -> "0.00"
    }
    BigTime(text, colour, if (manual) 84 else BIG, digits = model.digits)
}

/** The largest size that lets a time fit on one line. With [digits] it is lent to the effects. */
@Composable
fun BigTime(text: String, color: androidx.compose.ui.graphics.Color, most: Int, modifier: Modifier = Modifier, digits: Digits? = null) = BoxWithConstraints(modifier.fillMaxWidth(), Alignment.Center) {
    val size = minOf(most.toFloat(), (maxWidth.value - 32) / (text.length.coerceAtLeast(4) * .545f))
    if (digits != null) { SideEffect { digits.text = text; digits.size = size }; DisposableEffect(digits) { onDispose { digits.place = null } } }
    Label(text, size.sp, Modifier.lent(digits), weight = 500, color = color, align = TextAlign.Center, tight = true)
}

/** A clock that asks for a new frame only while it is on screen. */
@Composable
internal fun ticking(read: (Long) -> Long): Long {
    var now by remember { mutableLongStateOf(android.os.SystemClock.uptimeMillis()) }
    LaunchedEffect(Unit) { while (true) withFrameMillis { now = android.os.SystemClock.uptimeMillis() } }
    return read(now).coerceAtLeast(0)
}
