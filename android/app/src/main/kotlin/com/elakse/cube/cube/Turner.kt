package com.elakse.cube.cube

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import com.elakse.cube.core.Cube
import com.elakse.cube.core.Grip
import com.elakse.cube.core.Ratchet
import com.elakse.cube.core.Spot
import com.elakse.cube.core.Turn
import com.elakse.cube.core.V3
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import com.elakse.cube.feel.Cue
import com.elakse.cube.feel.Feel
import com.elakse.cube.feel.LocalFeel

/** A cube that is turned by hand: the layer follows the finger the way [Ratchet] says and falls into place when let go. */
@Stable
class Turner(private val scope: CoroutineScope, private val feel: Feel) {
    private var cube by mutableStateOf(Cube())
    private var turn by mutableStateOf<Turn?>(null)
    private var at by mutableFloatStateOf(0f)
    private var grip: Grip? = null
    private var next: Cube? = null
    private var settling: Job? = null
    private var ratchet = Ratchet()
    /** The knock of a layer that has not finished falling into place. */
    private var due: Cue? = null

    /** Worked out once a turn: a frame only adds the angle. */
    private val still by derivedStateOf { Pose.of(cube) }
    val pose get() = still.turning(turn, at)

    fun show(cube: Cube) { finish(); this.cube = cube.copy() }
    /** Ends any movement at once, so a quick next turn never waits for the last one. */
    private fun finish() { due?.let(feel::play); due = null; settling?.cancel(); settling = null; next?.let { cube = it }; next = null; turn = null; grip = null; at = 0f }

    fun hold(grip: Grip) { finish(); this.grip = grip; ratchet = Ratchet(); turn = Turn.of(grip.forward); feel.play(Cue.Grab) }
    /** [quarters] is how far the finger has gone by [now]. */
    fun drag(quarters: Float, now: Long) {
        when (ratchet.drag(quarters, now)) { Ratchet.Step.Tooth -> feel.play(Cue.Grain); Ratchet.Step.Notch -> feel.play(Cue.Notch(abs(ratchet.at) > 1.5f)); Ratchet.Step.None -> Unit }
        at = ratchet.at
    }
    /** Lets go at [speed] quarters a second. Returns the move made, or null when the layer goes back. */
    fun release(speed: Float): String? {
        val held = grip ?: return null; grip = null
        val to = ratchet.settle(speed); val far = abs(to - at)
        due = if (far == 0f) null else if (to == 0) Cue.Spring else Cue.Notch(abs(to) > 1)
        val move = held.move(to)
        next = if (move == null) cube else cube.copy().turn(Turn.of(move))
        settling = scope.launch { Animatable(at).animateTo(to.toFloat(), tween((50 + 80 * far).toInt(), easing = FastOutSlowInEasing)) { at = value; if (abs(to - value) < .06f) { due?.let(feel::play); due = null } }; settling = null; finish() }
        return move
    }

    /** Turns through [moves] by itself from [start], [each] milliseconds a turn. */
    suspend fun run(start: Cube, moves: List<String>, each: Int) {
        show(start)
        for (m in moves) {
            val t = Turn.of(m); turn = t
            Animatable(0f).animateTo(1f, tween(each, easing = LinearEasing)) { at = value }
            cube = cube.copy().turn(t); at = 0f; turn = null; feel.play(Cue.Turn)
        }
    }
}

/**
 * Turns a cube like an ordinary touchscreen one. A drag that starts on a sticker turns the layer it points
 * along; anywhere else, or with [locked], it looks around. The touches can come from further out than the cube:
 * [place] is where its picture is among them. A second finger can start before the first lets go.
 * [onMove] gets the move, when the finger began it and when it let go.
 */
@Composable
fun Modifier.turnable(turner: Turner, orbit: Orbit, place: () -> Rect, lens: (Size) -> Lens, locked: Boolean, onMove: (String, Long, Long) -> Unit): Modifier {
    val see by rememberUpdatedState(lens); val still by rememberUpdatedState(locked); val made by rememberUpdatedState(onMove)
    val scope = rememberCoroutineScope(); val feel = LocalFeel.current; val where by rememberUpdatedState(place)
    return pointerInput(turner, orbit) {
        var coast: Job? = null
        awaitEachGesture {
            val touch = Touch(turner, where(), viewConfiguration.touchSlop * .7f); val glide = VelocityTracker(); var looked = false
            val look = 144f / size.width.coerceAtLeast(1)
            touch.begin(awaitFirstDown().also { it.consume(); coast?.cancel() }, see(touch.size), still)
            while (true) {
                val changes = awaitPointerEvent().changes
                changes.firstOrNull { it.changedToDown() && it.id != touch.finger }?.let { touch.end(it.uptimeMillis, made); touch.begin(it, see(touch.size), still) }
                val change = changes.firstOrNull { it.id == touch.finger }
                if (change != null) {
                    if (!change.pressed) touch.end(change.uptimeMillis, made)
                    else if (touch.spot == null) { looked = true; glide.addPosition(change.uptimeMillis, change.position); change.positionChange().let { if (orbit.drag(it.x * look, it.y * look)) feel.play(Cue.Limit) } }
                    else touch.move(change)
                }
                changes.forEach { it.consume() }
                if (changes.none { it.pressed }) break
            }
            touch.end(android.os.SystemClock.uptimeMillis(), made)
            if (looked) { val v = glide.calculateVelocity().x * look; if (abs(v) > 20f) coast = scope.launch { orbit.coast(v) } }
        }
    }
}

/** One finger from landing to leaving. */
private class Touch(private val turner: Turner, private val place: Rect, private val slop: Float) {
    val size = place.size
    var finger = androidx.compose.ui.input.pointer.PointerId(-1); private set
    var spot: Spot? = null; private set
    private var lens: Lens? = null
    private var from = Offset.Zero
    private var began = 0L
    /** How the finger moves on screen for one quarter turn, once it is clear which layer it wants. */
    private var quarter: Offset? = null
    private var speed = VelocityTracker()

    fun begin(change: PointerInputChange, lens: Lens, locked: Boolean) {
        finger = change.id; this.lens = lens; from = change.position; quarter = null; speed = VelocityTracker().also { it.addPosition(change.uptimeMillis, change.position) }
        spot = if (locked) null else lens.pick(change.position - place.topLeft)
    }

    fun move(change: PointerInputChange) {
        speed.addPointerInputChange(change)
        val gone = change.position - from
        val along = quarter
        if (along != null) { turner.drag(share(gone, along), change.uptimeMillis); return }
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
        // A fast flick can arrive whole in one event: only the slop is taken off it.
        from += gone * (slop / gone.getDistance()); began = change.uptimeMillis
        turner.drag(share(change.position - from, quarter!!), change.uptimeMillis)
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
