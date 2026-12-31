package com.elakse.cube.train

import com.elakse.cube.design.Swap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.core.Alg
import com.elakse.cube.core.CaseAlg
import com.elakse.cube.core.CaseStats
import com.elakse.cube.core.Times
import com.elakse.cube.core.Trainer
import com.elakse.cube.core.newId
import com.elakse.cube.cube.Cross
import com.elakse.cube.cube.Drive
import com.elakse.cube.cube.Fill
import com.elakse.cube.cube.MoveGrid
import com.elakse.cube.cube.Orbit
import com.elakse.cube.cube.PlayKey
import com.elakse.cube.cube.PlayerCube
import com.elakse.cube.cube.orbit
import com.elakse.cube.cube.rememberPlayer
import com.elakse.cube.design.BarKey
import com.elakse.cube.design.Field
import com.elakse.cube.design.Fmt
import com.elakse.cube.design.Glyph
import com.elakse.cube.design.Grid
import com.elakse.cube.design.IconKey
import com.elakse.cube.design.Label
import com.elakse.cube.design.Sheet
import com.elakse.cube.design.TopRow
import com.elakse.cube.design.palette
import com.elakse.cube.design.press
import com.elakse.cube.feel.Cue
import com.elakse.cube.ui.LocalApp
import com.elakse.cube.ui.LocalState
import com.elakse.cube.ui.settings
import com.elakse.cube.ui.workspace

/** One case: its algorithms played on the cube, and how it has been going. */
@Composable
fun CasePage(setId: String, id: String) {
    val app = LocalApp.current; val state = LocalState.current; val settings = settings(); val p = palette
    val set = workspace().sets.firstOrNull { it.id == setId }; val case = set?.cases?.firstOrNull { it.id == id }
    if (set == null || case == null) { LaunchedEffect(Unit) { state.back() }; return }
    var picked by remember(id) { mutableStateOf(case.favorite.id) }; val alg = case.algs.firstOrNull { it.id == picked } ?: case.favorite
    var editing by remember { mutableStateOf(false) }; var adding by remember { mutableStateOf(false) }
    val player = rememberPlayer(listOf(Cross.turns[settings.cube.cross].orEmpty(), Alg.setup(alg.moves)).joinToString(" ").trim(), listOf(Alg.hold(alg.moves), alg.moves).filter { it.isNotEmpty() }.joinToString(" "))
    val orbit = remember { Orbit() }
    Drive(player) { 2.6f * settings.speed }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        TopRow(case.name, state::back, Glyph.Down) { IconKey(Glyph.Edit, "Edit case", size = 22.dp) { editing = true } }
        // The cube keeps its size whatever the case has below; a long list scrolls in what is left.
        Box(Modifier.height(minOf(Fill.watched, (LocalConfiguration.current.screenHeightDp * .36f).dp)).fillMaxWidth(), Alignment.Center) { PlayerCube(player, settings.cube, orbit, Modifier.fillMaxHeight().aspectRatio(1f, matchHeightConstraintsFirst = true).orbit(orbit)) }
        MoveGrid(player, Modifier.padding(horizontal = 24.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 48.dp, vertical = 14.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            val speeds = listOf(.5f, 1f, 2f)
            Box(Modifier.size(56.dp).press("Speed", cue = Cue.Select) { app.prefs.update { it.copy(speed = speeds[(speeds.indexOf(it.speed) + 1) % 3]) } }, Alignment.Center) { Swap(settings.speed, at = Alignment.Center) { Label(when (it) { .5f -> "½×"; 2f -> "2×"; else -> "1×" }, 18.sp, weight = 600, color = p.muted) } }
            PlayKey(player)
            IconKey(Glyph.Reset, "Again", box = 56.dp) { player.restart() }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(start = 12.dp, end = 12.dp)) {
            items(case.algs, { it.id }) { a ->
                val on = a.id == alg.id; val star = a.id == case.favorite.id
                Row(Modifier.animateItem().fillMaxWidth().heightIn(min = 48.dp).press(onLong = if (case.algs.size > 1) ({ val before = case; app.store.updateCase(setId, id) { c -> val left = c.algs - a; c.copy(algs = left, favoriteId = if (star) left.first().id else c.favoriteId) }; state.undo.action = { app.store.updateCase(setId, id) { before.copy(stats = it.stats) } } }) else null) { picked = a.id }, verticalAlignment = Alignment.CenterVertically) {
                    IconKey(Glyph.Star, "Favourite", color = if (star) p.accent else p.faint, size = 20.dp, box = 44.dp, fill = star) { app.store.updateCase(setId, id) { it.copy(favoriteId = a.id) }; picked = a.id }
                    Label(a.moves, 15.sp, Modifier.weight(1f).padding(end = 10.dp), mono = true, color = if (on) p.ink else p.muted, lines = 2, height = 20.sp)
                }
            }
            item { IconKey(Glyph.Plus, "Add algorithm", size = 21.dp, box = 44.dp) { adding = true } }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = Grid.margin).padding(top = 14.dp, bottom = 18.dp)) {
            Number(Times.format(case.stats.best), "best", if (case.stats.best == null) p.faint else p.accent); Number(Times.format(case.stats.mean), "mean", if (case.stats.mean == null) p.faint else p.ink); Number(Fmt.count(case.stats.attempts), "solves", p.ink)
        }
    }
    Sheet(editing, { editing = false }) {
        CaseFields(set, case) { name, group, _ -> app.store.updateCase(setId, id) { it.copy(name = name, groupId = group) }; editing = false }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), Arrangement.SpaceBetween) {
            IconKey(Glyph.Trash, "Delete case") { val before = app.store.state.value.sets; app.store.updateSet(setId) { s -> s.copy(cases = s.cases.filter { it.id != id }) }; state.undo.action = { app.store.saveSets(before) }; editing = false; state.back() }
            if (case.stats.attempts > 0) IconKey(Glyph.Reset, "Clear times") { val was = case.stats; app.store.updateCase(setId, id) { it.copy(stats = CaseStats()) }; state.undo.action = { app.store.updateCase(setId, id) { it.copy(stats = was) } }; editing = false }
        }
    }
    Sheet(adding, { adding = false }) {
        var text by remember { mutableStateOf("") }; var wrong by remember { mutableStateOf("") }
        fun save() { when (Trainer.reject(case, text)) {
            Trainer.Rejected.Notation -> wrong = "Check the notation"; Trainer.Rejected.OtherCase -> wrong = "That solves another case"; Trainer.Rejected.Repeated -> wrong = "Already here"
            null -> { val a = CaseAlg(newId(), text.trim().replace(Regex("[()]"), "").replace(Regex("\\s+"), " ")); app.store.updateCase(setId, id) { it.copy(algs = it.algs + a) }; picked = a.id; adding = false }
        } }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) { Field(text, { text = it; wrong = "" }, "R U R' U'", Modifier.weight(1f), focus = true, mono = true, onDone = { save() }); BarKey(Glyph.Check, "Save", on = text.isNotBlank(), onClick = { save() }) }
        Box(Modifier.height(30.dp).padding(horizontal = 36.dp), Alignment.CenterStart) { Swap(wrong) { Label(it, 15.sp, weight = 600, color = p.danger) } }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.Number(value: String, name: String, color: Color) = Column(Modifier.weight(1f), Arrangement.spacedBy(1.dp), Alignment.CenterHorizontally) { Label(value, 24.sp, weight = 600, color = color, tight = true); Label(name, 13.sp, color = palette.muted) }
