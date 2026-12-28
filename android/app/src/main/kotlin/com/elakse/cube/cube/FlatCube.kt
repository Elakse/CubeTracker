package com.elakse.cube.cube

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.elakse.cube.core.Alg
import com.elakse.cube.core.Cube
import com.elakse.cube.core.Face
import com.elakse.cube.core.Spot
import com.elakse.cube.core.V3
import com.elakse.cube.design.Inter
import com.elakse.cube.design.palette
import kotlin.math.cos
import kotlin.math.sin

private class P3(val x: Float, val y: Float, val z: Float)

/** A camera: orbit, a little perspective from [reach] away, and a scale that always fits. The defaults are the simple cube's. */
class Lens(pitch: Float, yaw: Float, private val size: Size, private val reach: Float = 15f, fit: Float = 5.45f) {
    private val cp = cos(Math.toRadians(-pitch.toDouble())).toFloat(); private val sp = sin(Math.toRadians(-pitch.toDouble())).toFloat()
    private val cy = cos(Math.toRadians(yaw.toDouble())).toFloat(); private val sy = sin(Math.toRadians(yaw.toDouble())).toFloat()
    private val scale = minOf(size.width, size.height) / fit
    private fun view(x: Float, y: Float, z: Float): P3 {
        val a = x * cy + z * sy; val c = -x * sy + z * cy
        return P3(a, y * cp - c * sp, y * sp + c * cp)
    }
    fun depth(v: V3) = view(v.x.toFloat(), v.y.toFloat(), v.z.toFloat()).z
    fun project(x: Float, y: Float, z: Float): Offset { val p = view(x, y, z); val k = reach / (reach - p.z) * scale; return Offset(size.width / 2 + p.x * k, size.height / 2 - p.y * k) }
}

private fun facing(q: Array<Offset>): Boolean {
    var a = 0f
    for (i in 0..3) { val n = q[(i + 1) % 4]; a += q[i].x * n.y - n.x * q[i].y }
    return a > 0
}
private fun Path.rounded(q: Array<Offset>, r: Float) {
    for (i in 0..3) {
        val a = q[(i + 3) % 4]; val b = q[i]; val c = q[(i + 1) % 4]
        val from = b + (a - b) * r; val to = b + (c - b) * r
        if (i == 0) moveTo(from.x, from.y) else lineTo(from.x, from.y)
        quadraticTo(b.x, b.y, to.x, to.y)
    }
    close()
}

/** Finds which sticker of a still cube is under a point. */
fun pick(at: Offset, size: Size, pitch: Float, yaw: Float): Spot? = Lens(pitch, yaw, size).pick(at)
fun Lens.pick(at: Offset): Spot? {
    val lens = this
    return Spot.all.firstOrNull { s ->
        val q = corners(s, 0.5f) { x, y, z -> lens.project(x, y, z) }
        facing(q) && (0..3).all { i -> val a = q[i]; val b = q[(i + 1) % 4]; (b.x - a.x) * (at.y - a.y) - (b.y - a.y) * (at.x - a.x) >= 0 }
    }
}
private fun corners(s: Spot, half: Float, place: (Float, Float, Float) -> Offset): Array<Offset> {
    val n = s.face.normal; val r = s.face.right; val d = s.face.down; val p = s.cubie
    fun one(i: Int): Triple<Float, Float, Float> {
        val a = if (i == 0 || i == 3) -half else half; val b = if (i < 2) -half else half
        return Triple(p.x + n.x * .5f + r.x * a + d.x * b, p.y + n.y * .5f + r.y * a + d.y * b, p.z + n.z * .5f + r.z * a + d.z * b)
    }
    return Array(4) { val (x, y, z) = one(it); place(x, y, z) }
}

/** The simple cube, drawn directly: crisp at any size and able to carry letters. [middlesOnly] greys the rest, to point at a side by its centre. */
@Composable
fun FlatCube(pose: Pose, vivid: Boolean, modifier: Modifier = Modifier, pitch: Float = -28f, yaw: Float = -36f, letters: Map<String, String>? = null, marked: String? = null, middlesOnly: Boolean = false) {
    val blank = palette.faint; val body = palette.body; val mark = palette.solid; val onMark = palette.onSolid
    val colours = Stickers.of(vivid)
    val measurer = rememberTextMeasurer(cacheSize = 64)
    val path = remember { Path() }
    Canvas(modifier) {
        val lens = Lens(pitch, yaw, size)
        val turn = pose.turn
        val layers: List<Int?> = if (turn == null) listOf(null) else if (lens.depth(turn.axis) < 0) listOf(1, 0, -1) else listOf(-1, 0, 1)
        for (layer in layers) {
            val spin = turn != null && turn.moves(turn.axis * layer!!)
            val co = cos(pose.angle); val si = sin(pose.angle)
            fun place(x: Float, y: Float, z: Float): Offset {
                if (!spin) return lens.project(x, y, z)
                val a = turn!!.axis; val d = a.x * x + a.y * y + a.z * z
                return lens.project(
                    x * co + (a.y * z - a.z * y) * si + a.x * d * (1 - co), y * co + (a.z * x - a.x * z) * si + a.y * d * (1 - co), z * co + (a.x * y - a.y * x) * si + a.z * d * (1 - co),
                )
            }
            for (face in Face.entries) {   // the plastic: this layer as a box
                val q = Array(4) { i ->
                    val a = if (i == 0 || i == 3) -1.5f else 1.5f; val b = if (i < 2) -1.5f else 1.5f
                    var x = face.normal.x * 1.5f + face.right.x * a + face.down.x * b; var y = face.normal.y * 1.5f + face.right.y * a + face.down.y * b; var z = face.normal.z * 1.5f + face.right.z * a + face.down.z * b
                    if (layer != null) { val ax = turn!!.axis; val h = ax.x * x + ax.y * y + ax.z * z; val to = (if (h > 0) layer + .5f else layer - .5f) - h; x += ax.x * to; y += ax.y * to; z += ax.z * to }
                    place(x, y, z)
                }
                if (facing(q)) { path.rewind(); path.rounded(q, .03f); drawPath(path, body); drawPath(path, body, style = Stroke(size.minDimension * .016f)) }
            }
            for (s in Spot.all) {
                if (layer != null && (s.cubie dot turn!!.axis) != layer) continue
                val q = corners(s, .44f, ::place)
                if (!facing(q)) continue
                path.rewind(); path.rounded(q, .17f)
                drawPath(path, if (s.name == marked) mark else if (middlesOnly && s.cell != 4) blank else colours.getValue(pose.faces[s.index]))
                letters?.get(s.name)?.takeIf { it.isNotBlank() }?.let { letter(measurer, it, q, if (s.name == marked) onMark else if (pose.faces[s.index] in DARK) Color.White else Color(0xFF14201A)) }
            }
        }
    }
}
private val DARK = setOf(Face.R, Face.F, Face.B)

private fun DrawScope.letter(measurer: TextMeasurer, text: String, q: Array<Offset>, color: Color) {
    val l = measurer.measure(text, TextStyle(color, 40.sp, FontWeight(600), fontFamily = Inter))
    val unit = l.size.height * 1.25f
    val x = (q[1] - q[0] + q[2] - q[3]) / 2f / unit; val y = (q[3] - q[0] + q[2] - q[1]) / 2f / unit
    val centre = (q[0] + q[1] + q[2] + q[3]) / 4f
    val m = Matrix().apply { this[0, 0] = x.x; this[0, 1] = x.y; this[1, 0] = y.x; this[1, 1] = y.y; this[3, 0] = centre.x; this[3, 1] = centre.y }
    withTransform({ transform(m) }) { drawText(l, topLeft = Offset(-l.size.width / 2f, -l.size.height / 2f)) }
}

private val NET = mapOf(Face.U to (3 to 0), Face.L to (0 to 3), Face.F to (3 to 3), Face.R to (6 to 3), Face.B to (9 to 3), Face.D to (3 to 6))

/** Where a net cell is, as a fraction of the net's box (12 x 9 cells). */
fun netCell(s: Spot): Pair<Int, Int> { val (x, y) = NET.getValue(s.face); return x + s.cell % 3 to y + s.cell / 3 }
fun pickNet(at: Offset, size: Size): Spot? {
    val cell = minOf(size.width / 12, size.height / 9)
    val x = ((at.x - (size.width - cell * 12) / 2) / cell).toInt(); val y = ((at.y - (size.height - cell * 9) / 2) / cell).toInt()
    return Spot.all.firstOrNull { netCell(it) == x to y }
}

@Composable
fun CubeNet(pose: Pose, vivid: Boolean, modifier: Modifier = Modifier, letters: Map<String, String>? = null, marked: String? = null) {
    val colours = Stickers.of(vivid); val mark = palette.solid; val onMark = palette.onSolid
    val measurer = rememberTextMeasurer(cacheSize = 64)
    Canvas(modifier) {
        val cell = minOf(size.width / 12, size.height / 9)
        val left = (size.width - cell * 12) / 2; val top = (size.height - cell * 9) / 2; val gap = cell * .06f
        for (s in Spot.all) {
            val (x, y) = netCell(s)
            val at = Offset(left + x * cell + gap, top + y * cell + gap); val side = Size(cell - 2 * gap, cell - 2 * gap)
            drawRoundRect(if (s.name == marked) mark else colours.getValue(pose.faces[s.index]), at, side, CornerRadius(cell * .2f))
            letters?.get(s.name)?.takeIf { it.isNotBlank() }?.let { letter(measurer, it, arrayOf(at, at + Offset(side.width, 0f), at + Offset(side.width, side.height), at + Offset(0f, side.height)), if (s.name == marked) onMark else if (pose.faces[s.index] in DARK) Color.White else Color(0xFF14201A)) }
        }
    }
}

/** A case seen from above: the top face with the band of side stickers around it. */
@Composable
fun CaseDiagram(alg: String, topOnly: Boolean, vivid: Boolean, modifier: Modifier = Modifier, cross: String = "D") {
    val faces = remember(alg, cross) { runCatching { Cube().apply("${Cross.turns[cross].orEmpty()} ${Alg.setup(alg)}").colours() }.getOrElse { Cube().colours() } }
    val colours = Stickers.of(vivid); val off = palette.faint
    val up = faces[4]; val top = if (palette.dark || up != Face.U) colours.getValue(up) else colours.getValue(Face.D)   // white would vanish on a light page
    Canvas(modifier) {
        val u = size.minDimension / 100f
        fun cell(face: Face, cell: Int, x: Float, y: Float, w: Float, h: Float, r: Float) {
            val c = faces[face.ordinal * 9 + cell]
            drawRoundRect(if (c == up) top else if (topOnly) off else colours.getValue(c), Offset(x * u, y * u), Size(w * u, h * u), CornerRadius(r * u))
        }
        for (i in 0..8) cell(Face.U, i, 15f + i % 3 * 24, 15f + i / 3 * 24, 22f, 22f, 4f)
        for (i in 0..2) {
            cell(Face.F, i, 15f + i * 24, 89f, 22f, 10f, 3.5f); cell(Face.B, 2 - i, 15f + i * 24, 1f, 22f, 10f, 3.5f)
            cell(Face.L, i, 1f, 15f + i * 24, 10f, 22f, 3.5f); cell(Face.R, 2 - i, 89f, 15f + i * 24, 10f, 22f, 3.5f)
        }
    }
}
