package com.elakse.cube.train

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.core.Alg
import com.elakse.cube.core.AlgCase
import com.elakse.cube.core.AlgGroup
import com.elakse.cube.core.AlgSet
import com.elakse.cube.core.CaseAlg
import com.elakse.cube.core.Trainer
import com.elakse.cube.core.newId
import com.elakse.cube.data.Store
import com.elakse.cube.design.BarKey
import com.elakse.cube.design.Field
import com.elakse.cube.design.Gap
import com.elakse.cube.design.Glyph
import com.elakse.cube.design.Grid
import com.elakse.cube.design.IconKey
import com.elakse.cube.design.Label
import com.elakse.cube.design.Sheet
import com.elakse.cube.design.SheetRow
import com.elakse.cube.design.palette
import com.elakse.cube.design.press
import com.elakse.cube.ui.LocalApp
import com.elakse.cube.ui.LocalState
import com.elakse.cube.ui.workspace

fun Store.updateCase(set: String, case: String, block: (AlgCase) -> AlgCase) = updateSet(set) { s -> s.copy(cases = s.cases.map { if (it.id == case) block(it) else it }) }
/** Replaces every set and hands back the way to undo it. */
private fun Store.swapSets(next: List<AlgSet>): () -> Unit { val before = state.value.sets; saveSets(next); return { saveSets(before) } }

private enum class Step { Sets, NewSet, Rename, NewCase, NewGroup, Groups }

/** Everything that changes a set: choose, add, rename or remove sets, groups and cases. */
@Composable
fun SetSheet(open: Boolean, active: AlgSet?, onClose: () -> Unit) {
    val app = LocalApp.current; val state = LocalState.current; val sets = workspace().sets; val p = palette
    var step by remember { mutableStateOf(Step.Sets) }
    LaunchedEffect(open) { if (open) step = Step.Sets }
    Sheet(open, onClose) {
        when (step) {
            Step.Sets -> {
                val missing = Trainer.builtinKeys - sets.mapNotNull { it.builtin }.toSet()
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 300.dp)) {
                    items(sets, { it.id }) { s ->
                        SheetRow(s.name, { app.prefs.update { it.copy(algSet = s.id) }; onClose() }, on = s.id == active?.id) { Label("${s.cases.size}", 15.sp, color = p.muted) }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), Arrangement.SpaceBetween) {
                    IconKey(Glyph.Plus, "New set") { step = Step.NewSet }
                    if (active != null) {
                        IconKey(Glyph.Cube, "New case") { step = Step.NewCase }; IconKey(Glyph.Layers, "Groups") { step = Step.Groups }; IconKey(Glyph.Edit, "Rename set") { step = Step.Rename }
                        IconKey(Glyph.Trash, "Delete set") { state.undo.action = app.store.swapSets(sets - active); onClose() }
                    }
                    if (missing.isNotEmpty()) IconKey(Glyph.Reset, "Restore built-in sets") {
                        app.store.saveSets(sets + Trainer.builtin(missing))
                        onClose()
                    }
                }
            }
            Step.NewSet -> NameField("", "Set", { n -> sets.none { it.name.equals(n, true) } }) { n -> val s = AlgSet(newId(), n, emptyList(), emptyList()); app.store.saveSets(sets + s); app.prefs.update { it.copy(algSet = s.id) }; onClose() }
            Step.Rename -> NameField(active!!.name, "Set", { n -> sets.none { it.id != active.id && it.name.equals(n, true) } }) { n -> app.store.updateSet(active.id) { it.copy(name = n) }; onClose() }
            Step.NewGroup -> NameField("", "Group", { n -> active!!.groups.none { it.name.equals(n, true) } }) { n -> app.store.updateSet(active!!.id) { it.copy(groups = it.groups + AlgGroup(newId(), n)) }; step = Step.Groups }
            Step.Groups -> {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 340.dp)) {
                    items(active!!.groups, { it.id }) { g ->
                        Row(Modifier.fillMaxWidth().height(54.dp).padding(start = Grid.margin, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Label(g.name, 18.sp, Modifier.weight(1f), weight = 600)
                            // Its cases stay, without a group.
                            IconKey(Glyph.Trash, "Delete group", size = 21.dp) { state.undo.action = app.store.swapSets(sets.map { s -> if (s.id != active.id) s else s.copy(groups = s.groups - g, cases = s.cases.map { if (it.groupId == g.id) it.copy(groupId = null) else it }) }) }
                        }
                    }
                }
                IconKey(Glyph.Plus, "New group", Modifier.padding(horizontal = 12.dp)) { step = Step.NewGroup }
            }
            Step.NewCase -> CaseFields(active!!, null) { name, group, moves ->
                val alg = CaseAlg(newId(), moves); app.store.updateSet(active.id) { it.copy(cases = it.cases + AlgCase(newId(), name, group, alg.id, listOf(alg))) }; onClose()
            }
        }
    }
}

@Composable
private fun NameField(value: String, hint: String, free: (String) -> Boolean, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf(value) }; val ok = name.isNotBlank() && free(name.trim())
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Field(name, { name = it.take(60) }, hint, Modifier.weight(1f), focus = true, onDone = { if (ok) onSave(name.trim()) }); BarKey(Glyph.Check, "Save", on = ok) { if (ok) onSave(name.trim()) }
    }
}

/** Name, group and, for a new case, its first algorithm. */
@Composable
fun CaseFields(set: AlgSet, case: AlgCase?, onSave: (String, String?, String) -> Unit) {
    var name by remember { mutableStateOf(case?.name.orEmpty()) }; var moves by remember { mutableStateOf("") }; var group by remember { mutableStateOf(case?.groupId ?: set.groups.lastOrNull()?.id.takeIf { case == null }) }
    val written = case != null || (moves.isNotBlank() && Alg.valid(moves.trim())); val ok = name.isNotBlank() && written && set.cases.none { it.id != case?.id && it.name.equals(name.trim(), true) }
    Column(Modifier.padding(horizontal = 20.dp), Arrangement.spacedBy(10.dp)) {
        Field(name, { name = it.take(60) }, "Case", Modifier.fillMaxWidth(), focus = true)
        if (case == null) Field(moves, { moves = it }, "R U R' U'", Modifier.fillMaxWidth(), mono = true)
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), Arrangement.spacedBy(20.dp)) {
                for (g in set.groups) Label(g.name, 16.sp, Modifier.press { group = if (group == g.id) null else g.id }.padding(vertical = 14.dp), weight = 600, color = if (g.id == group) palette.accent else palette.muted)
            }
            BarKey(Glyph.Check, "Save", on = ok) { if (ok) onSave(name.trim(), group, moves.trim()) }
        }
    }
}
