package com.elakse.cube.solves

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.core.Penalty
import com.elakse.cube.core.Solve
import com.elakse.cube.core.Times
import com.elakse.cube.design.BarKey
import com.elakse.cube.design.Field
import com.elakse.cube.design.Gap
import com.elakse.cube.design.Glyph
import com.elakse.cube.design.Label
import com.elakse.cube.design.Sheet
import com.elakse.cube.design.palette

/** Writes the note of [solve], wherever it is being looked at. Null keeps the sheet away. */
@Composable
fun NoteSheet(solve: Solve?, onClose: () -> Unit, onSave: (Solve) -> Unit) {
    // The sheet still shows it while it slides out.
    var shown by remember { mutableStateOf(solve) }
    if (solve != null) shown = solve
    Sheet(solve != null, onClose) {
        val s = shown ?: return@Sheet
        var text by remember(s.id) { mutableStateOf(s.note) }
        Column(Modifier.padding(horizontal = 20.dp)) {
            Field(text, { text = it.take(LONGEST) }, "Note", Modifier.fillMaxWidth(), focus = true, lines = 6)
            Gap(10.dp)
            Row(Modifier.fillMaxWidth().padding(start = 16.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Label(Times.format(s.value) + if (s.penalty == Penalty.Plus2) "+" else "", 20.sp, weight = 600, color = palette.muted)
                BarKey(Glyph.Check, "Save", on = true) { onSave(s.copy(note = text.trim())); onClose() }
            }
        }
    }
}

private const val LONGEST = 2000
