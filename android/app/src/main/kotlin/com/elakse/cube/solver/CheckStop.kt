package com.elakse.cube.solver

import com.elakse.cube.design.Reveal
import com.elakse.cube.design.Swap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.blind.Swatch
import com.elakse.cube.core.Face
import com.elakse.cube.core.Reading
import com.elakse.cube.core.Spot
import com.elakse.cube.cube.CubeMarks
import com.elakse.cube.cube.CubePicture
import com.elakse.cube.cube.Orbit
import com.elakse.cube.cube.Pose
import com.elakse.cube.cube.Stickers
import com.elakse.cube.cube.lens
import com.elakse.cube.cube.orbit
import com.elakse.cube.cube.pick
import com.elakse.cube.design.BarKey
import com.elakse.cube.design.Glyph
import com.elakse.cube.design.Icon
import com.elakse.cube.design.IconKey
import com.elakse.cube.design.Label
import com.elakse.cube.design.MainKey
import com.elakse.cube.design.TopRow
import com.elakse.cube.design.palette
import com.elakse.cube.ui.settings

/** The cube as it was understood, drawn as the one chosen in Appearance, to compare with the real one. Any sticker can be put right with two taps. */
@Composable
fun CheckStop(cube: RealCube) {
    val p = palette; val orbit = remember { Orbit(free = true) }; val look = settings().cube.copy(shadow = false)
    var chosen by remember { mutableStateOf<Spot?>(null) }
    val fault = cube.fault
    // A question mark goes on what cannot be right, or on what was hard to see.
    val odd = (fault as? Reading.Fault.Piece)?.spots ?: cube.doubt
    val (title, line) = when (fault) {
        null -> "Is this your cube?" to "Spin it and compare. Tap a sticker to fix it."
        is Reading.Fault.Count -> "${fault.count} ${Reading.NAMES[fault.face]} ${if (fault.count == 1) "sticker" else "stickers"}" to "There should be 9. Tap a wrong one to fix it."
        is Reading.Fault.Piece -> "Something is off" to "Look at the ones with a ? and tap to fix them."
        Reading.Fault.Forced -> "This cube can't be solved" to "If every colour here is right, a piece was put in wrong. Take one corner or edge out and put it back the other way."
    }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        TopRow("", cube::rescan) { IconKey(Glyph.Scan, "Scan again") { cube.rescan() } }
        Column(Modifier.fillMaxWidth().height(112.dp).padding(horizontal = 24.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
            Swap(title to line, at = Alignment.TopCenter) { (name, more) -> Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) { Label(name, 28.sp, weight = 700, align = TextAlign.Center); Label(more, 16.sp, color = p.muted, lines = 3, align = TextAlign.Center, height = 21.sp) } }
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(8.dp).orbit(orbit) { at, size -> chosen = lens(look, orbit, size).pick(at)?.takeIf { it.cell != 4 && it != chosen } }) {
            CubePicture(remember(cube.faces) { Pose(cube.faces) }, look, orbit, Modifier.fillMaxSize())
            CubeMarks(cube.faces, { lens(look, orbit, it) }, odd.associate { Spot.all[it].name to "?" }, chosen?.name, Modifier.fillMaxSize())
        }
        // The colours wait in their place, so nothing jumps when a sticker is chosen.
        Box(Modifier.fillMaxWidth().height(64.dp)) { Reveal(chosen != null) { Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 24.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            // While they leave, they are still those of the sticker they belonged to.
            var last by remember { mutableStateOf(chosen) }; if (chosen != null) last = chosen; val now = last
            if (now != null) for (f in listOf(Face.U, Face.D, Face.F, Face.B, Face.R, Face.L)) Swatch(Stickers.of(look.vivid).getValue(f), cube.faces[now.index] == f, Reading.NAMES.getValue(f), size = 38.dp) { cube.paint(now.index, f); chosen = null }
        } } }
        Swap(fault == null) { good -> Row(Modifier.fillMaxWidth().padding(20.dp), Arrangement.spacedBy(8.dp)) {
            if (good) MainKey("Yes, solve it", { cube.stop = Stop.Guide }, Modifier.weight(1f)) { ink -> Icon(Glyph.Check, color = ink, weight = 2.4f); Label("Yes, solve it", 18.sp, weight = 700, color = ink) }
            else { Box(Modifier.weight(1f)); BarKey(Glyph.Scan, "Scan again") { cube.rescan() } }
        } }
    }
}
