package com.elakse.cube.core

import kotlin.math.abs
import kotlin.math.sign

/**
 * How a layer follows the finger. Every quarter is a notch, the one it started in included: the layer goes with the finger
 * up to the next one, falls into place there and stays for an instant, and only a finger that keeps going takes it on, either
 * way. So a turn that is pulled back is felt arriving home just like a finished one, and can go on to the other side. Letting
 * go never adds a quarter that the layer was not already on its way to, so a quick flick is always a single turn.
 *
 * Travel is measured in quarters of finger movement; [at] is where the layer is, in quarters too.
 */
class Ratchet {
    enum class Step { None, /** Teeth passing under the finger. */ Tooth, /** It has just fallen into a quarter, or back into the one it left. */ Notch }

    var at = 0f; private set
    /** The quarter it rests in, or the one it left last. */
    private var home = 0
    /** Whether it is held in [home] for the instant after arriving. At the start nothing holds it. */
    private var held = false
    private var since = 0L
    /** The travel at which it left [home], which way it went and how far it has been from there. */
    private var from = 0f
    private var way = 0f
    private var most = 0f
    private var tooth = 0

    fun drag(travel: Float, now: Long): Step {
        if (held) {
            // While it is held, a finger that rushes on only spends its travel.
            if (now - since < DWELL) { from = travel; return Step.None }
            val gone = travel - from
            if (abs(gone) <= REST) return Step.None
            from = travel - sign(gone) * (abs(gone) - REST)
            // There is nothing past the second quarter: the finger can turn back from wherever it is.
            if (home * gone > 0 && abs(home) == LAST) { from = travel; return Step.None }
            held = false; way = 0f; most = 0f
        }
        val gone = travel - from
        if (gone == 0f && way == 0f) return Step.None
        if (gone * way <= 0) {
            // A tremble right after leaving is not a way back.
            if (way != 0f && most > LEFT) return land(home, travel, now)
            way = sign(gone); most = 0f
        }
        val far = abs(gone); most = maxOf(most, far)
        val length = if (home == 0 || home * way < 0) CATCH else AGAIN
        // However much arrives at once, no quarter is ever jumped over.
        if (far >= length) return land(home + way.toInt(), travel, now)
        at = home + way * fall(far / length)
        val teeth = (at * TEETH).toInt()
        return if (teeth != tooth) { tooth = teeth; Step.Tooth } else Step.None
    }

    private fun land(quarter: Int, travel: Float, now: Long): Step {
        home = quarter; at = quarter.toFloat(); from = travel; since = now; held = true; tooth = quarter * TEETH
        return Step.Notch
    }

    /** Where it ends when the finger leaves at [speed] quarters a second. */
    fun settle(speed: Float): Int {
        val way = sign(at).toInt(); val far = abs(at); val push = speed * way
        if (far == 0f) return 0
        val done = far.toInt(); val part = far - done
        if (part == 0f) return way * done
        val on = if (done == 0) (part > .36f && push > -FLICK) || (part > .06f && push > FLICK) else part > MEANT && push > -FLICK
        return way * (done + if (on) 1 else 0)
    }

    companion object {
        /** From here the layer falls into the quarter by itself. */
        const val CATCH = .86f
        /** Travel that does nothing once it is in. */
        const val REST = .12f
        /** Travel from the first quarter to the second. */
        const val AGAIN = 1f
        /** How long it stays in the notch however fast the finger goes, in milliseconds. */
        const val DWELL = 34L
        const val FLICK = 1.6f
        /** How far into the second quarter a finger has to leave for it to count. The pause is short, so this is what tells a long flick from a double. */
        const val MEANT = .6f
        /** How far it has to have been for coming back to be an arrival. */
        const val LEFT = .1f
        private const val LAST = 2
        private const val TEETH = 6

        /** Goes with the finger and speeds up at the end, like a magnet. Never reaches 1 before its time. */
        private fun fall(x: Float): Float { val pull = ((x - .7f) / .3f).coerceIn(0f, 1f); return minOf(x * .92f + .08f * pull * pull, .999f) }
    }
}
