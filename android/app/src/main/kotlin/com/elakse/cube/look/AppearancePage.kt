package com.elakse.cube.look

import androidx.compose.animation.animateColorAsState
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.blind.Swatch
import com.elakse.cube.core.Cube
import com.elakse.cube.core.Face
import com.elakse.cube.core.Puzzle
import com.elakse.cube.cube.Cross
import com.elakse.cube.cube.CubePicture
import com.elakse.cube.cube.Lighting
import com.elakse.cube.cube.Orbit
import com.elakse.cube.cube.Pose
import com.elakse.cube.cube.Stickers
import com.elakse.cube.data.Accent
import com.elakse.cube.data.Core
import com.elakse.cube.data.CubeLook
import com.elakse.cube.data.Mode
import com.elakse.cube.data.Model
import com.elakse.cube.data.Quality
import com.elakse.cube.design.BarKey
import com.elakse.cube.design.ColourWheel
import com.elakse.cube.design.Field
import com.elakse.cube.design.Glyph
import com.elakse.cube.design.Icon
import com.elakse.cube.design.IconKey
import com.elakse.cube.design.Label
import com.elakse.cube.design.Segments
import com.elakse.cube.design.Sheet
import com.elakse.cube.design.Slider
import com.elakse.cube.design.TextSegments
import com.elakse.cube.design.TopRow
import com.elakse.cube.design.palette
import com.elakse.cube.design.press
import com.elakse.cube.design.swatch
import com.elakse.cube.ui.LocalApp
import com.elakse.cube.ui.LocalState
import com.elakse.cube.ui.settings
import kotlin.math.absoluteValue
import kotlinx.coroutines.launch

/** The scramble every sample cube wears. */
const val SAMPLE = "D F2 D B2 D2 B2 R2 D' R2 B2 U2 F2 U' F L2 F U' F L' B' L U"

/** Theme, accent and cube: everything changes in front of you. */
@Composable
fun AppearancePage() {
    val app = LocalApp.current; val state = LocalState.current; val s = settings(); val look = s.cube; val p = palette; val scope = rememberCoroutineScope()
    fun cube(block: (CubeLook) -> CubeLook) = app.prefs.update { it.copy(cube = block(it.cube)) }
    var light by remember { mutableStateOf(false) }; var picking by remember { mutableStateOf(false) }
    BackHandler(light) { light = false }
    // The cube being timed is the one that shows first; the even ones share a finish of their own.
    var puzzle by remember { mutableStateOf(app.store.state.value.active?.puzzle ?: Puzzle.Three) }; val size = puzzle.size
    val models = CubeLook.models(size)
    val pager = key(models) { rememberPagerState(models.indexOf(look.on(size).model)) { models.size } }
    LaunchedEffect(pager, pager.settledPage) {
        if (look.on(size).model != models[pager.settledPage]) cube { it.with(models[pager.settledPage], size) }
    }
    val pose = remember(look.cross, size) { Pose.of(Cube(size).apply("$SAMPLE ${if (size > 3) "Uw Rw2 Fw' Uw2" else ""} ${Cross.turns[look.cross].orEmpty()}")) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            TopRow(models[pager.currentPage].label, state::back) { IconKey(Glyph.Bulb, "Light", color = if (light) p.accent else p.muted) { light = !light } }
            TextSegments(Puzzle.entries.map { it.label }, puzzle.ordinal, { puzzle = Puzzle.entries[it] }, Modifier.width(216.dp), 15.sp)
            HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth().steady(), beyondViewportPageCount = 1, key = { size * 10 + it }) { i ->
                val away = ((pager.currentPage - i) + pager.currentPageOffsetFraction)
                Box(Modifier.fillMaxSize().graphicsLayer { val k = 1f - away.absoluteValue.coerceAtMost(1f) * .4f; scaleX = k; scaleY = k; rotationZ = -away * 9f; alpha = 1f - away.absoluteValue.coerceAtMost(1f) * .7f }, Alignment.Center) {
                    CubePicture(pose, look.with(models[i], size), remember { Orbit() }, Modifier.fillMaxHeight().aspectRatio(1.02f))
                }
            }
            Row(Modifier.padding(top = 6.dp, bottom = 18.dp)) {
                for ((index, m) in models.withIndex()) { val w by animateDpAsState(if (index == pager.currentPage) 26.dp else 8.dp, label = "dot"); Box(Modifier.height(30.dp).press(m.label) { scope.launch { pager.animateScrollToPage(index) } }.padding(horizontal = 5.dp), Alignment.Center) { Box(Modifier.size(w, 8.dp).clip(CircleShape).background(if (index == pager.currentPage) p.accent else p.faint)) } }
            }
            // The same place holds either the theme or the light, so the cube stays in sight.
            AnimatedContent(light, transitionSpec = { (fadeIn(tween(200)) togetherWith fadeOut(tween(100))).using(SizeTransform(clip = false) { _, _ -> tween(300, easing = FastOutSlowInEasing) }) }, label = "controls") { lit ->
            if (lit) LightControls(look, ::cube) else Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 18.dp), Arrangement.spacedBy(14.dp)) {
                Segments(Mode.entries, s.mode, { m -> app.prefs.update { it.copy(mode = m) } }, Modifier.fillMaxWidth(), { it.name }) { m, color -> Icon(when (m) { Mode.System -> Glyph.System; Mode.Light -> Glyph.Sun; Mode.Dark -> Glyph.Moon; Mode.Contrast -> Glyph.Contrast }, size = 22.dp, color = color) }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    for (a in Accent.entries) Box(contentAlignment = Alignment.Center) {
                        Swatch(if (a == Accent.Custom && s.accent != a) p.raise else a.swatch(p.dark, s.accentColor), a == s.accent, a.name, round = true) { app.prefs.update { it.copy(accent = a) }; if (a == Accent.Custom) picking = true }
                        if (a == Accent.Custom) Icon(Glyph.Dropper, size = 19.dp, color = if (s.accent == a) p.onSolid else p.ink)
                    }
                    Box(Modifier.width(2.dp).height(26.dp).clip(CircleShape).background(p.line))
                    for (vivid in listOf(true, false)) PaletteSwatch(vivid, look.vivid == vivid) { cube { it.copy(vivid = vivid) } }
                }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    val colours = Stickers.of(look.vivid)
                    for (c in Cross.turns.keys) Swatch(colours.getValue(Face.valueOf(c)), c == look.cross, "${Cross.names[c]} cross", size = 24.dp) { cube { it.copy(cross = c) } }
                    Box(Modifier.width(2.dp).height(26.dp).clip(CircleShape).background(p.line))
                    for (c in Core.entries) Swatch(when (c) { Core.White -> Color(0xFFD9DBDE); Core.Black -> Color(0xFF16181B); Core.Green -> Color(0xFF1D7A45) }, c == look.core, "${c.name} core", round = true, size = 24.dp) { cube { it.copy(core = c) } }
                }
            }
            }
        }
        Sheet(picking, { picking = false }) { AccentPicker(s.accentColor, { c -> app.prefs.update { it.copy(accentColor = c) } }) { picking = false } }
    }
}

/** Any colour at all: the page around it changes as the finger moves. The theme makes it lighter or darker where it has to be read. */
@Composable
private fun AccentPicker(rgb: Int, onChange: (Int) -> Unit, onDone: () -> Unit) = Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), Arrangement.spacedBy(18.dp), Alignment.CenterHorizontally) {
    var code by remember(rgb) { mutableStateOf("%06X".format(rgb)) }
    ColourWheel(rgb, onChange, Modifier.fillMaxWidth(.82f))
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Field(code, { t -> val hex = t.uppercase().filter { it in '0'..'9' || it in 'A'..'F' }.take(6); code = hex; if (hex.length == 6) onChange(hex.toInt(16)) }, "FF9A3D", Modifier.weight(1f), mono = true, glyph = Glyph.Dropper, onDone = onDone)
        BarKey(Glyph.Check, "Done", on = true, onClick = onDone)
    }
}

/**
 * Lets the space of the cube change without the cube being laid out or drawn again: it keeps its full size and is
 * only shown smaller. Resizing its picture on every frame is what made the panel below stutter as it opened.
 */
@Composable
private fun Modifier.steady(): Modifier {
    val full = remember { intArrayOf(0) }
    return layout { content, room ->
        full[0] = maxOf(full[0], room.maxHeight)
        val placed = content.measure(room.copy(minHeight = full[0], maxHeight = full[0]))
        layout(placed.width, room.maxHeight) { placed.placeWithLayer(0, 0) { val k = room.maxHeight / full[0].toFloat(); scaleX = k; scaleY = k; transformOrigin = TransformOrigin(.5f, 0f) } }
    }
}

@Composable
private fun PaletteSwatch(vivid: Boolean, on: Boolean, onClick: () -> Unit) {
    val c = Stickers.of(vivid)
    Box(Modifier.size(50.dp).press(if (vivid) "Vivid" else "Soft", onClick = onClick).border(2.5.dp, animateColorAsState(if (on) palette.ink else Color.Transparent, label = "ring").value, RoundedCornerShape(34)).padding(5.dp).clip(RoundedCornerShape(34))) {
        Column { for (pair in listOf(Face.R to Face.F, Face.B to Face.D)) Row(Modifier.weight(1f)) { Box(Modifier.weight(1f).fillMaxHeight().background(c.getValue(pair.first))); Box(Modifier.weight(1f).fillMaxHeight().background(c.getValue(pair.second))) } }
    }
}

/** Place, wear, detail and lamps. The sliders start from each cube's own calibration. */
@Composable
private fun LightControls(look: CubeLook, change: ((CubeLook) -> CubeLook) -> Unit) {
    val context = LocalContext.current; val lighting = remember { Lighting(context.assets) }; val p = palette
    val now = lighting.of(look)
    Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 18.dp)) {
        val scroll = rememberScrollState()
        Row(Modifier.fillMaxWidth().horizontalScroll(scroll), Arrangement.spacedBy(24.dp)) {
            for ((id, name) in lighting.environments) Label(name, 18.sp, Modifier.press { change { it.copy(environment = id) } }.padding(vertical = 10.dp), weight = 600, color = animateColorAsState(if (id == look.environment) p.accent else p.muted, label = "place").value)
        }
        for (c in Lighting.Control.entries) Row(Modifier.fillMaxWidth().height(37.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            Label(c.label, 16.sp, Modifier.width(92.dp)); Slider((now[c.key] - c.min) / (c.max - c.min), { v -> change { it.copy(tuning = it.tuning + (c.key to c.min + v * (c.max - c.min))) } }, c.label, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), Arrangement.spacedBy(8.dp)) {
            TextSegments(listOf("Low", "Mid", "High"), look.quality.ordinal, { q -> change { it.copy(quality = Quality.entries[q]) } }, Modifier.weight(1f), 15.sp)
            BarKey(Glyph.Shadow, "Shadow", on = look.shadow) { change { it.copy(shadow = !it.shadow) } }
            BarKey(Glyph.Scratch, "Worn cube", on = look.worn) { change { it.copy(worn = !it.worn) } }
            BarKey(Glyph.Reset, "Reset light") { change { it.copy(tuning = emptyMap()) } }
        }
    }
}
