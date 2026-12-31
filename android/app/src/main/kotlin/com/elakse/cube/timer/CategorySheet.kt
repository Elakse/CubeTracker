package com.elakse.cube.timer

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.heightIn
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
import com.elakse.cube.core.Kind
import com.elakse.cube.core.Puzzle
import com.elakse.cube.data.History
import com.elakse.cube.design.BarKey
import com.elakse.cube.design.Field
import com.elakse.cube.design.Fmt
import com.elakse.cube.design.Gap
import com.elakse.cube.design.Glyph
import com.elakse.cube.design.Grid
import com.elakse.cube.design.Icon
import com.elakse.cube.design.IconKey
import com.elakse.cube.design.Label
import com.elakse.cube.design.Segments
import com.elakse.cube.design.Sheet
import com.elakse.cube.design.palette
import com.elakse.cube.design.press
import com.elakse.cube.feel.Cue
import com.elakse.cube.feel.LocalFeel
import com.elakse.cube.ui.LocalApp
import com.elakse.cube.ui.LocalState
import com.elakse.cube.ui.workspace

/** What marks a library whose solves are virtual: made on this phone or on the computer. */
val Kind.glyph get() = when (this) { Kind.Physical -> Glyph.Timer; Kind.Phone -> Glyph.Cube; Kind.Computer -> Glyph.System }

/** Choose what to solve: the virtual cube, always there, or a library. Hold a library to edit it. */
@Composable
fun CategorySheet() {
    val app = LocalApp.current; val state = LocalState.current; val space = workspace(); val feel = LocalFeel.current
    /** Null while choosing, empty for a new one, otherwise the id being edited. */
    var editing by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(state.categories) { if (state.categories) editing = null }
    fun close() { state.categories = false }
    Sheet(state.categories, { close() }) {
        AnimatedContent(editing, label = "categories") { id ->
            if (id == null) Column {
                val (own, rest) = space.histories.partition { it.kind == Kind.Phone }
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 460.dp)) {
                    items(own, { it.id }) { h -> Choice(h, h.id == space.active?.id, null) { app.store.select(h.id); close() } }
                    item { Gap(18.dp) }
                    items(rest, { it.id }) { h -> Choice(h, h.id == space.active?.id, { editing = h.id }) { app.store.select(h.id); close() } }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), Arrangement.SpaceBetween) {
                    IconKey(Glyph.Plus, "New library", size = 26.dp) { editing = "" }
                    if (space.active != null && space.active.kind != Kind.Phone) IconKey(Glyph.Edit, "Edit library") { editing = space.active.id }
                }
            } else Column(Modifier.padding(horizontal = 20.dp), Arrangement.spacedBy(10.dp)) {
                val old = space.histories.firstOrNull { it.id == id }
                var name by remember { mutableStateOf(old?.name.orEmpty()) }
                // Until a cube is chosen, it is the one the name speaks of.
                var chosen by remember { mutableStateOf(old?.puzzle) }; val puzzle = chosen ?: Puzzle.named(name)
                fun taken(name: String) = space.histories.any { it.id != id && it.name.equals(name.trim(), true) }
                // Without a name it takes its cube's: "4x4", then "4x4 2".
                val given = if (old != null) old.name else generateSequence(1) { it + 1 }.map { if (it == 1) puzzle.label else "${puzzle.label} $it" }.first { !taken(it) }
                val title = name.ifBlank { given }; val valid = !taken(title)
                fun save() { if (!valid) { feel.play(Cue.Mistake); return }; if (old == null) app.store.createCategory(title, puzzle) else app.store.renameCategory(old.id, title); if (old == null) close() else editing = null }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    Field(name, { name = it.take(40) }, given, Modifier.weight(1f), focus = true, onDone = { save() })
                    if (old != null && (old.kind == Kind.Computer || space.histories.count { it.kind == Kind.Physical } > 1)) BarKey(Glyph.Trash, "Delete library") { state.undo.action = app.store.removeCategory(old.id); close() }
                    BarKey(Glyph.Check, "Save", on = valid, onClick = { save() })
                }
                if (!valid) Label("There is one with this name", 15.sp, Modifier.padding(start = 16.dp), color = palette.trend)
                // The cube is chosen once: its solves would make no sense on another.
                if (old == null) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                    Icon(Glyph.Cube, Modifier.padding(start = 16.dp), 22.dp, palette.muted)
                    Segments(Puzzle.entries, puzzle, { chosen = it }, Modifier.weight(1f), { it.label }) { p, color -> Label(p.label, 16.sp, weight = 600, color = color) }
                }
                Gap(0.dp)
            }
        }
    }
}

@Composable
private fun Choice(h: History, on: Boolean, onLong: (() -> Unit)?, onClick: () -> Unit) =
    Row(Modifier.fillMaxWidth().height(62.dp).press(onLong = onLong, onClick = onClick).padding(horizontal = Grid.margin), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        val color = if (on) palette.accent else palette.ink
        if (h.kind.virtual) Icon(h.kind.glyph, size = 26.dp, color = if (on) color else palette.muted)
        Label(h.name, 28.sp, Modifier.weight(1f), weight = 700, color = color); Label(Fmt.count(h.size), 16.sp, color = palette.muted)
    }
