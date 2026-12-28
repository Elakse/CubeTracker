package com.elakse.cube.train

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.core.AlgCase
import com.elakse.cube.core.AlgSet
import com.elakse.cube.cube.CaseDiagram
import com.elakse.cube.design.BarKey
import com.elakse.cube.design.Glyph
import com.elakse.cube.design.Icon
import com.elakse.cube.design.IconKey
import com.elakse.cube.design.Label
import com.elakse.cube.design.MainKey
import com.elakse.cube.design.Segments
import com.elakse.cube.design.Sheet
import com.elakse.cube.design.ThumbBar
import com.elakse.cube.design.TopShade
import com.elakse.cube.design.barSpace
import com.elakse.cube.design.palette
import com.elakse.cube.design.press
import com.elakse.cube.ui.LocalApp
import com.elakse.cube.ui.LocalState
import com.elakse.cube.ui.Page
import com.elakse.cube.ui.settings
import com.elakse.cube.ui.workspace

/** Every case of a set, a group at a time. Tap to study one, hold to choose which to drill. */
@Composable
fun TrainScreen() {
    val app = LocalApp.current; val state = LocalState.current; val settings = settings(); val sets = workspace().sets
    val set = sets.firstOrNull { it.id == settings.algSet } ?: sets.firstOrNull()
    var chosen by rememberSaveable(set?.id) { mutableStateOf(emptyList<String>()) }
    var editing by remember { mutableStateOf(false) }; var starting by remember { mutableStateOf(false) }
    val picking = chosen.isNotEmpty()
    fun flip(id: String) { chosen = if (id in chosen) chosen - id else chosen + id }
    BackHandler(picking) { chosen = emptyList() }

    Box(Modifier.fillMaxSize()) {
        val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        if (set != null) LazyVerticalGrid(GridCells.Fixed(4), Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp, top + 12.dp, 14.dp, barSpace), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            item("solver", { GridItemSpan(4) }) { SolverRow { state.open(Page.Solver()) } }
            val groups = set.groups.map { g -> g.name to set.cases.filter { it.groupId == g.id } } + ("Other" to set.cases.filter { c -> set.groups.none { it.id == c.groupId } })
            groups.filter { it.second.isNotEmpty() }.forEachIndexed { i, (name, cases) ->
                if (set.groups.isNotEmpty()) item("group $i", { GridItemSpan(4) }) { Label(name, 21.sp, Modifier.padding(start = 10.dp, top = if (i > 0) 34.dp else 14.dp, bottom = 6.dp), weight = 700) }
                items(cases, { it.id }) { case -> CaseCell(case, set.builtin == "oll", case.id in chosen, { flip(case.id) }) { if (picking) flip(case.id) else state.open(Page.Case(set.id, case.id)) } }
            }
        }
        TopShade(true)
        ThumbBar {
            AnimatedContent(picking, Modifier.weight(1f), label = "bar") { on ->
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                    if (on && set != null) {
                        BarKey(Glyph.Close, "Clear") { chosen = emptyList() }
                        BarKey(Glyph.Layers, "Choose all", on = chosen.size == set.cases.size) { chosen = if (chosen.size == set.cases.size) emptyList() else set.cases.map { it.id } }
                        MainKey("Train ${chosen.size}", { starting = true }, Modifier.weight(1f)) { ink -> Icon(Glyph.Play, color = ink); Label("${chosen.size}", 20.sp, weight = 700, color = ink) }
                    } else {
                        SetBar(sets, set, { app.prefs.update { s -> s.copy(algSet = it.id) } }, { editing = true }, Modifier.weight(1f))
                        BarKey(Glyph.Blind, "Blind") { state.open(Page.Blind) }
                    }
                }
            }
        }
        SetSheet(editing, set) { editing = false }
        RoundSheet(starting, chosen.size, { starting = false }) { starting = false; if (set != null) state.open(Page.Round(set.id, chosen)) }
    }
}

/** The sets side by side; the last cell manages them. */
@Composable
private fun SetBar(sets: List<AlgSet>, active: AlgSet?, onPick: (AlgSet) -> Unit, onEdit: () -> Unit, modifier: Modifier) {
    val options: List<AlgSet?> = sets.take(3).let { if (active != null && active !in it) it.take(2) + active else it } + null
    Segments(options, active, { if (it == null) onEdit() else onPick(it) }, modifier, { it?.name ?: "Edit sets" }) { s, color -> if (s == null) Icon(Glyph.Edit, size = 21.dp, color = color) else Label(s.name, 16.sp, weight = 600, color = color) }
}

/** The way in for someone with a scrambled cube in their hands. */
@Composable
private fun SolverRow(onClick: () -> Unit) = Row(Modifier.fillMaxWidth().height(64.dp).press("Solve my cube", onClick = onClick).padding(horizontal = 10.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
    Icon(Glyph.Scan, size = 32.dp, color = palette.accent); Label("Solve my cube", 21.sp, Modifier.weight(1f), weight = 700); Icon(Glyph.Next, size = 20.dp, color = palette.muted)
}

@Composable
private fun CaseCell(case: AlgCase, topOnly: Boolean, on: Boolean, onLong: () -> Unit, onClick: () -> Unit) {
    val p = palette; val look = settings().cube
    val back by animateColorAsState(if (on) p.soft else Color.Transparent, label = "case")
    Column(Modifier.press(case.name, onLong = onLong, onClick = onClick).clip(RoundedCornerShape(24.dp)).background(back).padding(top = 12.dp, bottom = 10.dp), Arrangement.spacedBy(7.dp), Alignment.CenterHorizontally) {
        CaseDiagram(case.favorite.moves, topOnly, look.vivid, Modifier.fillMaxWidth(.78f).aspectRatio(1f), look.cross)
        Label(case.name, 15.sp, Modifier.fillMaxWidth(), weight = 600, color = if (on) p.accent else p.ink, align = TextAlign.Center)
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
