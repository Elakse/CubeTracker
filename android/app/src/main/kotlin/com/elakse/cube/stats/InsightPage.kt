package com.elakse.cube.stats

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.core.Insight
import com.elakse.cube.core.Times
import com.elakse.cube.core.Titles
import com.elakse.cube.data.History
import com.elakse.cube.design.Fmt
import com.elakse.cube.design.Gap
import com.elakse.cube.design.Glyph
import com.elakse.cube.design.Grid
import com.elakse.cube.design.IconKey
import com.elakse.cube.design.Label
import com.elakse.cube.design.TextSegments
import com.elakse.cube.design.ThumbBar
import com.elakse.cube.design.TopRow
import com.elakse.cube.design.morph
import com.elakse.cube.design.palette
import com.elakse.cube.design.press
import com.elakse.cube.feel.Cue
import com.elakse.cube.feel.LocalFeel
import com.elakse.cube.reward.out
import com.elakse.cube.reward.part
import com.elakse.cube.ui.LocalApp
import com.elakse.cube.ui.LocalState
import com.elakse.cube.ui.Page
import com.elakse.cube.ui.settings
import com.elakse.cube.ui.workspace
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

private val RANGES = listOf(50 to "50", 500 to "500", 1000 to "1k", 10000 to "10k", 0 to "∞")
private fun one(v: Double) = String.format(Locale.US, "%.1f", v)

/** One question of Insights and its answer: a figure, what it means, and the drawing the front shows in small. */
@Composable
fun InsightPage(topic: Topic) {
    val app = LocalApp.current; val state = LocalState.current; val settings = settings(); val history = workspace().active ?: return; val f = figures(history)
    // Rank and Activity do not depend on how many solves are looked at.
    val ranged = topic != Topic.Rank && topic != Topic.Activity
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            TopRow(topic.name, state::back)
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(top = 14.dp, bottom = if (ranged) 110.dp else 32.dp)) {
                when {
                    f == null -> {}
                    !f.any && topic != Topic.Activity -> Head("This fills in as you solve") { Label("No solves yet", 46.sp, weight = 600) }
                    else -> when (topic) {
                        Topic.Rank -> Rank(f, history) { state.open(Page.Ranks) }
                        Topic.Progress -> Progress(f)
                        Topic.Consistency -> Consistency(f, goal(settings.targets, history)) { up -> app.prefs.update { it.copy(targets = it.targets + (history.id to step(goal(it.targets, history), up).toFloat())) } }
                        Topic.Session -> Session(f)
                        Topic.Activity -> Activity(f)
                        Topic.Turning -> Turning(f)
                    }
                }
            }
        }
        if (ranged) ThumbBar(tabs = false) { TextSegments(RANGES.map { it.second }, RANGES.indexOfFirst { it.first == settings.range }, { i -> app.prefs.update { it.copy(range = RANGES[i].first) } }, Modifier.weight(1f)) }
    }
}

/** What the last 500 would be if no solve had gone over a cap that is dragged along them, and which ranks that reaches. */
@Composable
private fun Rank(f: Figures, history: History, onRanks: () -> Unit) {
    val p = palette; val feel = LocalFeel.current; val m = rememberTextMeasurer(); val status = history.profile.status; val bins = f.rankBins; val step = bins.step; val first = bins[0].from; val end = bins.end
    var cap by remember(f.latest) { mutableFloatStateOf((ceil((Insight.quantile(f.latest, .9) ?: end) * 10) / 10).coerceAtMost(end).toFloat()) }; var held by remember { mutableStateOf(false) }
    val mean = Insight.capped(f.latest, cap.toDouble()) ?: 0.0; val over = f.latest.count { it > cap }; val gap = f.goal?.let { mean - it.at }
    val rise = rising(remember(f) { shares(bins) }); val peak = remember(f) { shares(bins).max() }; val grip by animateFloatAsState(if (held) 1.3f else 1f, spring(.55f, 500f), label = "grip")
    Head(if (!status.ready) "${Fmt.count(Titles.WINDOW - status.count)} solves to your first rank" else if (f.goal == null) "the last rank there is" else if (gap!! < 0) f.goal.done else "${Times.format(gap.coerceAtLeast(.01))} ${f.goal.words}", gap != null && gap < 0) { if (held) Label(Times.format(mean), 80.sp, weight = 600, height = 80.sp) else Figure(mean, 80.sp) { Times.format(it) } }
    fun set(x: Float, width: Float) {
        val to = ((first + x / width * (end - first)) * 10).roundToInt() / 10f; val next = to.coerceIn((first + step).toFloat(), end.toFloat()); if (next != cap) { feel.play(if (next == end.toFloat()) Cue.Limit else Cue.Tooth); cap = next } }
    Canvas(Modifier.fillMaxWidth().padding(top = 26.dp).padding(horizontal = Grid.margin).height(290.dp).semantics { contentDescription = "Slowest solve allowed: ${one(cap.toDouble())}" }.pointerInput(f) {
        awaitEachGesture { val down = awaitFirstDown(); down.consume(); held = true; feel.play(Cue.Tap); set(down.position.x, size.width.toFloat()); horizontalDrag(down.id) { it.consume(); set(it.position.x, size.width.toFloat()) }; held = false }
    }) {
        val base = size.height - 26.dp.toPx(); val top = 58.dp.toPx(); val x = ((cap - first) / (end - first)).toFloat() * size.width
        spread(rise, bins.size, peak, top, base) { i -> if (bins[i].from + step / 2 > cap) p.line else p.heat[2] }
        scale(m, bins, size.height - 8.dp.toPx(), p.muted)
        drawLine(p.ink, Offset(x, 20.dp.toPx()), Offset(x, base), 2.5.dp.toPx(), StrokeCap.Round); drawCircle(p.ink, 12.dp.toPx() * grip, Offset(x, 20.dp.toPx()))
        val left = x > size.width * .62f; val edge = x + (if (left) -24 else 24).dp.toPx()
        words(m, one(cap.toDouble()), Offset(edge, 13.dp.toPx()), p.ink, 20.sp, if (left) 1f else 0f, 700); words(m, if (over > 0) "$over over" else "none over", Offset(edge, 33.dp.toPx()), p.muted, 13.sp, if (left) 1f else 0f)
    }
    Ladder(status.puzzle.ladder, mean, status.level, Modifier.padding(top = 30.dp).press("All ranks", onClick = onRanks).padding(horizontal = Grid.margin))
}

/** Every rank along a rail: those won, the one held, and how far [mean] reaches. */
@Composable
private fun Ladder(all: List<Double>, mean: Double, level: Int, modifier: Modifier) {
    val p = palette; val m = rememberTextMeasurer()
    val to = all.indexOfFirst { mean >= it }.let { i -> if (i < 0) 1f else { val above = if (i > 0) all[i - 1] else all[0] * 1.5; ((i + .5 - ((mean - all[i]) / (above - all[i])).coerceIn(0.0, 1.0)) / all.size).toFloat().coerceIn(0f, 1f) } }
    val reach by animateFloatAsState(to, spring(.9f, 260f), label = "reach")
    Canvas(modifier.fillMaxWidth().height(56.dp)) {
        val y = 14.dp.toPx(); val w = size.width / all.size; val letters = if (all[0] > 60) 11.sp else 13.sp
        drawLine(p.faint, Offset(0f, y), Offset(size.width, y), 4.dp.toPx(), StrokeCap.Round); if (reach > 0f) drawLine(p.accent, Offset(0f, y), Offset(size.width * reach, y), 4.dp.toPx(), StrokeCap.Round)
        all.forEachIndexed { i, t -> val x = (i + .5f) * w; val mine = i == level - 1; if (mine) drawCircle(p.bg, 13.dp.toPx(), Offset(x, y)); drawCircle(if (i < level) p.accent else p.faint, (if (mine) 9 else 5).dp.toPx(), Offset(x, y)); words(m, Titles.label(t), Offset(x, 42.dp.toPx()), if (mine) p.ink else p.muted, letters, weight = if (mine) 700 else 500) }
    }
}

@Composable
private fun Progress(f: Figures) {
    val p = palette; val m = rememberTextMeasurer(); val feel = LocalFeel.current; val line = f.trend; val along = arriving(f, 1000); var cursor by remember(f) { mutableStateOf<Int?>(null) }; val s = f.shift
    val at = cursor?.let { line.at[it] }; val n = f.before?.size ?: 0
    Head(
        if (at != null) "ao${f.window}  ·  ${Fmt.date(f.dateAt(at))}" else if (s == null) "mean" else if (abs(s) < .005) "the same as the ${Fmt.count(n)} before" else "${Times.format(abs(s))} ${if (s < 0) "faster" else "slower"} than the ${Fmt.count(n)} before", at == null && s != null && s < -.005,
    ) { if (cursor != null) Label(Times.format(line.value[cursor!!]), 80.sp, weight = 600, height = 80.sp) else Figure(f.mean ?: Double.POSITIVE_INFINITY, 80.sp) { Times.format(it) } }
    if (line.at.size > 1) {
        Canvas(Modifier.fillMaxWidth().padding(top = 22.dp).height(250.dp).morph("insight-${Topic.Progress}").pointerInput(f) {
            fun near(x: Float): Int { val t = x / size.width; return line.at.indices.minBy { abs(line.at[it] - t) } }
            awaitEachGesture { val down = awaitFirstDown(); cursor = near(down.position.x); feel.play(Cue.Tap); horizontalDrag(down.id) { it.consume(); near(it.position.x).let { i -> if (i != cursor) { cursor = i; feel.play(Cue.Tooth) } } }; cursor = null }
        }) {
            val c = Course(line, size, 14.dp.toPx(), 34.dp.toPx()); course(c, line, along.value, p.accent, size.height)
            val low = f.lowest; val best = low?.let { l -> line.value.indexOfFirst { it == l.value } } ?: -1; val shown = part(along.value, .7f, 1f)
            if (best >= 0 && cursor == null) { val o = Offset(c.x(line.at[best]), c.y(line.value[best])); drawCircle(p.bg, 6.5.dp.toPx() * shown, o); drawCircle(p.accent, 6.dp.toPx() * shown, o, style = Stroke(3.dp.toPx())); words(m, Times.format(line.value[best]), o + Offset(0f, 20.dp.toPx()), p.accent.copy(alpha = shown), 14.sp, weight = 700) }
            cursor?.let { i -> val o = Offset(c.x(line.at[i]), c.y(line.value[i])); drawLine(p.ink.copy(alpha = .35f), Offset(o.x, 0f), Offset(o.x, size.height), 1.5.dp.toPx()); drawCircle(p.bg, 9.dp.toPx(), o); drawCircle(p.accent, 8.dp.toPx(), o, style = Stroke(4.dp.toPx())) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = Grid.margin).padding(top = 8.dp), Arrangement.SpaceBetween) { Label(Fmt.date(f.dateAt(line.at.first())), 13.sp, color = p.muted); Label(Fmt.date(f.dateAt(line.at.last())), 13.sp, color = p.muted) }
    }
    Column(Modifier.padding(horizontal = Grid.margin).padding(top = 26.dp)) {
        @Composable fun cells(a: @Composable () -> Unit, b: @Composable () -> Unit, c: @Composable () -> Unit, d: @Composable () -> Unit, high: Int) = Row(Modifier.fillMaxWidth().height(high.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.weight(1f)) { a() }; Box(Modifier.weight(1.05f)) { b() }; Box(Modifier.weight(1.05f)) { c() }; Box(Modifier.weight(1f), Alignment.CenterEnd) { d() } }
        cells({}, { Label("now", 14.sp, color = p.muted) }, { Label("best", 14.sp, color = p.muted) }, {}, 26)
        for (r in f.forms) cells({ Label(r.name, 16.sp, color = p.muted) }, { Label(Times.format(r.now), 22.sp, weight = 600, tight = true) }, { Label(Times.format(r.best), 22.sp, weight = 600, color = p.accent, tight = true) }, { Label(if (r.best != null && r.now - r.best < .005) "now" else Fmt.date(r.date), 14.sp, color = p.muted) }, 42)
    }
}

@Composable
private fun Consistency(f: Figures, goal: Double, onGoal: (Boolean) -> Unit) {
    val p = palette; val m = rememberTextMeasurer(); val bins = f.bins; val rise = rising(remember(f) { shares(bins) }); val was = remember(f) { f.binsBefore?.let(::shares) }; val along = arriving(f, 1100)
    val peak = remember(f) { maxOf(shares(bins).max(), was?.maxOrNull() ?: 0f) }; var picked by remember(f) { mutableStateOf<Int?>(null) }; val feel = LocalFeel.current
    Head(picked?.let { "${many(bins[it].count, "solve")} from ${Titles.label(bins[it].from)}${if (it == bins.lastIndex) " up" else " to ${Titles.label(bins[it].from + bins.step)}"}" } ?: "8 of every 10 solves") { Row { Figure(f.low, 52.sp) { Times.format(it) }; Label(" – ", 52.sp, weight = 400, height = 52.sp, color = p.muted); Figure(f.high, 52.sp) { Times.format(it) } } }
    Canvas(Modifier.fillMaxWidth().padding(top = 24.dp).padding(horizontal = Grid.margin).height(230.dp).morph("insight-${Topic.Consistency}").pointerInput(f) { detectTapGestures { o -> val i = (o.x / size.width * bins.size).toInt().coerceIn(bins.indices); feel.play(Cue.Select); picked = if (picked == i) null else i } }) {
        val base = size.height - 26.dp.toPx(); val top = 24.dp.toPx(); val w = size.width / bins.size
        spread(rise, bins.size, peak, top, base) { i -> if (i == picked) p.ink else if (bins[i].from + bins.step > f.low && bins[i].from < f.high) p.accent else p.heat[1] }
        scale(m, bins, size.height - 8.dp.toPx(), p.muted)
        if (was != null) { drawPath(Path().apply { was.forEachIndexed { i, v -> val x = (i + .5f) * w; val y = base - v / peak * (base - top); if (i == 0) moveTo(x, y) else lineTo(x, y) } }, p.ink.copy(alpha = .5f * part(along.value, .5f, 1f)), style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)); words(m, "the ${Fmt.count(f.before!!.size)} before", Offset(size.width, 6.dp.toPx()), p.muted, side = 1f) }
    }
    val share = f.share(goal); val points = f.shareBefore(goal)?.let { (share * 100).roundToInt() - (it * 100).roundToInt() }
    Row(Modifier.fillMaxWidth().padding(top = 34.dp, start = Grid.margin, end = 10.dp), Arrangement.SpaceBetween, Alignment.Bottom) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { Figure(share * 100, 60.sp) { "${it.roundToInt()}%" }; Label(if (points == null) "under your goal" else if (points == 0) "the same as before" else "${abs(points)} points ${if (points > 0) "more" else "less"}", 15.sp, weight = 600, color = if ((points ?: 0) > 0) p.accent else p.muted) }
        Row(verticalAlignment = Alignment.CenterVertically) { IconKey(Glyph.Minus, "Lower goal", size = 22.dp) { onGoal(false) }; Label("< ${Titles.label(goal)}", 20.sp, weight = 600); IconKey(Glyph.Plus, "Raise goal", size = 22.dp) { onGoal(true) } }
    }
    val lit by animateFloatAsState((share * 100).toFloat(), tween(520), label = "lit")
    Canvas(Modifier.fillMaxWidth().padding(top = 18.dp).padding(horizontal = Grid.margin).height(94.dp)) { val z = size.width / 20; for (i in 0 until 100) { val k = (lit * part(along.value, 0f, .8f) - i).coerceIn(0f, 1f); val o = Offset((i / 5 + .5f) * z, (i % 5 + .5f) * size.height / 5); drawCircle(p.faint, z * .26f, o); if (k > 0f) drawCircle(p.accent, z * .37f * k, o) } }
}

@Composable
private fun Session(f: Figures) {
    val p = palette; val m = rememberTextMeasurer(); val form = f.form; val along = arriving(f, 1000)
    if (form.best < 0) Head("It takes a few sessions of 30 solves or more") { Label("Not yet", 60.sp, weight = 600) }
    else {
        val by = form.stretches[form.best]!!; Head(if (by < 0) "your best stretch, ${one(-by)}% faster" else "your best stretch") { Label("${form.from}–${form.to}", 72.sp, weight = 600, height = 74.sp) }
        val rise = rising(remember(f) { heights(form) })
        Canvas(Modifier.fillMaxWidth().padding(top = 24.dp).padding(horizontal = Grid.margin).height(200.dp).morph("insight-${Topic.Session}")) { stretches(form, rise, p, size.height - 26.dp.toPx()); val w = size.width / form.stretches.size; for (i in form.stretches.indices) words(m, "${i * form.size + 1}", Offset((i + .5f) * w, size.height - 8.dp.toPx()), if (i == form.best) p.accent else p.muted, weight = if (i == form.best) 700 else 500) }
    }
    if (f.sessions.isNotEmpty()) Column(Modifier.padding(horizontal = Grid.margin).padding(top = 28.dp)) {
        val low = f.sessions.minOf { it.low }; val high = f.sessions.maxOf { it.high }.coerceAtLeast(low + .01)
        f.sessions.forEachIndexed { i, s ->
            Row(Modifier.fillMaxWidth().height(46.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Label(Fmt.date(s.date), 14.sp, Modifier.width(66.dp), color = p.muted)
                Canvas(Modifier.weight(1f).height(18.dp)) {
                    fun x(v: Double) = 9.dp.toPx() + ((v - low) / (high - low)).toFloat() * (size.width - 18.dp.toPx())
                    val k = out(part(along.value, i * .06f, i * .06f + .55f)); val y = size.height / 2; drawLine(p.heat[1], Offset(x(s.low), y), Offset(x(s.low + (s.high - s.low) * k), y), 9.dp.toPx(), StrokeCap.Round); drawCircle(p.bg, 10.dp.toPx() * k, Offset(x(s.mean), y)); drawCircle(p.accent, 7.dp.toPx() * k, Offset(x(s.mean), y)) }
                Label(Fmt.count(s.count), 14.sp, Modifier.width(40.dp), color = p.muted, align = TextAlign.End); Label(Times.format(s.mean), 18.sp, Modifier.width(56.dp), weight = 600, align = TextAlign.End, tight = true)
            }
        }
    }
}

@Composable
private fun Activity(f: Figures) {
    val p = palette; val along = arriving(f, 1000)
    Head("solves in 4 weeks, ${many(f.monthDays, "day")}") { Figure(f.month.toDouble(), 80.sp) { Fmt.count(it.roundToInt()) } }
    Months(f, Modifier.padding(top = 28.dp).padding(horizontal = Grid.margin))
    val known = f.weekdays.filterNotNull()
    if (known.size > 1) {
        val best = known.min(); val worst = known.max()
        Row(Modifier.fillMaxWidth().padding(top = 36.dp).padding(horizontal = Grid.margin).height(170.dp), Arrangement.spacedBy(10.dp), Alignment.Bottom) {
            f.weekdays.forEachIndexed { i, v ->
                val k = out(part(along.value, i * .05f, i * .05f + .6f)); val tall = if (v == null) 4f else 30f + ((worst - v) / (worst - best).coerceAtLeast(.001)).toFloat() * 80f
                Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
                    if (v != null) Label(one(v), 13.sp, Modifier.graphicsLayer { alpha = part(k, .6f, 1f) }, weight = 600, color = if (v == best) p.ink else p.muted)
                    Box(Modifier.fillMaxWidth().height((tall * k).dp).background(if (v == null) p.line else if (v == best) p.accent else p.heat[2], RoundedCornerShape(8.dp)))
                    Label("MTWTFSS"[i].toString(), 14.sp, weight = 600, color = if (v != null && v == best) p.accent else p.muted)
                }
            }
        }
    }
    Column(Modifier.padding(horizontal = Grid.margin).padding(top = 30.dp), Arrangement.spacedBy(12.dp)) {
        val most = f.weeks.max().coerceAtLeast(1)
        f.weeks.forEachIndexed { i, n -> Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { Label(listOf("this week", "last week", "2 weeks ago", "3 weeks ago")[i], 14.sp, Modifier.width(88.dp), color = p.muted); Canvas(Modifier.weight(1f).height(10.dp)) { bar(if (i == 0) p.accent else p.heat[2], 0f, 0f, maxOf(size.height, size.width * n / most * out(part(along.value, .2f + i * .08f, .7f + i * .08f))), size.height) }; Label(Fmt.count(n), 17.sp, Modifier.width(52.dp), weight = 600, align = TextAlign.End, tight = true) } }
    }
}

/** The last months, a block each. A day tapped says how many solves it had, in a bubble that goes from one to the next. */
@Composable
private fun Months(f: Figures, modifier: Modifier) {
    class Cell(val day: LocalDate, val at: Offset, val z: Float)
    val p = palette; val m = rememberTextMeasurer(); val feel = LocalFeel.current; val today = remember { LocalDate.now() }; val along = arriving(f, 900)
    var cells by remember { mutableStateOf<List<Cell>>(emptyList()) }; var picked by remember(f) { mutableStateOf<Cell?>(null) }; var last by remember(f) { mutableStateOf<Cell?>(null) }; val tap by rememberUpdatedState { o: Offset -> cells.firstOrNull { o.x >= it.at.x && o.x < it.at.x + it.z && o.y >= it.at.y && o.y < it.at.y + it.z }.let { c -> feel.play(if (c == null) Cue.Tap else Cue.Select); picked = if (c == null || c.day == picked?.day) null else c } }
    Box(modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(392.dp).morph("insight-${Topic.Activity}").semantics { contentDescription = "Solves of each day of the last ${Figures.MONTHS} months" }.pointerInput(f) { detectTapGestures { tap(it) } }) {
            val gap = 24.dp.toPx(); val wide = (size.width - gap) / 2; val z = wide / 7; val head = 44.dp.toPx(); val out = ArrayList<Cell>()
            for (b in 0 until Figures.MONTHS) {
                val month = YearMonth.from(today).minusMonths(Figures.MONTHS - 1L - b); val x0 = b % 2 * (wide + gap); val y0 = b / 2 * (head + z * 6 + 10.dp.toPx()); val lead = month.atDay(1).dayOfWeek.value - 1; val k = part(along.value, b * .1f, b * .1f + .5f)
                words(m, month.month.getDisplayName(TextStyle.SHORT, Locale.US), Offset(x0 + 2.dp.toPx(), y0 + 8.dp.toPx()), p.ink.copy(alpha = k), 16.sp, 0f, 700)
                for (d in 0..6) words(m, "MTWTFSS"[d].toString(), Offset(x0 + (d + .5f) * z, y0 + 32.dp.toPx()), p.muted.copy(alpha = k), 12.sp)
                for (n in 1..month.lengthOfMonth()) { val day = month.atDay(n); val c = lead + n - 1; val at = Offset(x0 + c % 7 * z, y0 + head + c / 7 * z); val s = part(along.value, b * .1f + c / 42f * .3f, b * .1f + c / 42f * .3f + .4f); val grown = (z - 2.8.dp.toPx()) * (.5f + .5f * s); val inset = (z - grown) / 2
                    val color = p.heat[f.shade(f.on(day))]; drawRoundRect(color.copy(alpha = s * if (day > today) .3f else 1f), at + Offset(inset, inset), Size(grown, grown), androidx.compose.ui.geometry.CornerRadius(5.dp.toPx())); if (day == today) drawRoundRect(p.accent, at + Offset(inset, inset), Size(grown, grown), androidx.compose.ui.geometry.CornerRadius(5.dp.toPx()), Stroke(1.5.dp.toPx())); if (day <= today) out += Cell(day, at, z) }
            }
            if (cells.isEmpty() || cells.last().at != out.last().at) cells = out
            picked?.let { drawRoundRect(p.ink, it.at + Offset(1.dp.toPx(), 1.dp.toPx()), Size(it.z - 2.dp.toPx(), it.z - 2.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(6.dp.toPx()), Stroke(2.dp.toPx())) }
        }
        val shown by animateFloatAsState(if (picked != null) 1f else 0f, if (picked != null) spring(.62f, 520f) else tween(150), label = "bubble"); val spot = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
        LaunchedEffect(picked) { picked?.let { c -> last = c; val to = c.at + Offset(c.z / 2, 0f); if (shown < .05f) spot.snapTo(to) else spot.animateTo(to, spring(.8f, 480f)) } }
        val c = picked ?: last
        if (c != null && shown > .01f) androidx.compose.foundation.layout.BoxWithConstraints(Modifier.matchParentSize()) {
            val n = f.on(c.day); val room = constraints.maxWidth
            Box(Modifier.offset { val w = BUBBLE.toPx(); IntOffset((spot.value.x - w / 2).coerceIn(0f, (room - w).coerceAtLeast(0f)).roundToInt(), (spot.value.y - 70.dp.toPx()).roundToInt()) }.graphicsLayer {
                val w = BUBBLE.toPx(); val from = (spot.value.x - w / 2).coerceIn(0f, (room - w).coerceAtLeast(0f)); transformOrigin = TransformOrigin(((spot.value.x - from) / w).coerceIn(0f, 1f), 1.12f); scaleX = .6f + .4f * shown; scaleY = .6f + .4f * shown; alpha = shown.coerceIn(0f, 1f)
            }.size(BUBBLE, 60.dp).drawBehind {
                val w = size.width; val from = (spot.value.x - w / 2).coerceIn(0f, (room - w).coerceAtLeast(0f)); val tip = (spot.value.x - from).coerceIn(18.dp.toPx(), w - 18.dp.toPx())
                drawRoundRect(p.ink, cornerRadius = androidx.compose.ui.geometry.CornerRadius(16.dp.toPx())); drawPath(Path().apply { moveTo(tip - 8.dp.toPx(), size.height - 1); lineTo(tip, size.height + 7.dp.toPx()); lineTo(tip + 8.dp.toPx(), size.height - 1); close() }, p.ink)
            }, Alignment.Center) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Label(many(n, "solve"), 17.sp, weight = 700, color = p.bg, tight = true); Label("${c.day.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.US)}, ${Fmt.date(c.day)}", 13.sp, color = p.bg.copy(alpha = .65f)) } }
        }
    }
}
private val BUBBLE = 136.dp

@Composable
private fun Turning(f: Figures) {
    val p = palette; val t = f.turning
    if (t == null) { Head("Solve the virtual cube and its turns are counted here") { Label("No solves yet", 46.sp, weight = 600) }; return }
    val along = arriving(f, 1000)
    Head("turns a second") { Figure(t.speed, 80.sp) { one(it) } }
    Box(Modifier.fillMaxWidth().padding(top = 34.dp), Alignment.Center) {
        Canvas(Modifier.size(230.dp).morph("insight-${Topic.Turning}")) { val w = 26.dp.toPx(); val at = Offset(w / 2, w / 2); val s = Size(size.width - w, size.height - w); drawArc(p.line, 0f, 360f, false, at, s, style = Stroke(w)); drawArc(p.accent, -90f + 360f * t.paused.toFloat(), 360f * (1 - t.paused.toFloat()) * along.value, false, at, s, style = Stroke(w)) }
        Column(horizontalAlignment = Alignment.CenterHorizontally) { Figure(t.paused * 100, 54.sp) { "${it.roundToInt()}%" }; Label("paused", 16.sp, weight = 600, color = p.muted) }
    }
    Row(Modifier.fillMaxWidth().padding(top = 40.dp).padding(horizontal = Grid.margin)) { for ((value, name) in listOf(Fmt.count(t.turns.roundToInt()) to "turns a solve", one(t.pauses) to "pauses a solve")) Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) { Label(value, 46.sp, weight = 600, tight = true); Label(name, 16.sp, color = p.muted) } }
    Gap(28.dp); Label("${many(t.solves, "virtual solve")}", 14.sp, Modifier.padding(horizontal = Grid.margin), color = p.muted)
}
