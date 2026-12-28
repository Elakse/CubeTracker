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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.core.Effect
import com.elakse.cube.core.Kind
import com.elakse.cube.core.Puzzle
import com.elakse.cube.core.Penalty
import com.elakse.cube.core.Times
import com.elakse.cube.cube.ScrambleCube
import com.elakse.cube.design.Glyph
import com.elakse.cube.design.Grid
import com.elakse.cube.design.Icon
import com.elakse.cube.design.IconKey
import com.elakse.cube.design.Label
import com.elakse.cube.design.PenaltyKeys
import com.elakse.cube.design.palette
import com.elakse.cube.design.press
import com.elakse.cube.ui.LocalApp
import com.elakse.cube.ui.LocalState
import com.elakse.cube.ui.Page
import com.elakse.cube.ui.settings
import com.elakse.cube.ui.workspace
import com.elakse.cube.video.CameraEye
import kotlin.math.ceil

/** Feeds raw touches to the engine. While it runs, any touch anywhere stops it. */
fun Modifier.timerTouch(engine: TimerEngine, enabled: Boolean = true) = if (!enabled) this else pointerInput(engine) {
    awaitPointerEventScope {
        var held: PointerId? = null
        while (true) {
            val first = awaitPointerEvent(PointerEventPass.Initial)
            val owned = engine.busy
            val event = if (owned) first else awaitPointerEvent(PointerEventPass.Main)
            for (c in event.changes) {
                if (c.changedToDown() && !c.isConsumed && held == null) { held = c.id; engine.down(c.position, c.uptimeMillis); c.consume() }
                else if (c.id == held && !c.pressed) { held = null; engine.up(c.uptimeMillis); c.consume() }
                else if (owned || c.id == held) c.consume()
            }
            if (event.changes.none { it.pressed }) held = null
        }
    }
}

@Composable
fun TimerScreen(model: TimerModel) {
    val app = LocalApp.current; val state = LocalState.current
    val settings = settings(); val history = workspace().active
    val kind = history?.kind ?: Kind.Physical
    val scramble by app.scrambles.current(history?.puzzle ?: Puzzle.Three).collectAsState()
    val engine = model.engine
    val focused = engine.focused
    val manual = settings.manual && kind == Kind.Physical
    val alone = focused || (kind == Kind.Phone && model.virtual.running)
    val solve = model.solve()
    LaunchedEffect(alone) { state.immersed = alone }
    DisposableEffect(Unit) { onDispose { state.immersed = false } }
    LaunchedEffect(history?.id) { if (model.last != null && model.last?.first != history?.id) model.clear() }
    BackHandler(engine.busy) { engine.cancel() }
    val view = LocalView.current
    DisposableEffect(view) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }

    val around by animateFloatAsState(if (focused) 0f else if (engine.phase == Phase.Holding) .28f else 1f, tween(if (focused) 160 else 280), label = "around")
    val aloft by animateFloatAsState(if (alone) 0f else 1f, tween(200), label = "aloft")
    val rise by animateFloatAsState(if (focused) 1f else 0f, spring(.85f, 260f), label = "rise")

    BoxWithConstraints(Modifier.fillMaxSize().timerTouch(engine, !manual && kind == Kind.Physical)) {
        val tall = maxHeight
        Flood(engine.phase, engine.touch)
        Column(Modifier.fillMaxSize().statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.graphicsLayer { alpha = around * aloft; translationY = -24.dp.toPx() * rise }) {
                Box(Modifier.fillMaxWidth().height(56.dp).padding(start = 12.dp, end = 12.dp)) {
                    Row(Modifier.align(Alignment.CenterStart).height(48.dp).press("Library") { if (!alone) state.categories = true }.padding(horizontal = 12.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                        if (kind.virtual) Icon(kind.glyph, size = 21.dp, color = palette.muted)
                        Label(history?.name.orEmpty(), 21.sp, weight = 700, tight = true); Icon(Glyph.Down, size = 18.dp, color = palette.muted, weight = 2.3f)
                    }
                    if (settings.video && kind == Kind.Physical) CameraEye(model.camera, Modifier.align(Alignment.Center).size(48.dp).press("Camera") { state.open(Page.VideoSetup) })
                    IconKey(Glyph.Gear, "Settings", Modifier.align(Alignment.CenterEnd)) { if (!alone) state.open(Page.Settings) }
                }
                if (kind == Kind.Physical) ScrambleText(scramble, Modifier.padding(horizontal = 16.dp).padding(top = 4.dp)) { model.reward = null; history?.let { app.scrambles.next(it.puzzle) } }
            }
            when (kind) {
                Kind.Phone -> { VirtualPane(model, history!!); Spacer(Modifier.height(12.dp + SHEET_PEEK)) }
                Kind.Computer -> { ComputerPane(); Spacer(Modifier.height(SHEET_PEEK)) }
                Kind.Physical -> {
                    // A dry remark takes the cube's place for a moment.
                    val remark = model.pending?.line ?: model.reward?.takeIf { it.effect == Effect.Thud || it.effect == Effect.Accident }?.line.orEmpty()
                    val aside by animateFloatAsState(if (remark.isNotEmpty()) 1f else 0f, tween(260), label = "remark")
                    Box((if (manual) Modifier.weight(1f) else Modifier.height((tall * .27f).coerceIn(150.dp, 250.dp))).fillMaxWidth().graphicsLayer { alpha = around; val s = 1f - .12f * rise; scaleX = s; scaleY = s }, Alignment.Center) {
                        ScrambleCube(scramble, settings.cube, settings.net, settings.scrambleAnimation, Modifier.graphicsLayer { alpha = 1f - .9f * aside }.heightIn(max = 250.dp).fillMaxHeight().aspectRatio(if (settings.net) 1.22f else 1.06f, matchHeightConstraintsFirst = true).padding(vertical = if (settings.net) 10.dp else 0.dp)) { app.prefs.update { it.copy(net = !it.net) } }
                        if (remark.isNotEmpty()) Label(remark, 27.sp, Modifier.padding(horizontal = 36.dp).graphicsLayer { alpha = aside; translationY = (1f - aside) * 14.dp.toPx() }, weight = 700, color = palette.trend, align = TextAlign.Center, lines = 4, height = 34.sp)
                    }
                    Box(Modifier.fillMaxWidth().height(if (manual) 92.dp else 124.dp).graphicsLayer { translationY = -tall.toPx() * .06f * rise; val s = 1f + .1f * rise; scaleX = s; scaleY = s }, Alignment.Center) { Face(model, manual) }
                    if (manual) Keypad(model, Modifier.fillMaxWidth().height(minOf(tall * .36f, 312.dp)).padding(horizontal = 12.dp))
                    else {
                        Spacer(Modifier.weight(1f))
                        Box(Modifier.fillMaxWidth().height(Grid.bar).padding(horizontal = 20.dp).graphicsLayer { alpha = around }) {
                            val pending = model.pending
                            AnimatedContent(if (pending != null) 2 else if (solve != null && engine.phase == Phase.Stopped) 1 else 0, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(90)) }, label = "judge") { kind ->
                                when (kind) {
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
                        Spacer(Modifier.height(14.dp + SHEET_PEEK))
                    }
                }
            }
            Spacer(Modifier.navigationBarsPadding().height(Grid.nav))
        }
        if (!manual) TimesSheet(history, alone || engine.phase == Phase.Holding) { solveId -> history?.let { state.open(Page.SolveDetail(it.id, solveId)) } }
    }
}

/** Made on the computer and only looked at here: its times, figures and replays are all in place. */
@Composable
private fun ColumnScope.ComputerPane() = Column(Modifier.weight(1f).fillMaxWidth(), Arrangement.spacedBy(14.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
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
        engine.phase == Phase.Running -> Times.format(ticking { it - engine.startedAt } / 1000.0, 1)
        engine.phase == Phase.Inspecting -> { val left = 15 - ticking { it - engine.inspectingSince } / 1000.0; if (left > 0) ceil(left).toInt().toString() else if (left > -2) "+2" else "DNF" }
        engine.phase == Phase.Holding || engine.phase == Phase.Ready -> "0.00"
        pending != null -> Times.format(pending.rawMs / 1000.0)
        solve != null -> Times.format(solve.value) + if (solve.penalty == Penalty.Plus2) "+" else ""
        else -> "0.00"
    }
    BigTime(text, colour, if (manual) 84 else 112)
}

/** The largest size that lets a time fit on one line. */
@Composable
fun BigTime(text: String, color: androidx.compose.ui.graphics.Color, most: Int, modifier: Modifier = Modifier) = BoxWithConstraints(modifier.fillMaxWidth(), Alignment.Center) {
    val size = minOf(most.toFloat(), (maxWidth.value - 32) / (text.length.coerceAtLeast(4) * .545f))
    Label(text, size.sp, weight = 500, color = color, align = TextAlign.Center, tight = true)
}

/** A clock that asks for a new frame only while it is on screen. */
@Composable
internal fun ticking(read: (Long) -> Long): Long {
    var now by remember { mutableLongStateOf(android.os.SystemClock.uptimeMillis()) }
    LaunchedEffect(Unit) { while (true) withFrameMillis { now = android.os.SystemClock.uptimeMillis() } }
    return read(now).coerceAtLeast(0)
}
