package com.elakse.cube.intro

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform

/**
 * The startup animation. The Q appears on its own; it moves over and the letters come out from behind it. It closes into the piece,
 * whose foot pushes them aside, the finished logo stays for a while, and then the face of the piece is a window through which we go
 * into the app. [draw] is one frame over the whole screen and depends on nothing but the time in seconds. The web app has the same
 * one in `CT/assets/intro.js`.
 */
class IntroFilm {
    fun DrawScope.draw(t: Float) = if (t < LEAVE) word(t) else window(at(t, LEAVE, END))

    private fun DrawScope.word(t: Float) {
        drawRect(BRAND)
        centred(unit, -MIDDLE * unit) {
            val k = ease(at(t, CHANGE, CHANGED)); val snug = SNUG * (1 - k); val out = ease(at(t, OUT, OUTSIDE)); val home = MIDDLE - SNUG
            // From behind the Q, the last one first: each is covered by the one before it.
            if (out > 0) { behind(Letters.o, SECOND - snug, 83f, home, out, t < CHANGE); behind(Letters.B, FIRST - snug, 87f, home, out, t < CHANGE) }
            val born = lerp(.86f, 1f, rest(at(t, BORN, BORN + .44f)))
            withTransform({ translate(snug + home * (1 - out)); scale(born, born, Offset.Zero) }) {
                if (t < CHANGE) { drawPath(BACK, BRAND); drawPath(BACK, BRAND, style = RIM); drawPath(BAR, BRAND, style = RIM) }
                mark(HOLE * (1 - k), k, lerp(ROUND, 20f, k), 22 * k, 1f, mix(BRAND, INK, soft(at(t, BORN, BORN + .26f))))
            }
        }
    }
    /** A letter on its way from the middle of the Q, at [home], to its place at [x]. */
    private fun DrawScope.behind(which: Path, x: Float, middle: Float, home: Float, k: Float, rim: Boolean) {
        val s = lerp(.7f, 1f, k)
        withTransform({ translate(lerp(home + SNUG, x + middle, k), BASE * s); scale(s, s, Offset.Zero); translate(-middle, 0f) }) { if (rim) drawPath(which, BRAND, style = RIM); drawPath(which, INK) }
    }

    private fun DrawScope.window(k: Float) {
        val far = maxOf(size.width, size.height) * 1.25f / (200 * unit); val u = unit * lerp(1f, far, k * k * k * (3 - 2 * k))
        val x = size.width / 2 - MIDDLE * unit * (1 - ease(at(k, 0f, .75f))); val y = size.height / 2; val face = Path().apply { box(x, y, 200 * u, 20 * u) }
        clipPath(face, ClipOp.Difference) { drawRect(BRAND); withTransform({ translate(x, y); scale(u, u, Offset.Zero) }) { logo() } }
        val shut = 1 - soft(at(k, 0f, .30f)); if (shut > 0) drawPath(face, INK, shut)
    }

    companion object {
        /** When the way into the app opens, with the finished logo in place. A touch goes straight here. */
        const val LEAVE = 3.36f; const val END = LEAVE + .75f
        private const val BORN = .12f; private const val OUT = .51f; private const val OUTSIDE = 1.11f; private const val CHANGE = 1.46f; private const val CHANGED = 2.06f
        private val BACK = Path().apply { box(0f, 0f, 200f, ROUND) }; private val BAR = tail(0f, REACH)
        /** A rim of ground round each letter, so that one passing behind it never sticks to it. Narrower than the space they end up with. */
        private val RIM = Stroke(24f, join = StrokeJoin.Round)
    }
}
