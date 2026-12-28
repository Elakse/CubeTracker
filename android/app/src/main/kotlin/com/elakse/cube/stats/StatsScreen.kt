package com.elakse.cube.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalDensity
import com.elakse.cube.design.TopShade
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.core.Times
import com.elakse.cube.core.TitleStatus
import com.elakse.cube.core.Titles
import com.elakse.cube.data.History
import com.elakse.cube.design.Fmt
import com.elakse.cube.design.Gap
import com.elakse.cube.design.Glyph
import com.elakse.cube.design.Grid
import com.elakse.cube.design.Icon
import com.elakse.cube.design.IconKey
import com.elakse.cube.design.Label
import com.elakse.cube.design.TextSegments
import com.elakse.cube.design.ThumbBar
import com.elakse.cube.design.barSpace
import com.elakse.cube.design.palette
import com.elakse.cube.design.press
import com.elakse.cube.reward.RankArt
import com.elakse.cube.reward.RankLook
import com.elakse.cube.reward.RankStage
import com.elakse.cube.ui.LocalApp
import com.elakse.cube.ui.LocalState
import com.elakse.cube.ui.Page
import com.elakse.cube.ui.settings
import com.elakse.cube.ui.workspace
import kotlin.math.ceil
import kotlin.math.floor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val RANGES = listOf(50 to "50", 500 to "500", 1000 to "1k", 10000 to "10k", 0 to "∞")

/** The goal a category is measured against: chosen by the person, or the whole second just above their mean. */
fun goal(targets: Map<String, Float>, history: History): Double = targets[history.id]?.toDouble() ?: history.profile.let { if (it.valid == 0) 20.0 else ceil(history.values.takeLast(1000).filter { v -> v.isFinite() }.average()) }
/** One tap on the goal's stepper. */
fun step(goal: Double, up: Boolean): Double { val size = if (goal < 20 || (goal == 20.0 && !up)) .5 else if (goal < 60 || (goal == 60.0 && !up)) 1.0 else 5.0; return (if (up) goal + size else goal - size).coerceAtLeast(.5) }

@Composable
fun StatsScreen() {
    val app = LocalApp.current; val state = LocalState.current; val settings = settings()
    val history = workspace().active ?: return
    val figures by produceState<Figures?>(null, history, settings.range) { value = withContext(Dispatchers.Default) { Figures(history, settings.range) } }
    val p = palette; val list = rememberLazyListState(); val head = with(LocalDensity.current) { 190.dp.roundToPx() }
    val under by remember { derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > head } }
    val inked = if (under) null else history.profile.status.let { RankLook.of(it.level, it.rusty) }.dark
    LaunchedEffect(inked) { state.darkTop = inked }
    DisposableEffect(Unit) { onDispose { state.darkTop = null } }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), list, contentPadding = PaddingValues(bottom = barSpace + 20.dp)) {
            item { RankHeader(history.profile.status) { state.open(Page.Ranks) } }
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = Grid.margin), Arrangement.SpaceBetween) {
                    Total(Times.format(history.profile.best.takeIf { it.isFinite() }), "best", p.accent); Total(Times.format(history.profile.averages[5]?.takeIf { it.isFinite() }), "ao5", p.accent); Total(Fmt.count(history.size), "solves", p.ink)
                }
            }
            val f = figures
            if (f != null && f.values.size >= 2) {
                item { Trend(f, settings.trend) { w -> app.prefs.update { it.copy(trend = w) } } }
                item {
                    val target = goal(settings.targets, history)
                    val c = remember(f, target) { f.consistency(target) }
                    fun move(up: Boolean) = app.prefs.update { it.copy(targets = it.targets + (history.id to step(target, up).toFloat())) }
                    Gap(48.dp)
                    Row(Modifier.fillMaxWidth().padding(start = Grid.margin, end = 12.dp), Arrangement.SpaceBetween, Alignment.Bottom) {
                        Row(verticalAlignment = Alignment.Bottom) { Label("${Math.round(c.share * 100)}", 72.sp, weight = 600, height = 72.sp); Label("%", 30.sp, Modifier.padding(start = 3.dp, bottom = 7.dp), weight = 600, color = p.muted) }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconKey(Glyph.Minus, "Lower goal", size = 22.dp) { move(false) }; Label("< ${Titles.label(target)}", 22.sp, weight = 600); IconKey(Glyph.Plus, "Raise goal", size = 22.dp) { move(true) }
                        }
                    }
                    ShareChart(c.line, Modifier.fillMaxWidth().height(130.dp).padding(top = 14.dp))
                }
                item { var picked by remember(f) { mutableStateOf<Int?>(null) }; Bars(f.bins, history.profile.best, picked, { picked = it }, Modifier.padding(horizontal = Grid.margin).padding(top = 48.dp)) }
                item {
                    Column(Modifier.padding(horizontal = Grid.margin).padding(top = 48.dp)) {
                        f.records.forEachIndexed { i, r ->
                            Row(Modifier.fillMaxWidth().height(if (i == 0) 64.dp else 44.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                                Label(Times.format(r.value), if (i == 0) 40.sp else 20.sp, weight = 600, color = if (i == 0) p.accent else p.ink, tight = true)
                                Box(Modifier.weight(1f).height(2.dp).clip(CircleShape).background(p.line)); Label(Fmt.date(r.date), 14.sp, color = p.muted)
                            }
                        }
                    }
                }
                item { Weekdays(f.weekdays, Modifier.padding(horizontal = Grid.margin).padding(top = 48.dp)) }
                item { Heat(f, Modifier.padding(horizontal = Grid.margin).padding(top = 44.dp)) }
            }
        }
        TopShade(under)
        ThumbBar { TextSegments(RANGES.map { it.second }, RANGES.indexOfFirst { it.first == settings.range }, { i -> app.prefs.update { it.copy(range = RANGES[i].first) } }, Modifier.weight(1f)) }
    }
}

@Composable
private fun Total(value: String, name: String, color: Color) = Column(verticalArrangement = Arrangement.spacedBy(1.dp)) { Label(value, 28.sp, weight = 600, color = color, tight = true); Label(name, 13.sp, color = palette.muted) }

@Composable
private fun Trend(f: Figures, window: Int, onWindow: (Int) -> Unit) {
    val p = palette; var cursor by remember(f, window) { mutableStateOf<Int?>(null) }
    val line = f.lines.getValue(window); val value = cursor?.let { line.value.getOrNull(it) }
    Gap(Grid.section)
    Row(Modifier.fillMaxWidth().padding(start = Grid.margin, end = 14.dp), Arrangement.SpaceBetween, Alignment.Bottom) {
        Column { Label(Times.format(value ?: f.mean), 52.sp, weight = 600, height = 56.sp); Label(if (value != null) "ao$window" else "mean", 14.sp, color = p.muted) }
        Row { for (w in Figures.WINDOWS) Box(Modifier.height(44.dp).press("Average of $w") { onWindow(w) }.padding(horizontal = 10.dp), Alignment.Center) { Label("ao$w", 15.sp, weight = 600, color = if (w == window) p.accent else p.muted) } }
    }
    TrendChart(f, window, cursor, { cursor = it }, Modifier.fillMaxWidth().padding(top = 10.dp).height(210.dp))
}

private val STAGE = 212.dp
private val NUDGE = 28.dp

/** The rank and what earned it, beside its piece, edge to edge. Before the first title, a mould that takes one pellet of clay per solve. */
@Composable
fun RankHeader(status: TitleStatus, onOpen: () -> Unit) {
    val look = RankLook.of(status.level, status.rusty); val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    BoxWithConstraints(Modifier.fillMaxWidth().padding(bottom = 30.dp).height(top + STAGE).press("Ranks", onClick = onOpen).clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))) {
        RankArt(status.level, Modifier.fillMaxSize(), status.rusty, status.count.coerceAtMost(Titles.WINDOW), top = top, shift = NUDGE)
        val room = maxWidth - RankStage.taken(STAGE, NUDGE) - Grid.margin - 14.dp; val value = if (status.ready) Times.format(status.best) else "${status.count}"
        Column(Modifier.align(Alignment.BottomStart).padding(start = Grid.margin, bottom = 28.dp).width(room), Arrangement.spacedBy(2.dp)) {
            if (status.threshold != null) Label("Sub ${Titles.label(status.threshold!!)}", 20.sp, weight = 800, color = look.accent, tight = true)
            Label(value, minOf(68f, room.value / (value.length.coerceAtLeast(3) * .56f)).sp, weight = 700, color = look.ink)
            if (!status.ready) Label("/ ${Titles.WINDOW}", 18.sp, weight = 600, color = look.sub)
            else if (status.current > status.best + .005) Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                if (status.rusty) Icon(Glyph.TrendDown, size = 17.dp, color = look.sub, weight = 2.3f); Label("${Times.format(status.current)} now", 16.sp, weight = 600, color = look.sub)
            }
        }
    }
}
