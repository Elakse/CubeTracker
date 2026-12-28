package com.elakse.cube.solves

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.core.Penalty
import com.elakse.cube.core.Solve
import com.elakse.cube.core.Times
import com.elakse.cube.core.Titles
import com.elakse.cube.design.BarKey
import com.elakse.cube.design.Field
import com.elakse.cube.design.Fmt
import com.elakse.cube.design.Gap
import com.elakse.cube.design.Glyph
import com.elakse.cube.design.Grid
import com.elakse.cube.design.Icon
import com.elakse.cube.design.IconKey
import com.elakse.cube.design.Label
import com.elakse.cube.design.Sheet
import com.elakse.cube.design.TextSegments
import com.elakse.cube.design.ThumbBar
import com.elakse.cube.design.barSpace
import com.elakse.cube.design.palette
import com.elakse.cube.design.press
import com.elakse.cube.stats.goal
import com.elakse.cube.stats.step
import com.elakse.cube.ui.LocalApp
import com.elakse.cube.ui.LocalState
import com.elakse.cube.ui.Page
import com.elakse.cube.ui.settings
import com.elakse.cube.ui.workspace
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Every solve of the category, newest first. Swipe one left to remove it. */
@Composable
fun SolvesScreen() {
    val app = LocalApp.current; val state = LocalState.current; val settings = settings(); val history = workspace().active ?: return
    var filter by rememberSaveable { mutableStateOf(Filter.All) }; var fastest by rememberSaveable { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }; var text by rememberSaveable { mutableStateOf("") }
    var from by remember { mutableStateOf<LocalDate?>(null) }; var to by remember { mutableStateOf<LocalDate?>(null) }
    var calendar by remember { mutableStateOf(false) }; var goals by remember { mutableStateOf(false) }
    val target = goal(settings.targets, history)
    val query = Query(filter, target, fastest, if (searching) text else "", from, to)
    val listing by produceState<Listing?>(null, history, query) { value = withContext(Dispatchers.Default) { Listing(history, query) } }
    val list = rememberLazyListState(); val p = palette; val videos by app.videos.ids.collectAsState()
    LaunchedEffect(query.copy(goal = 0.0)) { if (listing != null) list.scrollToItem(0) }
    BackHandler(searching) { searching = false; text = "" }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            val day by remember(listing) { derivedStateOf { listing?.let { l -> val e = l.entries; (minOf(list.firstVisibleItemIndex + e.size - l.rows.size, e.lastIndex) downTo 0).firstNotNullOfOrNull { e[it] as? Listing.Day } } } }
            AnimatedContent(searching, label = "head") { on ->
                if (on) Row(Modifier.fillMaxWidth().height(60.dp).padding(start = 16.dp, end = 12.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
                    Field(text, { text = it }, "Time, note or scramble", Modifier.weight(1f).height(48.dp), focus = true, size = 17.sp, glyph = Glyph.Search); IconKey(Glyph.Close, "Close search") { searching = false; text = "" }
                } else Row(Modifier.fillMaxWidth().height(60.dp).padding(start = Grid.margin, end = 12.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                    val ranged = from != null && to != null && from != to
                    Row(Modifier.weight(1f), Arrangement.spacedBy(9.dp), Alignment.Bottom) {
                        Label(if (fastest) (if (ranged) "${Fmt.date(from)} – ${Fmt.date(to)}" else if (from != null) Fmt.date(from) else "Fastest") else if (listing?.total == 0 && from == null) history.name else Fmt.date(day?.day ?: from), 26.sp, Modifier.weight(1f, fill = false), weight = 700, tight = true)
                        Label(Fmt.count(if (fastest) listing?.total ?: 0 else day?.count ?: 0), 15.sp, Modifier.padding(bottom = 4.dp), color = p.muted)
                    }
                    IconKey(if (from != null) Glyph.Close else Glyph.Calendar, if (from != null) "All dates" else "Dates", color = if (from != null) p.accent else p.muted) { if (from != null) { from = null; to = null } else calendar = true }
                    IconKey(Glyph.Search, "Search") { searching = true }
                }
            }
            val now = listing
            if (now != null && now.total == 0) Box(Modifier.fillMaxSize().padding(bottom = barSpace), Alignment.Center) { Icon(if (history.size == 0) Glyph.Timer else Glyph.Search, size = 56.dp, color = p.faint, weight = 1.2f) }
            else if (now != null) LazyColumn(Modifier.fillMaxSize(), list, PaddingValues(bottom = barSpace)) {
                items(now.rows, { it.key }, { it is Listing.Day }) { entry ->
                    when (entry) {
                        is Listing.Day -> Row(Modifier.fillMaxWidth().padding(horizontal = Grid.margin).padding(top = 30.dp, bottom = 8.dp), Arrangement.spacedBy(9.dp), Alignment.Bottom) { Label(Fmt.date(entry.day), 21.sp, weight = 700); Label(Fmt.count(entry.count), 14.sp, Modifier.padding(bottom = 2.dp), color = p.muted) }
                        is Listing.Item -> {
                            val solve = now.history.solves[entry.at]
                            Entry(solve, (solve.value / now.scale).toFloat(), solve.value < target, solve.value == now.history.profile.best, now.history.standing(solve.value), solve.id in videos, { state.open(Page.SolveDetail(history.id, solve.id)) }) { state.undo.action = app.store.remove(history.id, solve) }
                        }
                    }
                }
            }
        }
        ThumbBar {
            // The goal filter opens its stepper when tapped again.
            TextSegments(listOf("All", "< ${Titles.label(target)}", "+2", "DNF"), filter.ordinal, { if (it == 1 && filter == Filter.Under) goals = true else filter = Filter.entries[it] }, Modifier.weight(1f))
            BarKey(Glyph.Sort, "Fastest first", on = fastest) { fastest = !fastest }
        }
        Sheet(goals, { goals = false }) {
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), Arrangement.Center, Alignment.CenterVertically) {
                fun move(up: Boolean) = app.prefs.update { it.copy(targets = it.targets + (history.id to step(target, up).toFloat())) }
                IconKey(Glyph.Minus, "Lower", size = 30.dp, box = 72.dp) { move(false) }; Box(Modifier.width(150.dp), Alignment.Center) { Label("< ${Titles.label(target)}", 46.sp, weight = 700) }; IconKey(Glyph.Plus, "Raise", size = 30.dp, box = 72.dp) { move(true) }
            }
            Gap(12.dp)
        }
        Sheet(calendar, { calendar = false }) { CalendarPicker(history, from, to) { a, b -> from = a; to = b } }
    }
}

@Composable
private fun LazyItemScope.Entry(solve: Solve, share: Float, under: Boolean, best: Boolean, standing: Double?, video: Boolean, onOpen: () -> Unit, onRemove: () -> Unit) {
    val shift = remember { Animatable(0f) }; val scope = rememberCoroutineScope(); val p = palette
    Box(Modifier.animateItem().fillMaxWidth().height(54.dp)) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = (-shift.value / 160f).coerceIn(0f, 1f) }.padding(end = 26.dp), Alignment.CenterEnd) { Icon(Glyph.Trash, color = p.danger) }
        BoxRow(
            Modifier.graphicsLayer { translationX = shift.value }.background(p.bg).draggable(
                rememberDraggableState { d -> scope.launch { shift.snapTo((shift.value + d).coerceAtMost(0f)) } }, Orientation.Horizontal,
                onDragStopped = { v -> if (shift.value < -300f || (v < -1800 && shift.value < -60f)) { shift.animateTo(-1600f, tween(180)); onRemove() } else shift.animateTo(0f, spring(.8f)) },
            ).press(onClick = onOpen),
        ) {
            Label(Times.format(solve.value) + if (solve.penalty == Penalty.Plus2) "+" else "", 20.sp, Modifier.width(92.dp), mono = true, weight = if (best) 600 else 500, color = if (solve.penalty == Penalty.Dnf) p.muted else p.grade(standing))
            Box(Modifier.weight(1f)) { if (solve.value.isFinite()) Box(Modifier.fillMaxWidth(share.coerceIn(.02f, 1f)).height(8.dp).clip(CircleShape).background(if (under) p.heat[3] else p.faint)) }
            Row(Modifier.width(48.dp), Arrangement.spacedBy(6.dp, Alignment.End)) { if (solve.note.isNotBlank()) Icon(Glyph.Note, size = 17.dp, color = p.muted); if (video) Icon(Glyph.Video, size = 18.dp, color = p.muted) }
        }
    }
}
@Composable private fun BoxRow(modifier: Modifier, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) = Row(modifier.fillMaxWidth().fillMaxHeight().padding(horizontal = Grid.margin), verticalAlignment = Alignment.CenterVertically, content = content)
