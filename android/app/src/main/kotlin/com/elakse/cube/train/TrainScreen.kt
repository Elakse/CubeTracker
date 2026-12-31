package com.elakse.cube.train

import com.elakse.cube.design.Reveal
import com.elakse.cube.design.Swap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.core.AlgCase
import com.elakse.cube.core.AlgSet
import com.elakse.cube.cube.CaseDiagram
import com.elakse.cube.design.BarKey
import com.elakse.cube.design.Glyph
import com.elakse.cube.design.Grid
import com.elakse.cube.design.Icon
import com.elakse.cube.design.IconKey
import com.elakse.cube.design.Label
import com.elakse.cube.design.LocalMotion
import com.elakse.cube.design.MainKey
import com.elakse.cube.design.Segments
import com.elakse.cube.design.Sheet
import com.elakse.cube.design.ThumbBar
import com.elakse.cube.design.TopShade
import com.elakse.cube.design.barSpace
import com.elakse.cube.design.palette
import com.elakse.cube.design.press
import com.elakse.cube.feel.Cue
import com.elakse.cube.feel.LocalFeel
import com.elakse.cube.ui.LocalApp
import com.elakse.cube.ui.LocalState
import com.elakse.cube.ui.Page
import com.elakse.cube.ui.settings
import com.elakse.cube.ui.workspace
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Every case of a set, a group at a time. Tap to study one, hold to choose which to drill; the name of a group chooses all of it. */
@Composable
fun TrainScreen() {
    val app = LocalApp.current; val state = LocalState.current; val settings = settings(); val sets = workspace().sets
    val set = sets.firstOrNull { it.id == settings.algSet } ?: sets.firstOrNull()
    var chosen by rememberSaveable(set?.id) { mutableStateOf(emptyList<String>()) }
    var editing by remember { mutableStateOf(false) }; var starting by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }; var key by remember { mutableStateOf(Rect.Zero) }
    val picking = chosen.isNotEmpty(); val scope = rememberCoroutineScope(); val feel = LocalFeel.current
    // Until a case has been held once, the first one shows how.
    val teaching = !settings.heldCase && !picking
    var filling by remember { mutableStateOf<Job?>(null) }
    fun flip(id: String) { chosen = if (id in chosen) chosen - id else chosen + id }
    fun hold(id: String) { flip(id); if (!settings.heldCase) app.prefs.update { it.copy(heldCase = true) } }
    /** Takes a whole group, one case after another, or lets it go when it was already taken. */
    fun take(ids: List<String>) {
        filling?.cancel(); val left = ids - chosen.toSet()
        if (left.isEmpty()) { chosen = chosen - ids.toSet(); feel.play(Cue.Latch(false)); return }
        filling = scope.launch { feel.play(Cue.Latch(true)); left.forEachIndexed { i, id -> if (i > 0) { delay(28); feel.play(Cue.Reveal(i)) }; if (id !in chosen) chosen = chosen + id } }
    }
    fun clear() { filling?.cancel(); chosen = emptyList() }
    BackHandler(picking) { clear() }
    BackHandler(menu) { menu = false }

    Box(Modifier.fillMaxSize()) {
        val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        if (set != null) LazyVerticalGrid(GridCells.Fixed(4), Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp, top + 12.dp, 14.dp, barSpace), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            item("solver", { GridItemSpan(4) }) { SolverRow { state.open(Page.Solver()) } }
            val groups = set.groups.map { g -> g.name to set.cases.filter { it.groupId == g.id } } + ("Other" to set.cases.filter { c -> set.groups.none { it.id == c.groupId } })
            val shown = groups.filter { it.second.isNotEmpty() }; val first = shown.firstOrNull()?.second?.firstOrNull()?.id
            shown.forEachIndexed { i, (name, cases) ->
                if (set.groups.isNotEmpty()) item("group $i", { GridItemSpan(4) }) { GroupName(name, cases.count { it.id in chosen }, cases.size, Modifier.padding(top = if (i > 0) 22.dp else 4.dp)) { take(cases.map { it.id }) } }
                items(cases, { it.id }) { case -> CaseCell(case, set.builtin == "oll", case.id in chosen, picking, teaching && case.id == first, { hold(case.id) }) { if (picking) flip(case.id) else state.open(Page.Case(set.id, case.id)) } }
            }
        }
        TopShade(true)
        Reveal(teaching && set != null, Modifier.align(Alignment.BottomCenter)) { Label("Hold a case to pick it", 16.sp, Modifier.fillMaxWidth().background(Brush.verticalGradient(0f to palette.bg.copy(alpha = 0f), .2f to palette.bg)).padding(top = 58.dp).navigationBarsPadding().padding(bottom = Grid.nav + 6.dp + Grid.bar + 20.dp), weight = 600, align = TextAlign.Center) }
        ThumbBar {
            Swap(picking, Modifier.weight(1f)) { on ->
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                    if (on && set != null) {
                        BarKey(Glyph.Close, "Clear", onClick = { clear() })
                        BarKey(Glyph.Layers, "Choose all", on = chosen.size == set.cases.size) { filling?.cancel(); chosen = if (chosen.size == set.cases.size) emptyList() else set.cases.map { it.id } }
                        MainKey("Train ${chosen.size}", { starting = true }, Modifier.weight(1f)) { ink -> Icon(Glyph.Play, color = ink); Label("${chosen.size}", 20.sp, weight = 700, color = ink) }
                    } else {
                        SetKey(set, menu, Modifier.weight(1f), { key = it }) { menu = !menu }
                        BarKey(Glyph.Blind, "Blind") { state.open(Page.Blind) }
                    }
                }
            }
        }
        SetMenu(menu, key, sets, set, { menu = false }, { app.prefs.update { s -> s.copy(algSet = it.id) }; menu = false }) { menu = false; editing = true }
        SetSheet(editing, set) { editing = false }
        RoundSheet(starting, chosen.size, { starting = false }) { starting = false; if (set != null) state.open(Page.Round(set.id, chosen)) }
    }
}

/** The name of a group, which chooses all of it: the ring fills as its cases do. */
@Composable
private fun GroupName(name: String, chosen: Int, count: Int, modifier: Modifier, onClick: () -> Unit) {
    val p = palette; val part by animateFloatAsState(chosen / count.toFloat(), spring(.9f, 500f), label = "part"); val whole = chosen == count
    Row(modifier.fillMaxWidth().height(48.dp).press("Choose $name", cue = null, onClick = onClick).padding(horizontal = 10.dp), Arrangement.spacedBy(9.dp), Alignment.CenterVertically) {
        Label(name, 21.sp, weight = 700); Label(if (chosen > 0) "$chosen/$count" else "$count", 15.sp, Modifier.weight(1f), weight = 600, color = if (chosen > 0) p.accent else p.muted)
        Box(Modifier.size(24.dp), Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val line = Stroke(1.9.dp.toPx(), cap = StrokeCap.Round); val r = size.minDimension / 2 - line.width / 2
                if (whole) drawCircle(p.accent, r + line.width / 2) else { drawCircle(if (chosen > 0) p.faint else p.muted, r, style = line); drawArc(p.accent, -90f, 360f * part, false, Offset(center.x - r, center.y - r), Size(r * 2, r * 2), style = line) }
            }
            Reveal(whole) { Icon(Glyph.Check, size = 16.dp, color = p.onSolid, weight = 3f) }
        }
    }
}

/** What the set key and its menu share, so that one is seen to come out of the other. */
private object SetLine { val side = 20.dp; val height = 56.dp; val round = 22.dp; val name = 18.sp; val count = 15.sp; /** Counts, the arrow and the pencil sit in one column. */ val end = 24.dp }

/** The set being looked at; it opens the list of all of them, upwards. [onPlace] says where it is, for the menu to match it. */
@Composable
private fun SetKey(set: AlgSet?, open: Boolean, modifier: Modifier, onPlace: (Rect) -> Unit, onClick: () -> Unit) {
    val turn by animateFloatAsState(if (open) 0f else 180f, spring(.72f, 420f), label = "turn"); val mark by animateColorAsState(if (open) palette.accent else palette.muted, label = "mark")
    Row(modifier.height(Grid.bar).onGloballyPositioned { onPlace(it.boundsInRoot()) }.press("Algorithm set", onClick = onClick).clip(RoundedCornerShape(SetLine.round)).background(palette.raise).padding(horizontal = SetLine.side), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) { Label(set?.name.orEmpty(), SetLine.name, Modifier.weight(1f, fill = false), weight = 700); if (set != null) Label("${set.cases.size}", SetLine.count, weight = 600, color = palette.muted) }
        Box(Modifier.width(SetLine.end), Alignment.CenterEnd) { Icon(Glyph.Down, Modifier.graphicsLayer { rotationZ = turn }, 20.dp, mark, 2.3f) }
    }
}

/** Every set, unrolling upwards out of its key at [key] and just as wide. The last line manages them. */
@Composable
private fun SetMenu(open: Boolean, key: Rect, sets: List<AlgSet>, active: AlgSet?, onClose: () -> Unit, onPick: (AlgSet) -> Unit, onEdit: () -> Unit) {
    val feel = LocalFeel.current; val p = palette; val grown = remember { Animatable(0f) }; var known by remember { mutableStateOf(open) }; val scroll = rememberScrollState()
    LaunchedEffect(open) {
        if (known != open) { known = open; feel.play(if (open) Cue.Open else Cue.Close) }
        var landed = !open; grown.animateTo(if (open) 1f else 0f, if (open) spring(.8f, 380f) else spring(1f, 900f)) { if (!landed && value > .97f) { landed = true; feel.play(Cue.Settle(.25f)) } }
    }
    if (open) Box(Modifier.fillMaxSize().pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume(); onClose() } })
    if (grown.value <= 0f || key.isEmpty) return
    val density = LocalDensity.current; val shape = RoundedCornerShape(SetLine.round); val most = with(density) { (key.top - GAP.toPx()).toDp() } - 96.dp
    /** Lines arrive from the key up, each a little after the one below it. */
    fun Modifier.arrive(fromKey: Int) = graphicsLayer { val k = ((grown.value - fromKey.coerceAtMost(6) * .07f) / .58f).coerceIn(0f, 1f); alpha = k; translationY = (1f - k) * 18.dp.toPx() }
    Box(Modifier.layout { m, c ->
        val width = key.width.roundToInt(); val all = m.measure(Constraints(width, width, 0, most.roundToPx().coerceAtLeast(0)))
        layout(c.maxWidth, c.maxHeight) { all.place(key.left.roundToInt(), (key.top - GAP.toPx()).roundToInt() - all.height) }
    }.graphicsLayer { alpha = (grown.value * 4f).coerceIn(0f, 1f) }) {
        // The panel grows from its foot and the lines wait inside, so nothing is squashed on the way.
        Column(Modifier.layout { m, c -> val all = m.measure(c); val tall = (all.height * grown.value.coerceAtLeast(0f)).roundToInt(); layout(all.width, all.height) { all.placeWithLayer(0, 0) { this.shape = Unrolled(tall.toFloat(), SetLine.round.toPx()); clip = true } } }
            .background(p.raise, shape).verticalScroll(scroll).padding(vertical = 6.dp)) {
            sets.forEachIndexed { i, s ->
                val on = s.id == active?.id
                Row(Modifier.arrive(sets.size - i).fillMaxWidth().height(SetLine.height).press(s.name, open, cue = Cue.Select) { onPick(s) }.padding(horizontal = 6.dp).clip(RoundedCornerShape(17.dp)).background(if (on) p.soft else Color.Transparent).padding(horizontal = SetLine.side - 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Label(s.name, SetLine.name, Modifier.weight(1f), weight = 700, color = if (on) p.accent else p.ink); Label("${s.cases.size}", SetLine.count, weight = 600, color = if (on) p.accent else p.muted)
                }
            }
            Row(Modifier.arrive(0).fillMaxWidth().height(SetLine.height).press("Edit sets", open, onClick = onEdit).padding(horizontal = SetLine.side), verticalAlignment = Alignment.CenterVertically) { Label("Edit sets", SetLine.name, Modifier.weight(1f), weight = 600, color = p.muted); Icon(Glyph.Edit, size = 19.dp, color = p.muted) }
        }
    }
}
private val GAP = 8.dp
/** The lowest [tall] pixels of a panel, with its corners always round. */
private class Unrolled(private val tall: Float, private val round: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) = Outline.Rounded(RoundRect(0f, size.height - tall, size.width, size.height, CornerRadius(round.coerceAtMost(tall / 2))))
}

/** The way in for someone with a scrambled cube in their hands. */
@Composable
private fun SolverRow(onClick: () -> Unit) = Row(Modifier.fillMaxWidth().height(64.dp).press("Solve my cube", onClick = onClick).padding(horizontal = 10.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
    Icon(Glyph.Scan, size = 32.dp, color = palette.accent); Label("Solve my cube", 21.sp, Modifier.weight(1f), weight = 700); Icon(Glyph.Next, size = 20.dp, color = palette.muted)
}

@Composable
private fun CaseCell(case: AlgCase, topOnly: Boolean, on: Boolean, picking: Boolean, teaching: Boolean, onLong: () -> Unit, onClick: () -> Unit) {
    val p = palette; val look = settings().cube
    val back by animateColorAsState(if (on) p.soft else Color.Transparent, label = "case")
    Column(Modifier.press(case.name, onLong = onLong, cue = if (picking) Cue.Latch(!on) else Cue.Tap, onClick = onClick).clip(RoundedCornerShape(24.dp)).background(back).padding(top = 12.dp, bottom = 10.dp), Arrangement.spacedBy(7.dp), Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) { CaseDiagram(case.favorite.moves, topOnly, look.vivid, Modifier.fillMaxWidth(.78f).aspectRatio(1f), look.cross); if (teaching) HoldHint() }
        Label(case.name, 15.sp, Modifier.fillMaxWidth(), weight = 600, color = if (on) p.accent else p.ink, align = TextAlign.Center)
    }
}

/** A finger that lands, stays while a ring closes around it and leaves, over and over. */
@Composable
private fun HoldHint() {
    val p = palette; val moving = LocalMotion.current; val t = remember { Animatable(if (moving) 0f else .6f) }
    LaunchedEffect(moving) { if (moving) while (true) { t.snapTo(0f); t.animateTo(1f, tween(2600, easing = LinearEasing)) } }
    Canvas(Modifier.size(56.dp)) {
        val k = t.value; val here = ((k - .12f) / .12f).coerceIn(0f, 1f) * (1f - ((k - .78f) / .1f).coerceIn(0f, 1f)); val closed = ((k - .26f) / .42f).coerceIn(0f, 1f); val line = 4.dp.toPx(); val r = size.minDimension / 2 - line
        drawCircle(p.bg.copy(alpha = .55f * here), size.minDimension / 2); drawCircle(p.ink.copy(alpha = .92f * here), r * .72f * (1.3f - .3f * here))
        drawArc(p.accent.copy(alpha = here), -90f, 360f * closed, false, Offset(center.x - r, center.y - r), Size(r * 2, r * 2), style = Stroke(line, cap = StrokeCap.Round))
    }
}

/** How long the round is: so many draws at random, or every case so many times. */
@Composable
private fun RoundSheet(open: Boolean, count: Int, onClose: () -> Unit, onStart: () -> Unit) {
    val app = LocalApp.current; val s = settings(); val p = palette
    var times by remember { mutableStateOf(1) }
    LaunchedEffect(open) { if (open) times = if (s.roundEvery) 1 else s.reps }
    Sheet(open, onClose) {
        Column(Modifier.padding(horizontal = 20.dp), Arrangement.spacedBy(10.dp)) {
            if (count > 1) Segments(listOf(false, true), s.roundEvery, { every -> app.prefs.update { it.copy(roundEvery = every) }; times = if (every) 1 else s.reps }, Modifier.fillMaxWidth(), { if (it) "Every case" else "Random" }) { every, color ->
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) { Icon(if (every) Glyph.Loop else Glyph.Shuffle, size = 21.dp, color = color); Label(if (every) "Every" else "Random", 16.sp, weight = 600, color = color) }
            }
            Row(Modifier.fillMaxWidth(), Arrangement.Center, Alignment.CenterVertically) {
                val by = if (s.roundEvery && count > 1) 1 else if (times >= 50) 10 else if (times > 5) 1 else 1
                IconKey(Glyph.Minus, "Fewer", size = 30.dp, box = 72.dp) { times = (times - by).coerceAtLeast(1) }
                Box(Modifier.width(140.dp), Alignment.Center) { Label("×$times", 48.sp, weight = 700) }
                IconKey(Glyph.Plus, "More", size = 30.dp, box = 72.dp) { times = (times + by).coerceAtMost(500) }
            }
            MainKey("Start", { app.prefs.update { it.copy(reps = times) }; onStart() }, Modifier.fillMaxWidth()) { ink ->
                Icon(Glyph.Play, color = ink); Label("${if (s.roundEvery && count > 1) times * count else times}", 20.sp, weight = 700, color = ink)
            }
        }
    }
}
