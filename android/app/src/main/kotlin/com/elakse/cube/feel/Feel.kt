package com.elakse.cube.feel

import android.content.Context
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.elakse.cube.data.FeelSettings
import studio.tacto.haptics.Fx
import studio.tacto.haptics.HapticEngine

/** What the app does in the hand. Screens say what happened with a [Cue] and never talk to the motor. */
interface Feel {
    fun play(cue: Cue)
    /** The finger lands on the timer, and the swell that goes with its light lasts [ms]. [play] or [hush] cut it. */
    fun swell(ms: Int)
    fun hush()
    /** Android's own switch for touch vibration, which always wins. */
    val allowed: Boolean

    object None : Feel { override fun play(cue: Cue) = Unit; override fun swell(ms: Int) = Unit; override fun hush() = Unit; override val allowed get() = true }
}
val LocalFeel = staticCompositionLocalOf<Feel> { Feel.None }

/** The phone's motor. It only moves while the app is in front. */
class PhoneFeel(activity: ComponentActivity) : Feel, DefaultLifecycleObserver {
    private val engine = HapticEngine(activity as Context)
    private var how = FeelSettings()
    private var touched = 0L

    init { activity.lifecycle.addObserver(this) }
    // Only the motor: Tacto's sound is never opened.
    override fun onResume(owner: LifecycleOwner) = engine.setActive(true)
    override fun onPause(owner: LifecycleOwner) = engine.setActive(false)

    fun tune(settings: FeelSettings) { how = settings; engine.enabled = settings.on; engine.intensity = settings.strength; if (!settings.on) engine.cancel() }

    override val allowed get() = engine.systemEnabled()

    override fun play(cue: Cue) {
        if (cue.kind == Cue.Kind.Touch && !how.touch || cue.kind == Cue.Kind.Cube && !how.cube) return
        if (how.landing && cue is Cue.Cubic && cue.underway) return
        // One gesture, one knock: what a tap sets in motion starts in silence, and only its arrival is felt.
        val now = SystemClock.uptimeMillis()
        if ((cue == Cue.Open || cue == Cue.Close || cue == Cue.Away || cue == Cue.Back) && now - touched < 170) return
        if (cue == Cue.Tap || cue == Cue.Release || cue == Cue.Select || cue == Cue.Press) touched = now
        val voice = Voices.of(cue, how.character)
        if (voice.grain != null) engine.grain(voice.grain, voice.value, voice.gap) else engine.play(voice.phrase)
    }

    override fun swell(ms: Int) { val swell = Voices.swell(how.hold, how.character, ms); if (swell == null) play(Cue.Land) else engine.play(swell) }
    override fun hush() = engine.cancel()
}

/** A phrase for the motor, or a grain of a texture: grains that come faster than it can move are merged. */
class Voice(val phrase: Fx = Fx.empty(), val grain: studio.tacto.haptics.Prim? = null, val value: Float = 0f, val gap: Int = 18)
