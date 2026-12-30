package com.elakse.cube.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.core.Times
import com.elakse.cube.core.TitleStatus
import com.elakse.cube.core.Titles
import com.elakse.cube.data.History
import com.elakse.cube.design.Fmt
import com.elakse.cube.design.Grid
import com.elakse.cube.design.Label
import com.elakse.cube.design.TopShade
import com.elakse.cube.design.morph
import com.elakse.cube.design.palette
import com.elakse.cube.design.press
import com.elakse.cube.reward.RankArt
import com.elakse.cube.reward.RankLook
import com.elakse.cube.reward.RankStage
import com.elakse.cube.reward.part
import com.elakse.cube.ui.LocalState
import com.elakse.cube.ui.Page
import com.elakse.cube.ui.settings
import com.elakse.cube.ui.workspace
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs
import kotlin.math.ceil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The goal a category is measured against: chosen by the person, or the whole second just above their mean. */
fun goal(targets: Map<String, Float>, history: History): Double = targets[history.id]?.toDouble() ?: history.profile.let { if (it.valid == 0) 20.0 else ceil(history.values.takeLast(1000).filter { v -> v.isFinite() }.average()) }
/** One tap on the goal's stepper. */
fun step(goal: Double, up: Boolean): Double { val size = if (goal < 20 || (goal == 20.0 && !up)) .5 else if (goal < 60 || (goal == 60.0 && !up)) 1.0 else 5.0; return (if (up) goal + size else goal - size).coerceAtLeast(.5) }

/** What the open library says, ready at once when a screen of Insights has just asked for it. */
@Composable
fun figures(history: History): Figures? {
    val range = settings().range
    val f by produceState(Figures.ready(history, range), history, range) { value = withContext(Dispatchers.Default) { Figures.of(history, range) } }
    return f
}

/** The questions Insights answers, each on a screen of its own (InsightPage). To add one: here, its drawing in [Mini] and its screen there. */
enum class Topic { Rank, Progress, Consistency, Session, Activity, Turning }

/** The front of Insights: the rank, and a way into each question with its answer in small. */
@Composable
fun StatsScreen() {
    val state = LocalState.current; val history = workspace().active ?: return; val f = figures(history)
    val list = rememberLazyListState(); val head = with(LocalDensity.current) { 190.dp.roundToPx() }
    val under by remember { derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > head } }
    val inked = if (under) null else history.profile.status.let { RankLook.of(it.level, it.rusty) }.dark
    LaunchedEffect(inked) { state.darkTop = inked }
    DisposableEffect(Unit) { onDispose { state.darkTop = null } }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), list, contentPadding = PaddingValues(bottom = Grid.nav + 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())) {
            item { RankHeader(history.profile.status, Modifier.padding(bottom = 18.dp), next = f?.let { if (it.spoilt > 0 && history.profile.status.ready) "${many(it.spoilt, "DNF")} in the last 500" else null }) { state.open(Page.Insight(Topic.Rank)) } }
            if (f != null) items(Topic.entries.size - 1) { i -> val topic = Topic.entries[i + 1]; if (topic != Topic.Turning || history.kind.virtual) Door(topic, f, i) { state.open(Page.Insight(topic)) } }
        }
        TopShade(under)
    }
}

@Composable
private fun Door(topic: Topic, f: Figures, place: Int, onOpen: () -> Unit) {
    val here = arriving(ms = 700)
    Row(
        Modifier.fillMaxWidth().graphicsLayer { val k = part(here.value, place * .08f, place * .08f + .6f); alpha = k; translationY = (1 - k) * 22.dp.toPx() }.press(topic.name, onClick = onOpen).padding(horizontal = Grid.margin, vertical = 17.dp),
        Arrangement.spacedBy(18.dp), Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) { Label(topic.name, 22.sp, weight = 700, tight = true); Label(answer(topic, f), 15.sp, color = palette.muted) }
        Mini(topic, f, Modifier.weight(1.05f).height(56.dp).morph("insight-$topic"))
    }
}

private fun answer(topic: Topic, f: Figures): String = when (topic) {
    Topic.Rank -> ""
    Topic.Progress -> f.shift?.let { if (abs(it) < .005) "same as before" else "${Times.format(abs(it))} ${if (it < 0) "faster" else "slower"}" } ?: Times.format(f.mean)
    Topic.Consistency -> if (f.any) "${Times.format(f.low)} – ${Times.format(f.high)}" else "–"
    Topic.Session -> if (f.form.best < 0) "not enough yet" else "best at ${f.form.from}–${f.form.to}"
    Topic.Activity -> "${Fmt.count(f.month)} in 4 weeks"
    Topic.Turning -> f.turning?.let { String.format(java.util.Locale.US, "%.1f turns a second", it.speed) } ?: "no solves yet"
}

@Composable
private fun Mini(topic: Topic, f: Figures, modifier: Modifier) {
    val p = palette; val rise = rising(remember(f, topic) { when (topic) { Topic.Consistency -> shares(f.bins); Topic.Session -> heights(f.form); else -> FloatArray(0) } }); val along = arriving(f, 900)
    Canvas(modifier) {
        when (topic) {
            Topic.Rank -> {}
            Topic.Progress -> if (f.trend.at.size > 1) course(Course(f.trend, size, 4.dp.toPx(), 4.dp.toPx()), f.trend, along.value, p.accent)
            Topic.Consistency -> if (f.any) spread(rise, f.bins.size, shares(f.bins).max(), 0f, size.height) { i -> if (f.bins[i].from + f.bins.step > f.low && f.bins[i].from < f.high) p.accent else p.heat[1] }
            Topic.Session -> if (f.form.best >= 0) stretches(f.form, rise, p)
            Topic.Activity -> {
                val now = YearMonth.now(); val gap = 9.dp.toPx(); val z = minOf((size.width - gap * 2) / 21, size.height / 6); val left = size.width - (z * 21 + gap * 2); val today = LocalDate.now()
                for (m in 0..2) { val month = now.minusMonths(2L - m); val lead = month.atDay(1).dayOfWeek.value - 1
                    for (d in 1..month.lengthOfMonth()) { val day = month.atDay(d); if (day > today) break; val c = lead + d - 1; val k = part(along.value, (m * 7 + c % 7) / 21f * .5f, (m * 7 + c % 7) / 21f * .5f + .5f); bar(p.heat[f.shade(f.on(day))].copy(alpha = k), left + m * (z * 7 + gap) + c % 7 * z + .8f, c / 7 * z + .8f, z - 2.dp.toPx(), z - 2.dp.toPx()) } }
            }
            Topic.Turning -> { val h = 16.dp.toPx(); for ((a, b) in f.bursts) bar(p.accent, a * size.width * along.value, (size.height - h) / 2, maxOf(3.dp.toPx(), (b - a) * size.width * along.value), h) }
        }
    }
}

private val STAGE = 236.dp
private val NUDGE = 28.dp

/**
 * The rank beside its piece, edge to edge, with [top] for the phone's clock: where the last 500 stand and how far the next one is, or
 * [next] in its place. Before the first rank, a mould that takes one pellet of clay per solve.
 */
@Composable
fun RankHeader(status: TitleStatus, modifier: Modifier = Modifier.padding(bottom = 30.dp), top: Dp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding(), next: String? = null, onOpen: () -> Unit) {
    val look = RankLook.of(status.level, status.rusty)
    BoxWithConstraints(modifier.fillMaxWidth().height(top + STAGE).press("Rank", onClick = onOpen).clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))) {
        RankArt(status.level, Modifier.fillMaxSize(), status.rusty, status.count.coerceAtMost(Titles.WINDOW), top = top, shift = NUDGE)
        val room = maxWidth - RankStage.taken(STAGE, NUDGE) - Grid.margin - 14.dp; val now = if (status.current.isFinite()) status.current else status.best; val value = if (status.ready) Times.format(now) else "${status.count}"
        val aim = if (status.rusty) status.threshold!! + status.step!! to "to shine again" else Titles.LADDER.getOrNull(status.level)?.let { it to "to sub ${Titles.label(it)}" }
        Column(Modifier.align(Alignment.BottomStart).padding(start = Grid.margin, bottom = 28.dp).width(room), Arrangement.spacedBy(2.dp)) {
            if (status.threshold != null) Label("Sub ${Titles.label(status.threshold!!)}", 20.sp, weight = 800, color = look.accent, tight = true)
            Label(value, minOf(68f, room.value / (value.length.coerceAtLeast(3) * .56f)).sp, weight = 700, color = look.ink)
            if (!status.ready) Label("/ ${Titles.WINDOW}", 18.sp, weight = 600, color = look.sub)
            else (next ?: aim?.let { (at, words) -> "${Times.format((now - at).coerceAtLeast(.01))} $words" })?.let { Label(it, 16.sp, weight = 600, color = look.sub, lines = 2, height = 20.sp) }
        }
    }
}
