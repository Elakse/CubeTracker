package com.elakse.cube.solves

import com.elakse.cube.design.Swap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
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
import com.elakse.cube.ui.Tab
import com.elakse.cube.ui.settings
import com.elakse.cube.ui.workspace
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Every solve of the category, newest first. Hold one to choose it and drag on to choose more ([Selection]): a sideways swipe belongs to the tabs. */
@Composable
fun SolvesScreen() {
    val app = LocalApp.current; val state = LocalState.current; val settings = settings(); val history = workspace().active ?: return
    var filter by rememberSaveable { mutableStateOf(Filter.All) }; var fastest by rememberSaveable { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }; var text by rememberSaveable { mutableStateOf("") }
    var from by remember { mutableStateOf<LocalDate?>(null) }; var to by remember { mutableStateOf<LocalDate?>(null) }
    var calendar by remember { mutableStateOf(false) }; var goals by remember { mutableStateOf(false) }
    var noting by remember { mutableStateOf<Solve?>(null) }; var removing by remember { mutableStateOf(false) }; val chosen = remember(history.id) { Selection() }
    val target = goal(settings.targets, history)
    val query = Query(filter, target, fastest, if (searching) text else "", from, to)
    val listing by produceState<Listing?>(null, history, query) { value = withContext(Dispatchers.Default) { Listing(history, query) } }
    val list = rememberLazyListState(); val p = palette; val videos by app.videos.ids.collectAsState()
    LaunchedEffect(query.copy(goal = 0.0)) { chosen.clear(); if (listing != null) list.scrollToItem(0) }
    BackHandler(searching) { searching = false; text = "" }
    BackHandler(chosen.on) { chosen.clear() }
    LaunchedEffect(state.tab) { if (state.tab != Tab.Solves) chosen.clear() }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            val day by remember(listing) { derivedStateOf { listing?.let { l -> val e = l.entries; (minOf(list.firstVisibleItemIndex + e.size - l.rows.size, e.lastIndex) downTo 0).firstNotNullOfOrNull { e[it] as? Listing.Day } } } }
            Swap(searching) { on ->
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
            // The first look at the times, and the change between some and none.
            Swap(if (now == null) 0 else if (now.total == 0) 1 else 2) { which ->
            if (which == 1) Box(Modifier.fillMaxSize().padding(bottom = barSpace), Alignment.Center) { Icon(if (history.size == 0) Glyph.Timer else Glyph.Search, size = 56.dp, color = p.faint, weight = 1.2f) }
            else if (which == 2 && now != null) LazyColumn(Modifier.fillMaxSize().paints(chosen, list, now.rows), list, PaddingValues(bottom = barSpace)) {
                items(now.rows, { it.key }, { it is Listing.Day }) { entry ->
                    when (entry) {
                        is Listing.Day -> Row(Modifier.fillMaxWidth().padding(horizontal = Grid.margin).padding(top = 30.dp, bottom = 8.dp), Arrangement.spacedBy(9.dp), Alignment.Bottom) { Label(Fmt.date(entry.day), 21.sp, weight = 700); Label(Fmt.count(entry.count), 14.sp, Modifier.padding(bottom = 2.dp), color = p.muted) }
                        is Listing.Item -> {
                            val solve = now.history.solves[entry.at]
                            Entry(solve, (solve.value / now.scale).toFloat(), solve.value == now.history.profile.best, now.history.standing(solve.value), solve.id in videos, solve.id in chosen.ids, { if (chosen.on) chosen.flip(solve.id) else state.open(Page.SolveDetail(history.id, solve.id)) }) { if (chosen.on) chosen.flip(solve.id) else noting = solve }
                        }
                    }
                }
            }
            }
        }
        ThumbBar {
            Swap(chosen.on, Modifier.weight(1f)) { on -> Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                if (on) {
                    // While it leaves there is nothing chosen any more: it goes on saying what it said.
                    var said by remember { mutableStateOf(chosen.ids.size) }; if (chosen.ids.isNotEmpty()) said = chosen.ids.size
                    BarKey(Glyph.Close, "Cancel") { chosen.clear() }
                    Box(Modifier.weight(1f).height(Grid.bar), Alignment.Center) { Label(counted(said), 18.sp, weight = 700) }
                    BarKey(Glyph.Trash, "Delete", on = true) { removing = true }
                } else {
                    // The goal filter opens its stepper when tapped again.
                    TextSegments(listOf("All", "< ${Titles.label(target)}", "+2", "DNF"), filter.ordinal, { if (it == 1 && filter == Filter.Under) goals = true else filter = Filter.entries[it] }, Modifier.weight(1f))
                    BarKey(Glyph.Sort, "Fastest first", on = fastest) { fastest = !fastest }
                }
            } }
        }
        Sheet(goals, { goals = false }) {
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), Arrangement.Center, Alignment.CenterVertically) {
                fun move(up: Boolean) = app.prefs.update { it.copy(targets = it.targets + (history.id to step(target, up).toFloat())) }
                IconKey(Glyph.Minus, "Lower", size = 30.dp, box = 72.dp) { move(false) }; Box(Modifier.width(150.dp), Alignment.Center) { Label("< ${Titles.label(target)}", 46.sp, weight = 700) }; IconKey(Glyph.Plus, "Raise", size = 30.dp, box = 72.dp) { move(true) }
            }
            Gap(12.dp)
        }
        RemoveSheet(if (removing) history.solves.filter { it.id in chosen.ids }.asReversed() else null, { removing = false }) { state.undo.action = app.store.remove(history.id, history.solves.filter { it.id in chosen.ids }); chosen.clear() }
        NoteSheet(noting, { noting = null }) { app.store.replace(history.id, it) }
        Sheet(calendar, { calendar = false }) { CalendarPicker(history, from, to) { a, b -> from = a; to = b } }
    }
}

@Composable
private fun LazyItemScope.Entry(solve: Solve, share: Float, best: Boolean, standing: Double?, video: Boolean, chosen: Boolean, onOpen: () -> Unit, onNote: () -> Unit) {
    val p = palette; val ground by animateColorAsState(if (chosen) p.accent.copy(alpha = .18f) else p.accent.copy(alpha = 0f), label = "chosen")
    // Holding is the list's (see paints); the empty onLong keeps the row from taking it for a tap as well.
    Box(Modifier.animateItem().fillMaxWidth().height(54.dp).background(ground).semantics { selected = chosen }) {
        BoxRow(Modifier.press(onLong = {}, onClick = onOpen)) {
            Label(Times.format(solve.value) + if (solve.penalty == Penalty.Plus2) "+" else "", 20.sp, Modifier.width(92.dp), mono = true, weight = if (best) 600 else 500, color = if (solve.penalty == Penalty.Dnf) p.muted else p.grade(standing))
            Box(Modifier.weight(1f)) { if (solve.value.isFinite()) Box(Modifier.fillMaxWidth(share.coerceIn(.02f, 1f)).height(8.dp).clip(CircleShape).background(p.grade(standing).copy(alpha = .36f))) }
            Box(Modifier.width(52.dp), Alignment.CenterEnd) { if (video) Icon(Glyph.Video, Modifier.padding(end = 32.dp), size = 18.dp, color = p.muted) }
        }
        // The note is written from here: a whisper while there is none.
        Box(Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(NOTE).press("Note", onLong = {}, onClick = onNote), Alignment.Center) { Icon(Glyph.Note, size = 18.dp, color = if (solve.note.isBlank()) p.faint else p.accent) }
    }
}
/** How much of a row, from its right edge, is for the note. */
private val NOTE = 66.dp

@Composable private fun BoxRow(modifier: Modifier, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) = Row(modifier.fillMaxWidth().fillMaxHeight().padding(horizontal = Grid.margin), verticalAlignment = Alignment.CenterVertically, content = content)
