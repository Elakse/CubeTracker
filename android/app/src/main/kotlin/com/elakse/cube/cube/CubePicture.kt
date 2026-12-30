package com.elakse.cube.cube

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import com.elakse.cube.design.Slider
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
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import com.elakse.cube.feel.Cue
import com.elakse.cube.feel.LocalFeel
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** How a cube is being looked at, in degrees from its usual view. */
@Stable
class Orbit(yaw: Float = 0f, private val free: Boolean = false) {
    var yaw by mutableFloatStateOf(yaw); var pitch by mutableFloatStateOf(0f)
    /** Follows a drag, already in degrees. A [free] one can go right over the top; the others stop before the bottom comes up. True when it has just reached that end. */
    fun drag(x: Float, y: Float): Boolean {
        // Past the poles the cube is upside down, and sideways has to be reversed to keep following the finger.
        val over = free && kotlin.math.cos(Math.toRadians((pitch + REAL_PITCH).toDouble())) < 0
        yaw += if (over) -x else x
        val was = pitch
        pitch = if (free) pitch - y else (pitch - y).coerceIn(LOWEST, HIGHEST)
        return !free && pitch != was && (pitch == LOWEST || pitch == HIGHEST)
    }
    fun reset() { yaw = 0f; pitch = 0f }
    /** Goes on turning for a moment after the finger leaves, at [speed] degrees a second. */
    suspend fun coast(speed: Float) { Animatable(yaw).animateDecay(speed, exponentialDecay(1.6f)) { yaw = value } }
    /** Turns back to the usual view. */
    suspend fun home() { val y = yaw - Math.round(yaw / 360f) * 360f; val p = pitch; if (y != 0f || p != 0f) Animatable(1f).animateTo(0f, spring(.9f, 200f)) { yaw = y * value; pitch = p * value } }

    companion object {
        private const val LOWEST = -60f; private const val HIGHEST = 115f
        /** Degrees for each pixel of a drag over a cube [width] pixels wide. */
        fun perPixel(width: Float) = 144f / width.coerceAtLeast(1f)
    }
}
private const val REAL_PITCH = -31.3f; private const val REAL_YAW = -43.3f; private const val FLAT_PITCH = -28f; private const val FLAT_YAW = -36f
private val CubeLook.flat get() = model == Model.Standard || CubeEngine.broken
/** The camera [CubePicture] is using, to find what is under a finger. */
fun lens(look: CubeLook, orbit: Orbit, size: Size) = if (look.flat) Lens(FLAT_PITCH + orbit.pitch, FLAT_YAW + orbit.yaw, size) else Lens(REAL_PITCH + orbit.pitch, REAL_YAW + orbit.yaw, size, 9.93f, 5.3f)

/** Drag to look around, with a little inertia; a tap goes to [onTap]. */
@Composable
fun Modifier.orbit(orbit: Orbit, onTap: ((Offset, Size) -> Unit)? = null): Modifier {
    val tap by rememberUpdatedState(onTap)
    val scope = rememberCoroutineScope(); val feel = LocalFeel.current
    return pointerInput(orbit) {
        var coast: Job? = null
        awaitEachGesture {
            val down = awaitFirstDown(); down.consume(); coast?.cancel()
            val speed = VelocityTracker().apply { addPosition(down.uptimeMillis, down.position) }
            var moved = 0f; val k = Orbit.perPixel(size.width.toFloat())
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) { change.consume(); break }
                val d = change.positionChange(); moved += d.getDistance(); speed.addPosition(change.uptimeMillis, change.position)
                if (moved > viewConfiguration.touchSlop && orbit.drag(d.x * k, d.y * k)) feel.play(Cue.Limit)
                change.consume()
            }
            if (moved <= viewConfiguration.touchSlop) tap?.invoke(down.position, Size(size.width.toFloat(), size.height.toFloat()))
            else { val v = speed.calculateVelocity().x * k; coast = scope.launch { orbit.coast(v) } }
        }
    }
}

/** How a cube fills its square: the part of the side it is wide, and how far below the middle it sits. */
object Fill {
    const val WIDTH = .868f; const val SINK = .047f
    /** The side of the square in which a cube looks [width] wide. */
    fun side(width: Dp) = width / WIDTH
    /** A cube to look at while its turns are followed: the same on every page that has one. */
    val watched = side(272.dp)
}

/** The cube as chosen in Appearance for its size: a realistic model, or the simple one. */
@Composable
fun CubePicture(pose: Pose, look: CubeLook, orbit: Orbit, modifier: Modifier = Modifier, zoom: Float = 1f) {
    val shade = if (palette.dark) .55f else .20f
    val held = if (!look.shadow) modifier else modifier.drawBehind {
        // A soft shadow on the ground under it.
        val c = Offset(size.width / 2, size.height * .95f)
        scale(1f, .17f, c) { drawCircle(Brush.radialGradient(0f to Color.Black.copy(alpha = shade), .55f to Color.Black.copy(alpha = shade * .45f), 1f to Color.Transparent, center = c, radius = size.width * .42f), size.width * .42f, c) }
    }
    val own = look.on(pose.size)
    if (own.flat) FlatCube(pose, look.vivid, held, FLAT_PITCH + orbit.pitch, FLAT_YAW + orbit.yaw)
    else CubeStage(Scene(pose, own, REAL_PITCH + orbit.pitch, REAL_YAW + orbit.yaw, zoom), held)
}

/** Plays a sequence of moves over a starting position. [made] are the turns the cube makes and [moves] how they are written, which differ when the cube is held turned. */
@Stable
class Player(private val start: Cube, private val made: List<String>, val moves: List<String> = made) {
    /** The cube at rest after each move, worked out once and only if it is seen: a frame just adds the angle of the layer that is turning. */
    private val rests: List<Lazy<Pose>> = made.runningFold(start) { c, m -> c.copy().turn(Turn.of(m, start.size)) }.map { lazy(LazyThreadSafetyMode.NONE) { Pose.of(it) } }
    var step by mutableIntStateOf(0); private set
    private var part by mutableFloatStateOf(0f)
    var playing by mutableStateOf(false); private set
    /** Turns finished by playing, not by moving through it. */
    var turned by mutableIntStateOf(0); private set
    val pose: Pose get() {
        if (step >= moves.size || part == 0f) return rests[step].value
        val eased = part * part * (3 - 2 * part)
        return rests[step].value.turning(Turn.of(made[step], start.size), eased)
    }
    /** The position after every move. */
    val end get() = rests.last().value
    /** The move being made, or the last one made. It changes once a move, not once a frame, for whoever reads it. */
    val current by derivedStateOf { if (part > 0f) step else step - 1 }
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
                while (part >= 1f && step < moves.size) { part -= 1f; step++; turned++ }
                if (step >= moves.size) { part = 0f; playing = false }
            }
            last = now
        }
    }
}
/** Keeps a [Player] moving at [speed] moves per second. When [felt], each turn is a small knock as it falls into place. */
@Composable
fun Drive(player: Player, felt: Boolean = true, speed: () -> Float) {
    val feel = LocalFeel.current
    if (felt) LaunchedEffect(player) { snapshotFlow { player.turned }.drop(1).collect { feel.play(Cue.Turn) } }
    val now by rememberUpdatedState(speed); LaunchedEffect(player, player.playing) { if (player.playing) player.run { now() } }
}

/** The cube of a [player]. Only this is composed again on every frame: a page that read [Player.pose] itself would be rebuilt whole each time. */
@Composable
fun PlayerCube(player: Player, look: CubeLook, orbit: Orbit, modifier: Modifier = Modifier) = CubePicture(player.pose, look, orbit, modifier)

/** Where a [player] is, to drag. Apart from its page for the same reason as [PlayerCube]. */
@Composable
fun PlayerSlider(player: Player, modifier: Modifier = Modifier) = Slider(player.position, player::scrub, "Position", modifier, player.moves.size)

@Composable
fun rememberPlayer(setup: String, moves: String): Player = remember(setup, moves) { Player(runCatching { Cube().apply(setup) }.getOrElse { Cube() }, runCatching { Alg.tokens(moves) }.getOrElse { emptyList() }) }

/** A scramble is always done white up, green in front; the cube is then shown held with the chosen cross below. */
@Composable
fun rememberScramble(scramble: String, cross: String, size: Int = 3): Player = remember(scramble, cross, size) {
    val hold = Cross.turns[cross].orEmpty()
    val moves = runCatching { Alg.tokens(scramble) }.getOrElse { emptyList() }
    val made = Alg.held(scramble, hold)
    if (made.size == moves.size) Player(Cube(size).apply(hold), made, moves) else Player(Cube(size), moves)
}

/** A virtual solve as it was turned, from the scramble on. */
@Composable
fun rememberReplay(scramble: String, replay: String): Player = remember(scramble, replay) { val r = Replay.of(replay); safely { Player(Cube().apply(scramble).apply(r.orientation), r.moves) } }
private inline fun safely(make: () -> Player) = runCatching(make).getOrElse { Player(Cube(), emptyList()) }

/** However long a scramble is, the cube never takes more than this to turn through it, in seconds. */
private const val LONGEST = 1.2f

/** The scramble preview, always white up and green in front, as it is scrambled by hand: the cube turns through the scramble when it changes. Its touches are its owner's business. */
@Composable
fun ScrambleCube(scramble: String, size: Int, look: CubeLook, net: Boolean, animate: Boolean, orbit: Orbit, modifier: Modifier = Modifier) {
    val player = rememberScramble(scramble, "D", size)
    LaunchedEffect(player, net) { if (animate && !net && player.step == 0) player.restart() else player.seek(player.moves.size) }
    Drive(player, felt = false) { maxOf(26f, player.moves.size / LONGEST) }
    Box(modifier) { if (net) CubeNet(player.end, look.vivid, Modifier.fillMaxSize()) else CubePicture(player.pose, look, orbit, Modifier.fillMaxSize()) }
}
