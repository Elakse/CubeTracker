package com.elakse.cube.blind

import com.elakse.cube.design.Swap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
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
import com.elakse.cube.core.Blind
import com.elakse.cube.core.Face
import com.elakse.cube.core.Method
import com.elakse.cube.core.Scheme
import com.elakse.cube.core.newId
import com.elakse.cube.cube.CubeNet
import com.elakse.cube.cube.FlatCube
import com.elakse.cube.cube.Orbit
import com.elakse.cube.cube.Pose
import com.elakse.cube.cube.orbit
import com.elakse.cube.cube.pick
import com.elakse.cube.cube.pickNet
import com.elakse.cube.design.BarKey
import com.elakse.cube.design.Field
import com.elakse.cube.design.Glyph
import com.elakse.cube.design.Icon
import com.elakse.cube.design.IconKey
import com.elakse.cube.design.Label
import com.elakse.cube.design.TextSegments
import com.elakse.cube.design.palette
import com.elakse.cube.design.press
import com.elakse.cube.ui.LocalApp
import com.elakse.cube.ui.LocalState
import com.elakse.cube.ui.settings
import com.elakse.cube.ui.workspace

private const val LETTERS = "ABCDEFGHIJKLMNÑOPQRSTUVWXYZ"

/** Writes a lettering scheme on the cube: each letter moves on to the next sticker. An empty id starts a new one. */
@Composable
fun LettersPage(id: String) {
    val app = LocalApp.current; val state = LocalState.current; val settings = settings(); val p = palette; val schemes = workspace().schemes
    val source = schemes.firstOrNull { it.id == id }
    var name by remember { mutableStateOf(source?.name.orEmpty()) }; var method by remember { mutableStateOf(source?.method ?: Method.OldPochmann) }
    var letters by remember { mutableStateOf(source?.letters ?: emptyMap()) }
    var at by remember { mutableStateOf(Blind.lettered.firstOrNull { letters[it].isNullOrBlank() } ?: Blind.lettered.first()) }
    var net by remember { mutableStateOf(false) }; val orbit = remember { Orbit() }
    val (top, front) = hold(settings); val pose = remember(top, front) { Pose(Blind.scrambled("", top, front).at.toList()) }
    val problems = Blind.problems(letters); val ok = problems.isEmpty() && name.isNotBlank() && schemes.none { it.id != id && it.name.equals(name.trim(), true) }
    fun move(by: Int) { val i = Blind.lettered.indexOf(at); at = Blind.lettered[(i + by + Blind.lettered.size) % Blind.lettered.size] }
    fun save() { if (!ok) return; val s = Scheme(source?.id ?: newId(), name.trim(), method, letters, source?.builtin); app.store.saveSchemes(if (source == null) schemes + s else schemes.map { if (it.id == s.id) s else it }); app.prefs.update { it.copy(scheme = s.id) }; state.back() }
    // Bring the sticker being written into view.
    LaunchedEffect(at.take(1)) {
        val (pitch, yaw) = when (Face.valueOf(at.take(1))) { Face.D -> 58f to 0f; Face.L -> 0f to 72f; Face.B -> 0f to -108f; else -> 0f to 0f }
        val y0 = orbit.yaw; val x0 = orbit.pitch; Animatable(0f).animateTo(1f, tween(380)) { orbit.yaw = y0 + (yaw - y0) * value; orbit.pitch = x0 + (pitch - x0) * value }
    }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 6.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            IconKey(Glyph.Close, "Cancel", color = p.ink, onClick = state::back)
            Field(name, { name = it.take(60) }, "Name", Modifier.weight(1f)); BarKey(Glyph.Check, "Save", on = ok, onClick = { save() })
        }
        // A repeated letter shows with a mark until it is unique again.
        val shown = Blind.lettered.associateWith { id2 -> letters[id2]?.takeIf { it.isNotBlank() }?.let { if (id2 in problems) "$it!" else it } ?: "·" }
        Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp), Alignment.Center) {
            Swap(net, Modifier.fillMaxSize(), Alignment.Center) { flat -> if (flat) CubeNet(pose, settings.cube.vivid, Modifier.fillMaxSize().padding(horizontal = 12.dp).orbit(orbit) { pos, size -> pickNet(pos, size)?.name?.takeIf { it in Blind.lettered }?.let { at = it } }, shown, at)
            else FlatCube(pose, settings.cube.vivid, Modifier.fillMaxHeight().aspectRatio(1f, matchHeightConstraintsFirst = true).orbit(orbit) { pos, size -> pick(pos, size, -28f + orbit.pitch, -36f + orbit.yaw)?.name?.takeIf { it in Blind.lettered }?.let { at = it } }, -28f + orbit.pitch, -36f + orbit.yaw, shown, at) }
            IconKey(if (net) Glyph.Cube else Glyph.Net, "Switch view", Modifier.align(Alignment.TopEnd).padding(end = 12.dp)) { net = !net }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            for (corners in listOf(true, false)) Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                val order = Blind.order(if (corners) Blind.Kind.Corner else Blind.Kind.Edge); val n = order.count { !letters[it].isNullOrBlank() }
                CellIcon(corners, if (n == 24 && order.none { it in problems }) p.accent else p.muted, 20.dp); Label("$n/24", 16.sp, weight = 600, color = p.muted)
            }
            IconKey(Glyph.Layers, "Fill from Speffz", size = 22.dp) { letters = Blind.speffz().letters }
            IconKey(Glyph.Reset, "Clear letters", size = 22.dp) { letters = emptyMap(); at = Blind.lettered.first() }
            if (source != null && schemes.size > 1) IconKey(Glyph.Trash, "Delete scheme", size = 22.dp) { app.store.saveSchemes(schemes - source); state.undo.action = { app.store.saveSchemes(schemes) }; state.back() }
        }
        TextSegments(listOf("OP", "M2 / OP", "3-style"), method.ordinal, { method = Method.entries[it] }, Modifier.fillMaxWidth().padding(horizontal = 20.dp))
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            for (row in (LETTERS.map { it.toString() } + "").chunked(7)) Row(Modifier.fillMaxWidth()) {
                for (l in row) Box(Modifier.weight(1f).height(48.dp).press(l.ifEmpty { "Erase" }) { if (l.isEmpty()) { if (letters[at].isNullOrBlank()) move(-1); letters = letters - at } else { letters = letters + (at to l); move(1) } }, Alignment.Center) {
                    if (l.isEmpty()) Icon(Glyph.Erase, color = p.muted) else Label(l, 21.sp, color = if (letters.values.count { it == l } >= 2) p.faint else p.ink)
                }
            }
        }
    }
}
