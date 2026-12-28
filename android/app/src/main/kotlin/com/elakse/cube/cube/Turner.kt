package com.elakse.cube.cube

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import com.elakse.cube.core.Cube
import com.elakse.cube.core.Grip
import com.elakse.cube.core.Spot
import com.elakse.cube.core.Turn
import com.elakse.cube.core.V3
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** A cube that is turned by hand: the layer follows the finger and falls into place when let go. */
@Stable
class Turner(private val scope: CoroutineScope) {
    private var cube by mutableStateOf(Cube())
    private var turn by mutableStateOf<Turn?>(null)
    private var at by mutableFloatStateOf(0f)
    private var grip: Grip? = null
    private var next: Cube? = null
    private var settling: Job? = null

    val pose get() = Pose(cube.colours(), turn, at)

    fun show(cube: Cube) { finish(); this.cube = cube.copy() }
    /** Ends any movement at once, so a quick next turn never waits for the last one. */
    private fun finish() { settling?.cancel(); settling = null; next?.let { cube = it }; next = null; turn = null; grip = null; at = 0f }

    fun hold(grip: Grip) { finish(); this.grip = grip; turn = Turn.of(grip.forward) }
    /** [quarters] is how far the finger has taken the layer. */
    fun drag(quarters: Float) { at = quarters.coerceIn(-2f, 2f) }
    /** Lets go at [speed] quarters a second. Returns the move made, or null when the layer goes back. */
    fun release(speed: Float): String? {
        val held = grip ?: return null; grip = null
        val aim = at + speed * .08f
        val to = if (abs(aim) < .28f) 0 else (sign(aim) * abs(aim).roundToInt().coerceIn(1, 2)).toInt()
        val move = held.move(to)
        next = if (move == null) cube else cube.copy().turn(Turn.of(move))
        settling = scope.launch { Animatable(at).animateTo(to.toFloat(), tween((60 + 70 * abs(to - at)).toInt(), easing = FastOutSlowInEasing)) { at = value }; settling = null; finish() }
        return move
    }
}

/**
 * Turns a cube like an ordinary touchscreen one. A drag that starts on a sticker turns the layer it points
 * along; anywhere else, or with [locked], it looks around. A second finger can start before the first lets go.
 * [onMove] gets the move, when the finger began it and when it let go.
 */
@Composable
fun Modifier.turnable(turner: Turner, orbit: Orbit, lens: (Size) -> Lens, locked: Boolean, onMove: (String, Long, Long) -> Unit): Modifier {
    val see by rememberUpdatedState(lens); val still by rememberUpdatedState(locked); val made by rememberUpdatedState(onMove)
    return pointerInput(turner, orbit) {
        awaitEachGesture {
            val touch = Touch(turner, Size(size.width.toFloat(), size.height.toFloat()), viewConfiguration.touchSlop * .7f)
            val look = 144f / size.width.coerceAtLeast(1)
            touch.begin(awaitFirstDown().also { it.consume() }, see(touch.size), still)
            while (true) {
                val changes = awaitPointerEvent().changes
                changes.firstOrNull { it.changedToDown() && it.id != touch.finger }?.let { touch.end(it.uptimeMillis, made); touch.begin(it, see(touch.size), still) }
                val change = changes.firstOrNull { it.id == touch.finger }
                if (change != null) {
                    if (!change.pressed) touch.end(change.uptimeMillis, made)
                    else if (touch.spot == null) change.positionChange().let { orbit.drag(it.x * look, it.y * look) }
                    else touch.move(change)
                }
                changes.forEach { it.consume() }
                if (changes.none { it.pressed }) break
            }
            touch.end(android.os.SystemClock.uptimeMillis(), made)
        }
    }
}

/** One finger from landing to leaving. */
private class Touch(private val turner: Turner, val size: Size, private val slop: Float) {
    var finger = androidx.compose.ui.input.pointer.PointerId(-1); private set
    var spot: Spot? = null; private set
    private var lens: Lens? = null
    private var from = Offset.Zero
    private var began = 0L
    /** How the finger moves on screen for one quarter turn, once it is clear which layer it wants. */
    private var quarter: Offset? = null
    private var speed = VelocityTracker()

    fun begin(change: PointerInputChange, lens: Lens, locked: Boolean) {
        finger = change.id; this.lens = lens; from = change.position; quarter = null; speed = VelocityTracker()
        spot = if (locked) null else lens.pick(change.position)
    }

    fun move(change: PointerInputChange) {
        speed.addPosition(change.uptimeMillis, change.position)
        val gone = change.position - from
        val along = quarter
        if (along != null) { turner.drag(share(gone, along)); return }
        if (gone.getDistance() < slop) return
        // The two directions the sticker can go, as seen on screen; the finger is split between them.
        val s = spot!!; val right = onScreen(s, s.face.right); val down = onScreen(s, s.face.down)
        val cross = right.x * down.y - right.y * down.x; if (abs(cross) < 1f) return
        val a = (gone.x * down.y - gone.y * down.x) / cross; val b = (right.x * gone.y - right.y * gone.x) / cross
        val sideways = abs(a) * right.getDistance() >= abs(b) * down.getDistance()
        val sign = if ((if (sideways) a else b) < 0) -1 else 1
        val step = (if (sideways) right else down) * sign.toFloat()
        // A side seen at a slant moves few pixels; without a floor its layers would fly off.
        val least = minOf(size.width, size.height) / 5.4f * .6f
        quarter = step * (QUARTER * maxOf(1f, least / step.getDistance().coerceAtLeast(1f)))
        turner.hold(Grip.of(s, (if (sideways) s.face.right else s.face.down) * sign))
        from = change.position; began = change.uptimeMillis
    }

    fun end(time: Long, made: (String, Long, Long) -> Unit) {
        val along = quarter
        if (along != null) { val v = speed.calculateVelocity(); turner.release(share(Offset(v.x, v.y), along))?.let { made(it, began, time) } }
        quarter = null; spot = null; finger = androidx.compose.ui.input.pointer.PointerId(-1)
    }

    private fun share(d: Offset, along: Offset) = (d.x * along.x + d.y * along.y) / along.getDistanceSquared().coerceAtLeast(1f)
    private fun onScreen(s: Spot, way: V3): Offset {
        val n = s.face.normal; val x = s.cubie.x + n.x * .5f; val y = s.cubie.y + n.y * .5f; val z = s.cubie.z + n.z * .5f; val see = lens!!
        return see.project(x + way.x * .5f, y + way.y * .5f, z + way.z * .5f) - see.project(x - way.x * .5f, y - way.y * .5f, z - way.z * .5f)
    }
    private companion object { /** Cubie widths the finger travels for a quarter turn. */ const val QUARTER = 1.7f }
}
