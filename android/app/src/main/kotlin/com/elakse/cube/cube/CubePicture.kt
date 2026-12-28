package com.elakse.cube.cube

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import com.elakse.cube.design.palette
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import com.elakse.cube.core.Alg
import com.elakse.cube.core.Cube
import com.elakse.cube.core.Replay
import com.elakse.cube.core.Turn
import com.elakse.cube.data.CubeLook
import com.elakse.cube.data.Model
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** How a cube is being looked at, in degrees from its usual view. */
@Stable
class Orbit(yaw: Float = 0f, private val free: Boolean = false) {
    var yaw by mutableFloatStateOf(yaw); var pitch by mutableFloatStateOf(0f)
    /** Follows a drag, already in degrees. A [free] one can go right over the top. */
    fun drag(x: Float, y: Float) {
        // Past the poles the cube is upside down, and sideways has to be reversed to keep following the finger.
        val over = free && kotlin.math.cos(Math.toRadians((pitch + REAL_PITCH).toDouble())) < 0
        yaw += if (over) -x else x
        pitch = if (free) pitch - y else (pitch - y).coerceIn(-60f, 115f)
    }
    fun reset() { yaw = 0f; pitch = 0f }
}
private const val REAL_PITCH = -31.3f; private const val REAL_YAW = -43.3f; private const val FLAT_PITCH = -28f; private const val FLAT_YAW = -36f
private val CubeLook.flat get() = model == Model.Standard || CubeEngine.broken
/** The camera [CubePicture] is using, to find what is under a finger. */
fun lens(look: CubeLook, orbit: Orbit, size: Size) = if (look.flat) Lens(FLAT_PITCH + orbit.pitch, FLAT_YAW + orbit.yaw, size) else Lens(REAL_PITCH + orbit.pitch, REAL_YAW + orbit.yaw, size, 9.93f, 5.3f)

/** Drag to look around, with a little inertia; a tap goes to [onTap]. */
@Composable
fun Modifier.orbit(orbit: Orbit, onTap: ((Offset, Size) -> Unit)? = null): Modifier {
    val tap by rememberUpdatedState(onTap)
    val scope = rememberCoroutineScope()
    return pointerInput(orbit) {
        var coast: Job? = null
        awaitEachGesture {
            val down = awaitFirstDown(); down.consume(); coast?.cancel()
            val speed = VelocityTracker().apply { addPosition(down.uptimeMillis, down.position) }
            var moved = 0f; val k = 90f / size.width.coerceAtLeast(1) * 1.6f
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) { change.consume(); break }
                val d = change.positionChange(); moved += d.getDistance(); speed.addPosition(change.uptimeMillis, change.position)
                if (moved > viewConfiguration.touchSlop) orbit.drag(d.x * k, d.y * k)
                change.consume()
            }
            if (moved <= viewConfiguration.touchSlop) tap?.invoke(down.position, Size(size.width.toFloat(), size.height.toFloat()))
            else { val v = speed.calculateVelocity().x * k; coast = scope.launch { Animatable(orbit.yaw).animateDecay(v, exponentialDecay(1.6f)) { orbit.yaw = value } } }
        }
    }
}

/** The cube as chosen in Appearance: a realistic model, or the simple one. */
@Composable
fun CubePicture(pose: Pose, look: CubeLook, orbit: Orbit, modifier: Modifier = Modifier, zoom: Float = 1f) {
    val shade = if (palette.dark) .55f else .20f
    val held = if (!look.shadow) modifier else modifier.drawBehind {
        // A soft shadow on the ground under it.
        val c = Offset(size.width / 2, size.height * .95f)
        scale(1f, .17f, c) { drawCircle(Brush.radialGradient(0f to Color.Black.copy(alpha = shade), .55f to Color.Black.copy(alpha = shade * .45f), 1f to Color.Transparent, center = c, radius = size.width * .42f), size.width * .42f, c) }
    }
    if (look.flat) FlatCube(pose, look.vivid, held, FLAT_PITCH + orbit.pitch, FLAT_YAW + orbit.yaw)
    else CubeStage(Scene(pose, look, REAL_PITCH + orbit.pitch, REAL_YAW + orbit.yaw, zoom), held)
}

/** Plays a sequence of moves over a starting position. [made] are the turns the cube makes and [moves] how they are written, which differ when the cube is held turned. */
@Stable
class Player(start: Cube, private val made: List<String>, val moves: List<String> = made) {
    private val states: List<Cube> = buildList { var c = start; add(c); for (m in made) { c = c.copy().turn(Turn.of(m)); add(c) } }
    var step by mutableIntStateOf(0); private set
    private var part by mutableFloatStateOf(0f)
    var playing by mutableStateOf(false); private set
    val pose: Pose get() {
        if (step >= moves.size || part == 0f) return Pose.of(states[step])
        val eased = part * part * (3 - 2 * part)
        return Pose(states[step].colours(), Turn.of(made[step]), eased)
    }
    /** The position after every move. */
    val end = Pose.of(states.last())
    /** The move being made, or the last one made. */
    val current get() = if (part > 0f) step else step - 1
    /** Position from 0 to 1, for a slider. */
    val position get() = if (moves.isEmpty()) 1f else (step + part) / moves.size
    val atEnd get() = step >= moves.size

    fun seek(to: Int) { playing = false; step = to.coerceIn(0, moves.size); part = 0f }
    fun scrub(at: Float) { playing = false; val x = at.coerceIn(0f, 1f) * moves.size; step = x.toInt().coerceAtMost(moves.size); part = if (step == moves.size) 0f else x - step }
    fun toggle() { if (playing) playing = false else { if (atEnd) { step = 0; part = 0f }; playing = true } }
    fun restart() { step = 0; part = 0f; playing = true }

    internal suspend fun run(speed: () -> Float) {
        var last = 0L
        while (playing) withFrameNanos { now ->
            if (last != 0L) {
                part += (now - last) / 1e9f * speed()
                while (part >= 1f && step < moves.size) { part -= 1f; step++ }
                if (step >= moves.size) { part = 0f; playing = false }
            }
            last = now
        }
    }
}
/** Keeps a [Player] moving at [speed] moves per second. */
@Composable
fun Drive(player: Player, speed: () -> Float) { val now by rememberUpdatedState(speed); LaunchedEffect(player, player.playing) { if (player.playing) player.run { now() } } }

@Composable
fun rememberPlayer(setup: String, moves: String): Player = remember(setup, moves) { Player(runCatching { Cube().apply(setup) }.getOrElse { Cube() }, runCatching { Alg.tokens(moves) }.getOrElse { emptyList() }) }

/** A scramble is always done white up, green in front; the cube is then shown held with the chosen cross below. */
@Composable
fun rememberScramble(scramble: String, cross: String): Player = remember(scramble, cross) {
    val hold = Cross.turns[cross].orEmpty()
    val moves = runCatching { Alg.tokens(scramble) }.getOrElse { emptyList() }
    val made = if (hold.isEmpty()) moves else Alg.tokens(Alg.normalize(Alg.inverse(hold) + " " + scramble))
    if (made.size == moves.size) Player(Cube().apply(hold), made, moves) else Player(Cube(), moves)
}

/** A virtual solve as it was turned, from the scramble on. */
@Composable
fun rememberReplay(scramble: String, replay: String): Player = remember(scramble, replay) { val r = Replay.of(replay); safely { Player(Cube().apply(scramble).apply(r.orientation), r.moves) } }
private inline fun safely(make: () -> Player) = runCatching(make).getOrElse { Player(Cube(), emptyList()) }

/** The scramble preview, always white up and green in front, as it is scrambled by hand: the cube turns through the scramble when it changes, and a tap unfolds it. */
@Composable
fun ScrambleCube(scramble: String, look: CubeLook, net: Boolean, animate: Boolean, modifier: Modifier = Modifier, onFlip: () -> Unit) {
    val player = rememberScramble(scramble, "D")
    val orbit = remember { Orbit() }
    LaunchedEffect(player, net) { if (animate && !net && player.step == 0) player.restart() else player.seek(player.moves.size) }
    Drive(player) { 26f }
    Box(modifier.orbit(orbit) { _, _ -> onFlip() }) { if (net) CubeNet(player.end, look.vivid, Modifier.fillMaxSize()) else CubePicture(player.pose, look, orbit, Modifier.fillMaxSize()) }
}
