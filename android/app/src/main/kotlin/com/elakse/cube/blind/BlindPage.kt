package com.elakse.cube.blind

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateDpAsState
import com.elakse.cube.design.Unfold
import com.elakse.cube.design.Reveal
import com.elakse.cube.design.Swap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.core.Blind
import com.elakse.cube.core.Cube
import com.elakse.cube.core.Face
import com.elakse.cube.core.Scheme
import com.elakse.cube.cube.Cross
import com.elakse.cube.cube.FlatCube
import com.elakse.cube.cube.Orbit
import com.elakse.cube.cube.Pose
import com.elakse.cube.cube.Stickers
import com.elakse.cube.cube.orbit
import com.elakse.cube.data.Settings
import com.elakse.cube.design.Glyph
import com.elakse.cube.design.Icon
import com.elakse.cube.design.IconKey
import com.elakse.cube.design.Label
import com.elakse.cube.design.Sheet
import com.elakse.cube.design.SheetRow
import com.elakse.cube.design.palette
import com.elakse.cube.design.press
import com.elakse.cube.feel.Cue
import com.elakse.cube.feel.LocalFeel
import com.elakse.cube.timer.ScrambleText
import com.elakse.cube.ui.LocalApp
import com.elakse.cube.ui.LocalState
import com.elakse.cube.ui.Page
import com.elakse.cube.ui.settings
import com.elakse.cube.ui.workspace
import kotlin.math.hypot
import kotlinx.coroutines.launch

private val OPPOSITE = mapOf(Face.U to Face.D, Face.D to Face.U, Face.F to Face.B, Face.B to Face.F, Face.L to Face.R, Face.R to Face.L)

/** How the cube is held: the cross colour from Appearance stays below; only the front is chosen here. */
fun hold(settings: Settings): Pair<Face, Face> {
    val cross = Face.valueOf(settings.cube.cross); val top = OPPOSITE.getValue(cross)
    val saved = settings.blindFront?.let(Face::valueOf)?.takeIf { it != top && it != cross }
    return top to (saved ?: Cube().apply(Cross.turns[settings.cube.cross].orEmpty()).colour(Face.F.ordinal * 9 + 4))
}

/** Memo practice: write the letters, then see whether they solve the cube. */
@Composable
fun BlindPage() {
    val app = LocalApp.current; val state = LocalState.current; val settings = settings(); val p = palette; val feel = LocalFeel.current
    val schemes = workspace().schemes; val scheme = schemes.firstOrNull { it.id == settings.scheme } ?: schemes.firstOrNull() ?: Blind.speffz()
    val (top, front) = hold(settings)
    var scramble by rememberSaveable { mutableStateOf("") }; var edges by rememberSaveable { mutableStateOf("") }; var corners by rememberSaveable { mutableStateOf("") }
    var onCorners by rememberSaveable { mutableStateOf(false) }; var check by remember { mutableStateOf<Blind.Check?>(null) }
    var showing by remember { mutableStateOf(false) }; var solution by remember { mutableStateOf(false) }; var options by remember { mutableStateOf(false) }
    var right by rememberSaveable { mutableIntStateOf(0) }; var tries by rememberSaveable { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope(); val orbit = remember { Orbit() }; val win = remember { Animatable(0f) }
    fun next() { scope.launch { scramble = app.scrambles.take(); edges = ""; corners = ""; onCorners = false; check = null; solution = false; orbit.reset(); win.animateTo(0f, tween(260)) } }
    LaunchedEffect(Unit) { if (scramble.isEmpty()) next() }
    LaunchedEffect(scheme, top, front) { check = null; solution = false }
    fun type(letter: Char) { if (onCorners) corners = (corners + letter).take(24) else edges = (edges + letter).take(24); check = null; solution = false }
    fun judge() {
        val c = Blind.check(scramble, top, front, scheme, edges, corners); tries++
        check = c; showing = true
        feel.play(if (c.solved) Cue.Success else Cue.Mistake)
        if (c.solved) { right++; scope.launch { win.animateTo(1f, tween(520, easing = FastOutSlowInEasing)) } }
    }
    val colours = remember(scramble, top, front) { runCatching { Blind.scrambled(scramble, top, front) }.getOrNull() }
    val shown = check?.takeIf { showing }?.state ?: colours

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Box(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 12.dp)) {
                IconKey(Glyph.Back, "Back", Modifier.align(Alignment.CenterStart), color = p.ink, onClick = state::back)
                Reveal(tries > 0, Modifier.align(Alignment.Center)) { Row(verticalAlignment = Alignment.CenterVertically) { Label("$right", 18.sp, weight = 700, color = p.accent); Label(" / $tries", 18.sp, weight = 600, color = p.muted) } }
                Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(48.dp).press("Letters on the cube") { app.prefs.update { it.copy(blindLetters = !it.blindLetters) } }, Alignment.Center) { Label("Aa", 18.sp, weight = 700, color = if (settings.blindLetters) p.accent else p.muted) }
                    IconKey(Glyph.Tune, "Scheme and hold") { options = true }
                }
            }
            ScrambleText(scramble, Modifier.padding(horizontal = 16.dp), large = false) { next() }
            Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 6.dp), Alignment.Center) {
                if (shown != null) FlatCube(Pose(shown.at.toList()), settings.cube.vivid, Modifier.fillMaxHeight().aspectRatio(1f, matchHeightConstraintsFirst = true).orbit(orbit) { _, _ -> if (check != null) showing = !showing }, -28f + orbit.pitch, -36f + orbit.yaw, if (settings.blindLetters) scheme.letters else null)
            }
            val answer = remember(solution, scramble, scheme, top, front) { if (solution) Blind.solution(scramble, top, front, scheme) else null }
            Column(Modifier.padding(horizontal = 12.dp), Arrangement.spacedBy(2.dp)) {
                val c = check?.takeIf { !it.solved }
                MemoRow(false, edges, !onCorners, c?.edgesOff ?: 0, c != null && c.parityNeeded != c.parityWritten, answer?.first) { onCorners = false }
                MemoRow(true, corners, onCorners, c?.cornersOff ?: 0, false, answer?.second) { onCorners = true }
            }
            Keys(scheme, check != null && !check!!.solved, { type(it) }, { if (onCorners) corners = corners.dropLast(1) else edges = edges.dropLast(1); check = null; solution = false }, { if (onCorners) corners = "" else edges = ""; check = null }, { solution = !solution }, { judge() })
        }
        // Solved: the page turns the colour of a ready timer. Tap for the next one.
        if (win.value > 0f) Box(Modifier.fillMaxSize().press("Next scramble") { next() }, Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) { val c = Offset(size.width * .75f, size.height * .93f); drawCircle(p.ready, hypot(size.width, size.height) * win.value, c) }
            Icon(Glyph.Check, Modifier.graphicsLayer { val k = ((win.value - .45f) / .55f).coerceIn(0f, 1f); alpha = k; scaleX = .6f + .4f * k; scaleY = scaleX }, size = 190.dp, color = p.onFlood, weight = 2.2f)
        }
        Sheet(options, { options = false }) {
            val colors = Stickers.of(settings.cube.vivid)
            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp), Arrangement.SpaceBetween) {
                for (face in Blind.fronts(top)) Swatch(colors.getValue(face), face == front, Cross.names.getValue(face.name)) { app.prefs.update { it.copy(blindFront = face.name) } }
            }
            for (s in schemes) SheetRow(s.name, { app.prefs.update { it.copy(scheme = s.id) }; options = false }, on = s.id == scheme.id) { IconKey(Glyph.Edit, "Edit ${s.name}", Modifier, size = 21.dp) { options = false; state.open(Page.Letters(s.id)) } }
            IconKey(Glyph.Plus, "New scheme", Modifier.padding(horizontal = 12.dp)) { options = false; state.open(Page.Letters("")) }
        }
    }
}

/** A colour to choose, ringed when it is the one in use. */
@Composable
fun Swatch(color: Color, on: Boolean, label: String, modifier: Modifier = Modifier, round: Boolean = false, size: androidx.compose.ui.unit.Dp = 40.dp, onClick: () -> Unit) {
    val ring by animateColorAsState(if (on) palette.ink else Color.Transparent, label = "ring"); val outer = RoundedCornerShape(if (round) 50 else 34)
    Box(modifier.size(size + 10.dp).press(label, onClick = onClick).border(2.5.dp, ring, outer).padding(5.dp).clip(outer).background(color).border(1.dp, palette.line, outer))
}

/** Edges or corners: the lit cells of its icon say which. */
@Composable
private fun MemoRow(corners: Boolean, memo: String, on: Boolean, off: Int, parity: Boolean, answer: String?, onClick: () -> Unit) {
    val p = palette; val back by animateColorAsState(if (on) p.raise else Color.Transparent, label = "memo")
    val tall by animateDpAsState(if (answer != null) 68.dp else 50.dp, label = "tall"); var said by remember { mutableStateOf(answer) }; if (answer != null) said = answer
    Row(Modifier.fillMaxWidth().height(tall).press(if (corners) "Corners" else "Edges", onClick = onClick).clip(RoundedCornerShape(18.dp)).background(back).padding(horizontal = 14.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        CellIcon(corners, if (on) p.accent else p.muted)
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) { Pairs(memo, 21, p.ink); if (on) Box(Modifier.size(2.5.dp, 24.dp).clip(CircleShape).background(p.accent)) }
            Unfold(answer != null) { Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { Pairs(said.orEmpty(), 16, p.accent) } }
        }
        Reveal(parity) { Icon(Glyph.Parity, size = 20.dp, color = p.danger) }
        Swap(off) { if (it > 0) Label("×$it", 16.sp, weight = 700, color = p.danger) }
    }
}
@Composable private fun Pairs(memo: String, size: Int, color: Color) { for (pair in Blind.pairs(memo)) if (pair == "${Blind.PARITY}") Icon(Glyph.Parity, size = size.dp, color = color) else Label(pair, size.sp, weight = 600, mono = true, color = color) }

@Composable
fun CellIcon(corners: Boolean, color: Color, size: androidx.compose.ui.unit.Dp = 23.dp) = Canvas(Modifier.size(size)) {
    val cell = this.size.width / 3.4f; val step = (this.size.width - cell) / 2
    for (i in 0..8) { val lit = if (corners) i in intArrayOf(0, 2, 6, 8) else i % 2 == 1; drawRoundRect(color.copy(alpha = if (lit) 1f else .28f), Offset(i % 3 * step, i / 3 * step), Size(cell, cell), CornerRadius(cell * .2f)) }
}

@Composable
private fun Keys(scheme: Scheme, wrong: Boolean, onLetter: (Char) -> Unit, onErase: () -> Unit, onClear: () -> Unit, onSolution: () -> Unit, onCheck: () -> Unit) = Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp).padding(top = 10.dp, bottom = 10.dp)) {
    val p = palette; val rows = scheme.alphabet.chunked(8)
    for (row in rows) Row(Modifier.fillMaxWidth()) {
        for (letter in row) Box(Modifier.weight(1f).height(if (rows.size > 3) 44.dp else 50.dp).press(letter) { onLetter(letter.first()) }, Alignment.Center) { Label(letter, 22.sp) }
        repeat(8 - row.size) { Box(Modifier.weight(1f)) }
    }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconKey(Glyph.Parity, "Parity", Modifier.weight(1f), size = 26.dp, box = 52.dp) { onLetter(Blind.PARITY) }
        Box(Modifier.weight(1f).height(52.dp).press("Erase", onLong = onClear, onClick = onErase), Alignment.Center) { Icon(Glyph.Erase, size = 26.dp, color = p.muted) }
        AnimatedVisibility(wrong) { IconKey(Glyph.Bulb, "Show a solution", Modifier.width(72.dp), size = 25.dp, box = 52.dp, onClick = onSolution) }
        Box(Modifier.weight(2f).height(52.dp).padding(horizontal = 4.dp).press("Check", onClick = onCheck).clip(RoundedCornerShape(22.dp)).background(p.solid), Alignment.Center) { Icon(Glyph.Check, size = 27.dp, color = p.onSolid, weight = 2.6f) }
    }
}
