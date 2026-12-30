package com.elakse.cube.reward

import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * A round pane with an old time written on it, that can be broken: like a windscreen, fine where it was struck and coarse at
 * the rim. Each piece is a rigid body in space. Everything is worked out in dp, [side] across, from the middle of the pane.
 */
internal class Glass(private val side: Float, random: Random = Random(7)) {
    private class Piece(val at: Offset, val rim: List<Offset>, val luck: FloatArray)
    private val hit = Offset(random.of(.46f, .54f), random.of(.47f, .53f))
    private val pieces: List<Piece> = run {
        val bend = FloatArray(28) { random.of(-.2f, .2f) }
        val seeds = (listOf(hit) + RINGS.flatMap { (r, n) -> List(n) { i -> val a = (i + bend[i * 28 / n]) / n * TAU; val q = r * random.of(.88f, 1.12f); hit + Offset(cos(a), sin(a)) * q } }).filter { hypot(it.x - .5f, it.y - .5f) < .56f }
        seeds.mapNotNull { s -> cell(s, seeds).takeIf { it.size > 2 }?.let { rim -> Piece(rim.reduce(Offset::plus) / rim.size.toFloat(), rim, FloatArray(4) { random.nextFloat() }) } }
    }

    // Three corners a triangle, two numbers a corner.
    private val corners = pieces.sumOf { it.rim.size } * 3
    private val at = FloatArray(corners * 2); private val seen = FloatArray(corners * 2); private val light = IntArray(corners); private val ink = IntArray(corners)
    private val cuts = FloatArray(pieces.sumOf { it.rim.size } * 4)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG); private val line = Paint(Paint.ANTI_ALIAS_FLAG)

    /**
     * Draws it around [middle]. [crack] is how far from the blow the cracks have run, in dp, and [fly] the seconds the pieces have
     * been in the air. [text] is the old time on a picture with [unit] pixels a dp, centred on the pane.
     */
    fun draw(canvas: Canvas, middle: Offset, unit: Float, text: ImageBitmap, shown: Float, crack: Float, fly: Float, dark: Boolean, tone: Color) {
        val fade = 1 - soft(.55f, 1.15f, fly); if (fade <= 0f) return
        var n = 0; var cut = 0
        for (p in pieces) {
            val home = (p.at - Offset(.5f, .5f)) * side; val away = home - (hit - Offset(.5f, .5f)) * side; val l = away.getDistance(); val s = maxOf(0f, fly - l * .00016f)
            val m = (1 - exp(-1.5f * s)) / 1.5f; val force = 950 * exp(-l / 240) + 240 + p.luck[0] * 320; val way = away / maxOf(l, 1f)
            val x = home.x + way.x * force * m + (p.luck[1] - .5f) * 140 * m; val y = home.y + way.y * force * m - 150 * p.luck[2] * m + 760 * s * s; val z = (p.luck[3] * 1500 + 120) * m * if (p.luck[1] > .22f) 1f else -.5f
            val ax = (p.luck[1] - .5f) * 17 * m; val ay = (p.luck[2] - .5f) * 15 * m; val az = (p.luck[3] - .5f) * 9 * m
            val sx = sin(ax); val cx = cos(ax); val sy = sin(ay); val cy = cos(ay); val sz = sin(az); val cz = cos(az)
            // Where its face looks: what catches the light and what only shows its edge.
            val nx = cx * sy * cz + sx * sz; val ny = cx * sy * sz - sx * cz; val nz = cx * cy
            val going = soft(0f, .08f, fly); val glint = going * maxOf(0f, nx * .423f - ny * .504f + nz * .766f).pow(34); val edge = going * (1 - abs(nz)).pow(2); val far = fade * (1 - soft(300f, 760f, z)) * shown
            fun corner(q: Offset): Offset {
                val px = (q.x - p.at.x) * side; val py = (q.y - p.at.y) * side
                val wx = x + px * cy * cz + py * (sx * sy * cz - cx * sz); val wy = y + px * cy * sz + py * (sx * sy * sz + cx * cz); val wz = z - px * sy + py * sx * cy
                val k = 900 / maxOf(60f, 900 - wz); return middle + Offset(wx, wy) * (k * unit)
            }
            fun put(q: Offset, to: Offset) {
                val r = (q - Offset(.5f, .5f)) * 2f; val reach = r.getDistance(); val whole = if (fly > .05f) 1f else 1 - soft(.62f, .98f, reach)
                val sheen = .022f + .05f * maxOf(0f, (-.55f * r.x - .84f * r.y) / maxOf(reach, .01f)).pow(3) * reach
                val a = ((sheen + glint * 1.15f + edge * .30f) * far * whole).coerceIn(0f, 1f)
                at[n * 2] = to.x; at[n * 2 + 1] = to.y; seen[n * 2] = text.width / 2f + (q.x - .5f) * side * unit; seen[n * 2 + 1] = text.height / 2f + (q.y - .5f) * side * unit
                light[n] = (if (dark) Color.White else tone).copy(alpha = if (dark) a else a * .5f).toArgb(); ink[n] = Color.White.copy(alpha = .80f * far * whole).toArgb(); n++
            }
            val hub = corner(p.at); val rim = p.rim.map(::corner)
            for (i in rim.indices) {
                val j = (i + 1) % rim.size; put(p.at, hub); put(p.rim[i], rim[i]); put(p.rim[j], rim[j])
                val mid = ((p.rim[i] + p.rim[j]) / 2f - hit) * side
                if (crack >= 1f && mid.getDistance() < crack && ((p.rim[i] + p.rim[j]) / 2f - Offset(.5f, .5f)).getDistance() < .47f) { cuts[cut++] = rim[i].x; cuts[cut++] = rim[i].y; cuts[cut++] = rim[j].x; cuts[cut++] = rim[j].y }
            }
        }
        paint.shader = null; canvas.drawVertices(Canvas.VertexMode.TRIANGLES, n * 2, at, 0, null, 0, light, 0, null, 0, 0, paint)
        paint.shader = BitmapShader(text.asAndroidBitmap(), Shader.TileMode.DECAL, Shader.TileMode.DECAL)
        canvas.drawVertices(Canvas.VertexMode.TRIANGLES, n * 2, at, 0, seen, 0, ink, 0, null, 0, 0, paint)
        if (cut > 0) { line.color = (if (dark) Color.White else tone).copy(alpha = (if (dark) .5f else .32f) * fade * shown).toArgb(); line.strokeWidth = .8f * unit; canvas.drawLines(cuts, 0, cut, line) }
    }

    /** The part of the pane nearer to [seed] than to any other. */
    private fun cell(seed: Offset, seeds: List<Offset>): List<Offset> {
        var rim = listOf(Offset(0f, 0f), Offset(1f, 0f), Offset(1f, 1f), Offset(0f, 1f))
        for (other in seeds) {
            if (other == seed || rim.isEmpty()) continue
            val way = other - seed; val half = (other + seed) / 2f; fun side(p: Offset) = (p.x - half.x) * way.x + (p.y - half.y) * way.y
            rim = buildList { rim.forEachIndexed { i, a -> val b = rim[(i + 1) % rim.size]; val sa = side(a); val sb = side(b); if (sa <= 0) add(a); if ((sa < 0) != (sb < 0)) add(a + (b - a) * (sa / (sa - sb))) } }
        }
        return rim
    }

    private companion object { val RINGS = listOf(.04f to 7, .10f to 14, .17f to 14, .26f to 14, .36f to 28, .48f to 28) }
}

internal fun soft(from: Float, to: Float, x: Float) = ((x - from) / (to - from)).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
