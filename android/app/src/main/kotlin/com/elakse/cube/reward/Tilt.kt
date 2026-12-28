package com.elakse.cube.reward

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.elakse.cube.core.Lean

/** The phone's own movement, for the pieces to follow. It listens only while a card asks for it and the app is in front. */
class Tilt(activity: ComponentActivity) : SensorEventListener, DefaultLifecycleObserver {
    private val manager = activity.getSystemService(SensorManager::class.java)
    private val sensor = manager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
    private val hand = Lean(); private val turn = FloatArray(4)
    private var watchers = 0; private var front = false; private var listening = false; private var last = 0L

    val present get() = sensor != null || posed != null
    private var read by mutableFloatStateOf(0f)
    /** From -1 to 1: which side of the pieces is in view. 0 is the front, 1 their left side. */
    val lean get() = posed ?: read

    init { activity.lifecycle.addObserver(this) }
    fun watch() { watchers++; update() }
    fun leave() { watchers--; update() }
    override fun onResume(owner: LifecycleOwner) { front = true; update() }
    override fun onPause(owner: LifecycleOwner) { front = false; update() }

    private fun update() {
        val want = watchers > 0 && front && sensor != null
        if (want == listening) return
        listening = want
        if (want) { hand.reset(); last = 0; manager?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME) } else { manager?.unregisterListener(this); read = 0f }
    }
    override fun onSensorChanged(event: SensorEvent) {
        SensorManager.getQuaternionFromVector(turn, event.values)
        read = AWAY * hand.read(turn, if (last == 0L) 0f else ((event.timestamp - last) / 1e9f).coerceIn(0f, .1f)); last = event.timestamp
    }
    override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit

    companion object {
        /** The direction. 1: a solid object behind the glass, so with the phone's right side away from you its left side shows. -1: the opposite. */
        private const val AWAY = 1f
        /** Debug previews: holds the phone at an angle. */
        var posed: Float? = null
    }
}

val LocalTilt = staticCompositionLocalOf<Tilt?> { null }
