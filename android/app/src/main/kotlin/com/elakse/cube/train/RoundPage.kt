package com.elakse.cube.train

import com.elakse.cube.design.arrive
import com.elakse.cube.design.Swap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.core.Alg
import com.elakse.cube.core.LibraryFile
import com.elakse.cube.core.Penalty
import com.elakse.cube.core.Times
import com.elakse.cube.core.Trainer
import com.elakse.cube.design.Glyph
import com.elakse.cube.design.Grid
import com.elakse.cube.design.Icon
import com.elakse.cube.design.Label
import com.elakse.cube.design.MainKey
import com.elakse.cube.design.TopRow
import com.elakse.cube.design.palette
import com.elakse.cube.feel.LocalFeel
import com.elakse.cube.timer.BigTime
import com.elakse.cube.timer.Flood
import com.elakse.cube.timer.Phase
import com.elakse.cube.timer.ScrambleText
import com.elakse.cube.timer.TimedFeel
import com.elakse.cube.timer.TimerEngine
import com.elakse.cube.timer.timerTouch
import com.elakse.cube.ui.LocalApp
import com.elakse.cube.ui.LocalState
import com.elakse.cube.ui.settings
import com.elakse.cube.ui.workspace

private class Attempt(val case: String, val name: String, val seconds: Double)

/** A round of drills. The case is not named until it is solved: recognising it is half the exercise. */
@Composable
fun RoundPage(setId: String, ids: List<String>) {
    val app = LocalApp.current; val state = LocalState.current; val settings = settings(); val p = palette
    val set = workspace().sets.firstOrNull { it.id == setId }
    if (set == null) { LaunchedEffect(Unit) { state.back() }; return }
    var serial by remember { mutableStateOf(0) }
    val queue = remember(serial) { Trainer.round(ids.filter { id -> set.cases.any { it.id == id } }, if (settings.roundEvery && ids.size > 1) Trainer.Mode.Every else Trainer.Mode.Random, settings.reps) }
    val done = remember(serial) { mutableStateListOf<Attempt>() }
    // One of the case's own algorithms makes the scramble, so it comes up from different angles.
    val scramble = remember(serial, done.size) { queue.getOrNull(done.size)?.let { id -> set.cases.firstOrNull { it.id == id }?.let { c -> Alg.training(c.algs.random().moves) } }.orEmpty() }
    val scope = rememberCoroutineScope(); val view = LocalView.current; val feel = LocalFeel.current
    val engine = remember(serial) {
        TimerEngine(scope, { TimerEngine.Rules(false, app.prefs.value.tapToStart) }, object : TimedFeel(feel) {
            override fun mayStart() = done.size < queue.size
            override fun finished(rawMs: Int, penalty: Penalty) {
                super.finished(rawMs, penalty)
                val case = app.store.state.value.sets.firstOrNull { it.id == setId }?.cases?.firstOrNull { it.id == queue[done.size] } ?: return
                app.store.updateCase(setId, case.id) { it.copy(stats = it.stats.plus(rawMs / 1000.0, LibraryFile.date(System.currentTimeMillis()))) }
                done += Attempt(case.id, case.name, rawMs / 1000.0)
            }
        })
    }
    BackHandler(engine.busy) { engine.cancel() }
    DisposableEffect(view) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }
    val over = done.size >= queue.size && queue.isNotEmpty()
    val focused = engine.phase == Phase.Ready || engine.phase == Phase.Running
    val around by animateFloatAsState(if (focused) 0f else if (engine.phase == Phase.Holding) .28f else 1f, tween(200), label = "around")
    val grow by animateFloatAsState(if (focused) 1.12f else 1f, spring(.85f, 260f), label = "grow")

    Box(Modifier.fillMaxSize().timerTouch(engine, !over)) {
        Flood(engine.phase, engine.touch)
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Column(Modifier.graphicsLayer { alpha = around }) {
                TopRow(if (over) set.name else "${done.size + 1} / ${queue.size}", state::back, Glyph.Close)
                val part by animateFloatAsState(done.size / queue.size.coerceAtLeast(1).toFloat(), label = "progress")
                Box(Modifier.fillMaxWidth().padding(horizontal = Grid.margin).height(4.dp).clip(CircleShape).background(p.raise)) { Box(Modifier.fillMaxWidth(part).height(4.dp).clip(CircleShape).background(p.accent)) }
            }
            Swap(over, Modifier.weight(1f)) { ended -> if (ended) Results(done, Modifier.fillMaxSize()) { serial++ }
            else Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(.9f).fillMaxWidth().padding(horizontal = 16.dp).graphicsLayer { alpha = around }, Alignment.Center) { ScrambleText(scramble) }
                val last = done.lastOrNull()
                Box(Modifier.fillMaxWidth().height(116.dp).graphicsLayer { scaleX = grow; scaleY = grow }, Alignment.Center) {
                    BigTime(if (engine.phase == Phase.Running) "···" else if (engine.phase == Phase.Stopped && last != null) Times.format(last.seconds) else "0.00", if (engine.phase == Phase.Ready) p.onFlood else p.ink, 104)
                }
                Box(Modifier.weight(1f).fillMaxWidth().graphicsLayer { alpha = around }, Alignment.TopCenter) { Swap(last?.name to done.size, at = Alignment.TopCenter) { (name, _) -> if (name != null) Label(name, 30.sp, Modifier.padding(top = 10.dp), weight = 700, color = p.accent) } }
            } }
        }
    }
}

@Composable
private fun Results(done: List<Attempt>, modifier: Modifier, onAgain: () -> Unit) = Column(modifier.fillMaxWidth()) {
    if (done.isEmpty()) return@Column   // on its way out, with another round already begun
    val p = palette; val best = done.minOf { it.seconds }; val slow = done.maxOf { it.seconds }
    Row(Modifier.fillMaxWidth().padding(horizontal = Grid.margin).padding(top = 34.dp, bottom = 20.dp), Arrangement.SpaceBetween, Alignment.Bottom) {
        Column { Label(Times.format(done.map { it.seconds }.average()), 64.sp, weight = 600, height = 66.sp); Label("mean", 14.sp, color = p.muted) }
        Column(horizontalAlignment = Alignment.End) { Label(Times.format(best), 30.sp, weight = 600, color = p.accent); Label("best", 14.sp, color = p.muted) }
    }
    LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = Grid.margin)) {
        itemsIndexed(done) { i, a ->
            Row(Modifier.arrive(i + 2).fillMaxWidth().height(48.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                Label(a.name, 18.sp, Modifier.weight(.7f), weight = 600); Box(Modifier.weight(1.5f)) { Box(Modifier.fillMaxWidth((a.seconds / slow).toFloat().coerceIn(.02f, 1f)).height(8.dp).clip(CircleShape).background(if (a.seconds == best) p.accent else p.faint)) }
                Label(Times.format(a.seconds), 18.sp, mono = true, color = if (a.seconds == best) p.accent else p.ink)
            }
        }
    }
    MainKey("Again", onAgain, Modifier.fillMaxWidth().padding(20.dp)) { ink -> Icon(Glyph.Reset, color = ink) }
}
