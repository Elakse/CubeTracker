package com.elakse.cube.feel

import androidx.compose.animation.core.FastOutSlowInEasing
import com.elakse.cube.data.Character
import com.elakse.cube.data.Hold
import studio.tacto.haptics.Env
import studio.tacto.haptics.Fx
import studio.tacto.haptics.Prim

/**
 * How every [Cue] feels, all in one place. Values are 0 to 1; the engine keeps them above what a finger can notice and
 * applies the strength from Settings. Adapted from Uaverse's vocabulary (pulso-kit, `TactoCues`).
 */
object Voices {
    /** The materials of a character: what knocks, what ticks, what lands. */
    private class Hand(val knock: Prim, val tick: Prim, val gain: Float, val sharp: Float)
    private fun hand(c: Character) = when (c) {
        Character.Crisp -> Hand(Prim.CLICK, Prim.TICK, 1f, .85f)
        Character.Soft -> Hand(Prim.TICK, Prim.LOW_TICK, .75f, .35f)
        Character.Deep -> Hand(Prim.THUD, Prim.LOW_TICK, .9f, .1f)
    }

    fun of(cue: Cue, character: Character): Voice {
        val h = hand(character)
        fun knock(v: Float, priority: Int = 2) = Fx.of(h.knock, v * h.gain).priority(priority)
        fun tick(v: Float, priority: Int = 2) = Fx.of(h.tick, v * h.gain).priority(priority)
        fun grain(v: Float, gap: Int = 18) = Voice(grain = h.tick, value = v * h.gain, gap = gap)
        return when (cue) {
            Cue.Tap -> Voice(knock(.45f))
            Cue.Press -> Voice(knock(.55f))
            Cue.Release -> Voice(tick(.45f))
            Cue.Select -> Voice(knock(.6f))
            is Cue.Toggle -> Voice(if (cue.on) knock(.95f) else Fx.of(Prim.LOW_TICK, .85f * h.gain))
            Cue.Tooth -> grain(.3f)
            Cue.Stop -> Voice(knock(.5f))
            Cue.Limit -> Voice(tick(1f))
            Cue.Open -> Voice(Fx.of(Prim.QUICK_RISE, .4f * h.gain))
            Cue.Close -> Voice(Fx.of(Prim.QUICK_FALL, .4f * h.gain))
            is Cue.Settle -> Voice(Fx.of(Prim.THUD, (.2f + .5f * cue.weight) * h.gain))
            is Cue.Edge -> Voice(if (cue.past) knock(1f) else tick(.4f))
            is Cue.Latch -> Voice(if (cue.on) knock(.9f).then(Prim.LOW_TICK, .5f * h.gain, 18) else tick(.4f))
            is Cue.Reveal -> Voice(tick((.55f - .03f * cue.index).coerceAtLeast(.3f), 1))
            Cue.Away -> Voice(Fx.of(Prim.SPIN, .45f * h.gain))
            Cue.Back -> Voice(Fx.of(Prim.QUICK_RISE, .5f * h.gain).then(h.knock, .6f * h.gain, 0))

            Cue.Grab -> Voice(tick(.35f, 1))
            Cue.Grain -> grain(.28f, 16)
            is Cue.Notch -> Voice(knock(if (cue.double) 1f else .85f).then(Prim.LOW_TICK, (if (cue.double) .8f else .45f) * h.gain, 12))
            Cue.Spring -> Voice(Fx.of(Prim.LOW_TICK, .5f * h.gain).priority(1))
            Cue.Turn -> grain(.4f, 24)

            Cue.Land -> Voice(tick(.55f))
            Cue.Ready -> Voice(knock(1f, 3).then(Prim.LOW_TICK, .6f * h.gain, 14))
            Cue.Go -> Voice(Fx.of(Prim.TICK, h.gain).priority(3))
            Cue.Finish -> Voice(Fx.of(Prim.CLICK, 1f).then(Prim.THUD, .9f, 0).priority(3))
            Cue.Call -> Voice(knock(.7f, 3).then(h.knock, .7f * h.gain, 90))

            Cue.Solved -> Voice(Fx.of(Prim.THUD, .85f).then(Prim.CLICK, 1f, 18).then(Prim.TICK, .5f, 70).priority(3))
            Cue.Success -> Voice(Fx.of(Prim.TICK, .6f).then(Prim.CLICK, 1f, 70).priority(3))
            Cue.Mistake -> Voice(Fx.of(Prim.LOW_TICK, 1f).then(Prim.LOW_TICK, 1f, 55).then(Prim.THUD, .7f, 45).priority(3))
        }
    }

    /** How strong the swell is once a [part] of the hold has gone: the same curve as the light that covers the screen. */
    fun rise(part: Float) = .10f + .58f * FastOutSlowInEasing.transform(part.coerceIn(0f, 1f))
    /** When the knocks of the other pattern fall, as parts of the hold. */
    val BEATS = floatArrayOf(.18f, .46f, .66f, .82f)

    /** The finger landing and what accompanies a hold of [ms], or null when only the landing is felt. It has to give way to [Cue.Ready]. */
    fun swell(hold: Hold, character: Character, ms: Int): Fx? {
        val h = hand(character)
        return when (hold) {
            Hold.Rise -> {
                // The finger lands first, and from there it grows.
                val steps = 7; val env = Env.from(h.sharp).to(.55f * h.gain, h.sharp, 20).to(rise(0f) * h.gain, h.sharp * .4f, 20)
                for (i in 1..steps) { val k = i / steps.toFloat(); env.to(rise(k) * h.gain, h.sharp * (.4f + .6f * k), (ms - 40) / steps) }
                Fx.env(env.end(20)).priority(1)
            }
            Hold.Beat -> Fx.of(h.tick, .55f * h.gain).priority(1).also { fx -> var last = 0f; BEATS.forEachIndexed { i, at -> fx.then(Prim.LOW_TICK, (.45f + .15f * i) * h.gain, (((at - last) * ms).toInt() - 12).coerceAtLeast(0)); last = at } }
            Hold.Quiet -> null
        }
    }
}
