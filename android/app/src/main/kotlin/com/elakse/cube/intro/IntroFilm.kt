package com.elakse.cube.intro

import android.content.Context
import android.graphics.Paint
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import com.elakse.cube.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/**
 * The startup animation, ported from the web app's `intro.js`: a sticker becomes a face, the face becomes a square Q, the Q
 * turns out to be the piece. [draw] is one frame and depends on nothing but the time.
 * Lengths are in units of the mark: its face is 200 wide, its centre is 0,0 and y points down, as in CT/assets/logo.
 */
class IntroFilm(context: Context) {
    private val font = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = context.resources.getFont(R.font.inter); fontVariationSettings = "'wght' 800"; textSize = EM }
    private fun letter(text: String) = android.graphics.Path().also { font.getTextPath(text, 0, 1, 0f, 0f, it) }.asComposePath()
    private val bigB = letter("B"); private val smallO = letter("o")
    private val wide = font.measureText("B") - .06f * EM
    /** Where the word ends, from the centre of the Q. */
    private val end = FIRST + wide + font.measureText("o") - .06f * EM

    fun DrawScope.draw(t: Float) {
        if (t >= LEAVE) translate(top = -size.height * inout(at(t, LEAVE, END))) { drawRect(AMBER); word(t) }
        else if (t >= FLOOD) flood(t)
        else {
            drawRect(NIGHT); sweeps(t)
            centred(unit * camera(t)) {
                if (t < RING + .20f) face(t)
                val ring = at(t, RING + .08f, RING + .20f)
                if (ring > 0) ring(AMBER, 84f, lerp(16f, 40f, out(at(t, RING + .10f, FLOOD))), soft(ring))
            }
        }
    }

    /** Pixels per unit: the finished word takes most of a phone's width. */
    private val DrawScope.unit get() = minOf(size.width * .25f, size.height * .2f) / 200

    /** Draws in units of the mark, from the middle of the screen. */
    private inline fun DrawScope.centred(scale: Float, dx: Float = 0f, dy: Float = 0f, block: DrawScope.() -> Unit) = withTransform({ translate(size.width / 2 + dx, size.height / 2 + dy); scale(scale, scale, Offset.Zero) }, block)

    /** The hole in the ring is the light: it floods the screen, and the word is written on it. */
    private fun DrawScope.flood(t: Float) {
        val f = inout(at(t, FLOOD - .02f, FLOOD + .30f))
        if (f >= 1) { drawRect(AMBER); return word(t) }
        drawRect(NIGHT)
        centred(unit * punch(t)) { ring(AMBER, 84f, 40f) }
        val side = lerp(84 * unit, maxOf(size.width, size.height) * 1.25f, f); val light = Path().apply { box(size.width / 2, size.height / 2, side, side * .16f * (1 - f)) }
        drawPath(light, AMBER); clipPath(light) { word(t) }
    }

    private fun punch(t: Float) = if (t < FLOOD) 1f else 1 + exp(-(t - FLOOD) * 9) * .16f

    /** The Q, the letters that come out from behind it, and the Q closing into the piece. */
    private fun DrawScope.word(t: Float) {
        val slide = inout(at(t, WORD, WORD + .44f)); val kick = if (t < TAIL) 0f else exp(-(t - TAIL) * 13) * sin((t - TAIL) * 34) * 13 * unit
        val k = at(t, BECOME, BECAME); val close = inout(at(k, 0f, .80f)); val foot = inout(at(k, .12f, 1f))
        centred(unit * punch(t), -(end - 100) / 2 * unit * slide - kick, -kick) {
            if (t > WORD) {
                write(bigB, FIRST, at(t, WORD + .02f, WORD + .42f)); write(smallO, FIRST + wide, at(t, WORD + .09f, WORD + .49f))
                if (t < WORD + .5f) drawPath(Path().apply { box(0f, 0f, 200f, 40f) }, AMBER)
            }
            mark(84 * (1 - close), foot, lerp(40f, 16f, close), 12 * foot, if (t < TAIL) 0f else back(at(t, TAIL, TAIL + .16f), 2.2f))
        }
    }
    private fun DrawScope.write(letter: Path, to: Float, g: Float) {
        if (g <= 0) return
        val z = lerp(.25f, 1f, out(g))
        withTransform({ translate(to * back(out(g), .9f), BASE); scale(z, z, Offset.Zero) }) { drawPath(letter, INK) }
    }

    /** The Q ([foot] 0), the piece (1) or anything between, on amber. */
    private fun DrawScope.mark(hole: Float, foot: Float, round: Float, gap: Float, legs: Float) {
        val tail = if (legs > 0) tail(foot, lerp(96f, 163f, legs)) else null
        if (tail != null) drawPath(tail, INK)
        if (gap > 0) drawPath(Path().apply { box(0f, 0f, 200 + gap * 2, round + gap) }, AMBER)
        ring(INK, hole, round)
        // The leg crosses the hole, as in any Q.
        if (hole > 0 && tail != null) clipPath(Path().apply { box(0f, 0f, hole, hole * .20f) }) { drawPath(tail, INK) }
    }
    private fun DrawScope.ring(color: Color, hole: Float, round: Float, alpha: Float = 1f) =
        drawPath(Path().apply { fillType = PathFillType.EvenOdd; box(0f, 0f, 200f, round); if (hole > 0) box(0f, 0f, hole, hole * .20f) }, color, alpha)

    /** Nine stickers, three quick turns and a spin. */
    private fun DrawScope.face(t: Float) {
        val born = at(t, 0f, .24f); fun turn(a: Float, b: Float) = inout(at(t, a, b))
        val top = turn(.46f, .66f); val side = turn(.60f, .80f); val mid = turn(.74f, .94f); val spin = turn(.86f, 1.16f); val join = out(at(t, RING, RING + .22f))
        val swell = sin(PI.toFloat() * at(t, .86f, 1.16f)); val pitch = PITCH + swell * 20; val zoom = lerp(2.1f, 1f, out(born)) * (1 + .16f * swell) * minOf(1f, born * 6)
        withTransform({ rotate(spin * 90 - (1 - out(born)) * 1.6f * 57.29578f, Offset.Zero); scale(zoom, zoom, Offset.Zero) }) {
            for (i in 0 until 9) {
                val col = i % 3 - 1; val row = i / 3 - 1; val centre = i == 4; if (!centre && t < GRID) continue
                val late = i % 4 * .018f; val k = if (centre) 1f else back(at(t, GRID + late, GRID + .27f + late), 1.3f).coerceIn(0f, 1.2f)
                val x = col * (PITCH * k + swell * 20); val y = row * (PITCH * k + swell * 20)
                // A layer that turns leaves on one side and comes back on the other.
                val dx = if (row == -1) top * 3 * pitch else if (row == 0 && col < 1) -mid * 3 * pitch else 0f; val dy = if (col == 1) -side * 3 * pitch else 0f
                val grow = STICKER * if (centre) 1 - out(at(t, RING - .06f, RING + .10f)) else lerp(1f, 1.36f, join); if (grow < 3) continue
                val tint = mix(TINTS[i], AMBER, maxOf(join, 1 - k).coerceIn(0f, 1f))
                for (wrap in 0..1) {
                    if (wrap == 1 && dx == 0f && dy == 0f) continue
                    val px = x + dx - if (wrap == 1) sign(dx) * 3 * pitch else 0f; val py = y + dy - if (wrap == 1) sign(dy) * 3 * pitch else 0f
                    val a = 1 - ((maxOf(abs(px), abs(py)) - pitch) / (PITCH * .8f)).coerceIn(0f, 1f); if (a <= 0) continue
                    drawPath(Path().apply { box(px, py, grow * (.55f + .45f * a), lerp(12f, 6f, join)) }, tint)
                }
            }
        }
    }

    /** The camera starts close and pulls back as the face spins. */
    private fun camera(t: Float) = lerp(1.9f, 1f, inout(at(t, .80f, 1.22f))) * (1 + .5f * (1 - out(at(t, 0f, .4f))))

    /** Every turn sweeps the whole screen: a band as wide as the layer, running the way it turned. */
    private fun DrawScope.sweeps(t: Float) {
        val s = unit * camera(t)
        fun sweep(a: Float, b: Float, across: Boolean, line: Int, forward: Boolean) {
            val k = at(t, a, b); if (k <= 0 || k >= 1) return
            val lead = inout((k * 1.35f).coerceIn(0f, 1f)); val trail = inout((k * 1.35f - .35f).coerceIn(0f, 1f)); val thick = PITCH * s; val long = if (across) size.width else size.height
            val from = (if (forward) trail else 1 - lead) * long; val run = (lead - trail) * long; val middle = (if (across) size.height else size.width) / 2 + line * PITCH * s - thick / 2
            if (across) drawRect(BAND, Offset(from, middle), Size(run, thick)) else drawRect(BAND, Offset(middle, from), Size(thick, run))
        }
        sweep(.46f, .72f, true, -1, true); sweep(.60f, .86f, false, 1, false); sweep(.74f, 1f, true, 0, false)
    }

    companion object {
        /** The moments, in seconds. */
        private const val GRID = .20f; private const val RING = 1.12f; const val FLOOD = 1.27f; private const val TAIL = 1.40f; private const val WORD = 1.50f
        private const val BECOME = 2.50f; private const val BECAME = 3.02f; const val LEAVE = 3.42f; const val END = 3.98f

        val AMBER = Color(0xFFF6AB2B); val INK = Color(0xFF15100A); val NIGHT = Color(0xFF0C0F0D); private val BAND = Color(0xFF2B2110)
        private val TINTS = listOf(0xffcf70, 0xf6ab2b, 0xe8901a, 0xf6ab2b, 0xffdf9c, 0xf6ab2b, 0xef9d20, 0xffc552, 0xf6ab2b).map { Color(0xFF000000 or it.toLong()) }
        private const val STICKER = 58f; private const val PITCH = 71f
        private const val EM = 251.8f; private const val FIRST = 1.158f * EM - 100; private const val BASE = 85f

        private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
        private fun at(t: Float, a: Float, b: Float) = ((t - a) / (b - a)).coerceIn(0f, 1f)
        private fun out(t: Float) = if (t >= 1) 1f else 1 - 2f.pow(-10 * t)
        private fun inout(t: Float) = if (t < .5f) 16 * t.pow(5) else 1 - (2 - 2 * t).pow(5) / 2
        private fun soft(t: Float) = t * t * (3 - 2 * t)
        private fun back(t: Float, k: Float) = 1 + (k + 1) * (t - 1).pow(3) + k * (t - 1).pow(2)
        private fun mix(a: Color, b: Color, t: Float) = Color(lerp(a.red, b.red, t), lerp(a.green, b.green, t), lerp(a.blue, b.blue, t))
        private fun Path.box(x: Float, y: Float, side: Float, round: Float) = side.coerceAtLeast(0f).let { addRoundRect(RoundRect(Rect(Offset(x, y), it / 2), CornerRadius(round.coerceIn(0f, it / 2)))) }

        // The two shapes of the tail, as distances from one point, so either can become the other.
        private const val HUB = 98f; private const val N = 120
        private fun angle(i: Int) = i * 2 * PI.toFloat() / N
        private fun around(points: List<Offset>) = FloatArray(N) { i ->
            val dx = cos(angle(i)); val dy = sin(angle(i)); var far = 0f
            points.forEachIndexed { j, p ->
                val a = p - Offset(HUB, HUB); val e = points[(j + 1) % points.size] - p; val d = dx * e.y - dy * e.x
                if (abs(d) > 1e-6f) { val s = (a.x * e.y - a.y * e.x) / d; val u = (a.x * dy - a.y * dx) / d; if (s > 0 && u in 0f..1f) far = maxOf(far, s) }
            }
            far
        }
        /** The foot of the piece: the outline in the logo's own file. */
        private val FOOT = around(buildList {
            var p = Offset(96f, 37f); add(p)
            for (c in listOf(floatArrayOf(118f, 25.5f, 143f, 15.6f, 155.2f, 19.2f), floatArrayOf(159.1f, 20.4f, 163.3f, 22.9f, 165f, 26.8f), floatArrayOf(169.2f, 36.2f, 175.5f, 133.8f, 173.6f, 146.4f), floatArrayOf(172.5f, 153.5f, 169.6f, 159.2f, 164.4f, 164.4f),
                floatArrayOf(159.2f, 169.6f, 153.5f, 172.5f, 146.4f, 173.6f), floatArrayOf(133.8f, 175.5f, 36.2f, 169.2f, 26.8f, 165f), floatArrayOf(22.9f, 163.3f, 20.4f, 159.1f, 19.2f, 155.2f), floatArrayOf(15.6f, 143f, 25.5f, 118f, 37f, 96f))) {
                val from = p; val a = Offset(c[0], c[1]); val b = Offset(c[2], c[3]); p = Offset(c[4], c[5])
                for (i in 1..10) { val t = i / 10f; val q = 1 - t; add(from * (q * q * q) + a * (3 * q * q * t) + b * (3 * q * t * t) + p * (t * t * t)) }
            }
        })
        private fun leg(reach: Float): FloatArray {
            val w = 31f; val r = 12f; val s = .70710678f
            return around(listOf(14f to -w, reach - r to -w, reach to r - w, reach to w - r, reach - r to w, 14f to w).map { (u, v) -> Offset((u - v) * s, (u + v) * s) })
        }
        private fun tail(foot: Float, reach: Float): Path {
            val leg = leg(reach)
            return Path().apply { for (i in 0 until N) { val r = lerp(leg[i], FOOT[i], foot); val x = HUB + cos(angle(i)) * r; val y = HUB + sin(angle(i)) * r; if (i == 0) moveTo(x, y) else lineTo(x, y) }; close() }
        }
    }
}
