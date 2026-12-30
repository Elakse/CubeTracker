package com.elakse.cube.solver

import com.elakse.cube.design.Swap
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.elakse.cube.core.Cube
import com.elakse.cube.core.Face
import com.elakse.cube.core.Reading
import com.elakse.cube.core.Steady
import com.elakse.cube.cube.FlatCube
import com.elakse.cube.cube.Pose
import com.elakse.cube.cube.Stickers
import com.elakse.cube.design.BarKey
import com.elakse.cube.design.Glyph
import com.elakse.cube.design.Icon
import com.elakse.cube.design.IconKey
import com.elakse.cube.design.Label
import com.elakse.cube.design.MainKey
import com.elakse.cube.design.TopRow
import com.elakse.cube.design.palette
import com.elakse.cube.design.press
import com.elakse.cube.feel.Cue
import com.elakse.cube.feel.LocalFeel
import com.elakse.cube.video.LocalCamera
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun String.capital() = replaceFirstChar { it.uppercase() }

/** Six photographs that take themselves. A small cube turns along to show which side comes next and how to hold it. */
@Composable
fun ScanStop(cube: RealCube, onLeave: () -> Unit) {
    val context = LocalContext.current; val camera = LocalCamera.current; val feel = LocalFeel.current; val p = palette; val scope = rememberCoroutineScope()
    var allowed by remember { mutableStateOf(camera.allowed) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }
    LaunchedEffect(Unit) { if (!allowed) ask.launch(Manifest.permission.CAMERA) }
    val scanner = remember(allowed) { if (allowed) Scanner(context, camera.owner) else null }
    DisposableEffect(scanner) { scanner?.open(); onDispose { scanner?.close() } }

    /** The side being shown: the first one missing, unless the person taps another to repeat it. */
    var at by remember { mutableIntStateOf(Reading.SIDES.indexOfFirst { it.face !in cube.photos }.coerceAtLeast(0)) }
    var thinking by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf("") }
    var held by remember { mutableStateOf(0f) }
    val side = Reading.SIDES[at]

    fun take(colours: IntArray) {
        if (thinking) return
        feel.play(Cue.Success)
        scanner?.settle(true)
        cube.photos[side.face] = colours; hint = ""; held = 0f
        val next = Reading.SIDES.indexOfFirst { it.face !in cube.photos }
        if (next >= 0) at = next
        else { thinking = true; val photos = cube.photos.toMap(); scope.launch { cube.understand(withContext(Dispatchers.Default) { Reading.straighten(Reading.sort(photos)) }) } }
    }
    LaunchedEffect(scanner, at) {
        val steady = Steady(side.face)
        snapshotFlow { scanner?.glance }.collect { g ->
            if (g == null || thinking) return@collect
            val now = steady.look(g.colours, g.rough, android.os.SystemClock.uptimeMillis())
            held = now.held
            hint = when (now.seen) { null -> ""; Steady.PLAIN -> "All one colour? Tap the button"; else -> "That is the ${now.seen} side" }
            if (now.held >= 1f) take(g.colours)
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        TopRow("", onLeave, Glyph.Close) {
            if (scanner != null && !scanner.missing) IconKey(Glyph.Bulb, "Light", color = if (scanner.torch) p.accent else p.muted) { scanner.light(!scanner.torch) }
            IconKey(Glyph.Edit, "Paint the colours by hand") { cube.understand(Reading.Result(Cube().colours(), emptySet())) }
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).aspectRatio(1f).clip(RoundedCornerShape(36.dp)).background(p.raise), Alignment.Center) {
            if (scanner == null || scanner.missing) NoCamera(scanner?.missing == true, { ask.launch(Manifest.permission.CAMERA) }) { cube.understand(Reading.Result(Cube().colours(), emptySet())) }
            else {
                AndroidView({ PreviewView(it).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE; scaleType = PreviewView.ScaleType.FILL_CENTER; scanner.show(this) } }, Modifier.fillMaxSize())
                Frame(side, held)
            }
        }
        // Which side, in the fewest words, next to a cube held the same way.
        Row(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp), Arrangement.spacedBy(18.dp), Alignment.CenterVertically) {
            Guide(side, Modifier.size(132.dp))
            Column(Modifier.weight(1f), Arrangement.spacedBy(8.dp)) {
                Swap(side) { s -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Label("${Reading.NAMES.getValue(s.face).capital()} middle to the phone", 25.sp, weight = 700, lines = 2, height = 29.sp)
                    Label("${Reading.NAMES.getValue(s.up).capital()} middle facing up", 17.sp, color = p.muted, lines = 2, height = 22.sp)
                } }
                Swap(hint) { Label(it, 15.sp, weight = 600, color = p.trend) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 18.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Reading.SIDES.forEachIndexed { i, s -> Taken(s.face, cube.photos[s.face], i == at) { at = i } }
            BarKey(Glyph.Check, "Take this side", on = scanner?.glance != null) { scanner?.glance?.let { take(it.colours) } }
        }
    }
}

/** The nine squares to fill, the colour that goes up, and an outline that closes while the picture holds still. */
@Composable
private fun Frame(side: Reading.Side, held: Float) {
    val colours = Stickers.of(true); val done by animateFloatAsState(held, spring(stiffness = 900f), label = "held")
    Canvas(Modifier.fillMaxSize()) {
        val whole = size.width * Scanner.GRID; val cell = whole / 3; val corner = Offset((size.width - whole) / 2, (size.height - whole) / 2)
        val gap = 5.dp.toPx(); val round = CornerRadius(13.dp.toPx())
        for (i in 0..8) {
            val at = corner + Offset(i % 3 * cell + gap, i / 3 * cell + gap); val box = Size(cell - 2 * gap, cell - 2 * gap)
            drawRoundRect(Color.Black.copy(alpha = .35f), at, box, round, Stroke(5.dp.toPx()))
            drawRoundRect(if (i == 4) colours.getValue(side.face) else Color.White.copy(alpha = .85f), at, box, round, Stroke(if (i == 4) 5.dp.toPx() else 2.5.dp.toPx()))
        }
        val bar = Size(cell * 1.1f, 9.dp.toPx()); val top = Offset(size.width / 2 - bar.width / 2, corner.y - 22.dp.toPx())
        drawRoundRect(Color.Black.copy(alpha = .35f), top - Offset(2.dp.toPx(), 2.dp.toPx()), Size(bar.width + 4.dp.toPx(), bar.height + 4.dp.toPx()), CornerRadius(bar.height))
        drawRoundRect(colours.getValue(side.up), top, bar, CornerRadius(bar.height))
        if (done > .01f) {
            val out = 8.dp.toPx(); val length = whole + 2 * out; val around = length * 4
            drawRoundRect(Color.White, corner - Offset(out, out), Size(length, length), CornerRadius(26.dp.toPx()), Stroke(6.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(around * done, around))))
        }
    }
}

/** A cube with only its middles painted: they are what names a side. It turns the way the real one has to. */
@Composable
private fun Guide(side: Reading.Side, modifier: Modifier) {
    val (pitch, yaw) = when (side.face) { Face.F -> -20f to -20f; Face.R -> -20f to -110f; Face.B -> -20f to -200f; Face.L -> -20f to -290f; Face.U -> -72f to -372f; Face.D -> 66f to -372f }
    val x by animateFloatAsState(pitch, spring(.85f, 90f), label = "pitch"); val y by animateFloatAsState(yaw, spring(.85f, 90f), label = "yaw")
    FlatCube(remember { Pose.of(Cube()) }, true, modifier, x, y, middlesOnly = true)
}

/** A side already photographed, or the place where it will go. Tap it to do it again. */
@Composable
private fun Taken(face: Face, photo: IntArray?, on: Boolean, onClick: () -> Unit) {
    val p = palette; val colour = Stickers.of(true).getValue(face)
    Canvas(Modifier.size(38.dp).press("${Reading.NAMES[face]} side", onClick = onClick)) {
        if (on) drawRoundRect(p.ink, style = Stroke(2.5.dp.toPx()), cornerRadius = CornerRadius(10.dp.toPx()))
        val pad = 5.dp.toPx(); val cell = (size.width - 2 * pad) / 3
        for (i in 0..8) drawRoundRect(if (photo != null) Color(photo[i] or (0xFF shl 24)) else if (i == 4) colour else p.faint, Offset(pad + i % 3 * cell + 1, pad + i / 3 * cell + 1), Size(cell - 2, cell - 2), CornerRadius(cell * .22f))
    }
}

@Composable
private fun NoCamera(missing: Boolean, onAsk: () -> Unit, onPaint: () -> Unit) = Column(Modifier.fillMaxWidth().padding(32.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
    Icon(Glyph.Scan, size = 56.dp, color = palette.faint, weight = 1.3f)
    Label(if (missing) "No camera here" else "The camera has to see your cube", 20.sp, weight = 700, lines = 2, align = TextAlign.Center, height = 26.sp)
    if (!missing) MainKey("Allow the camera", onAsk, Modifier.fillMaxWidth()) { ink -> Label("Allow", 18.sp, weight = 700, color = ink) }
    Row(Modifier.press("Paint it by hand", onClick = onPaint).padding(8.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) { Icon(Glyph.Edit, size = 20.dp, color = palette.accent); Label("Paint it by hand", 17.sp, weight = 600, color = palette.accent) }
}
