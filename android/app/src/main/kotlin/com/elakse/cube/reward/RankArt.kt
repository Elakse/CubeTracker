package com.elakse.cube.reward

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.elakse.cube.core.Between
import com.elakse.cube.core.Sheet
import com.elakse.cube.core.Shot
import com.elakse.cube.core.Swing
import com.elakse.cube.core.Turntable
import com.elakse.cube.design.LocalMotion
import com.elakse.cube.reward.RankPictures.Detail
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first

/**
 * Where banner and piece go. Both are sized by the card's height and pinned to its right edge, so the shadow on the banner
 * stays under its piece at any width. The numbers are the ones the pictures were rendered with (CT/tools/ranks/README.md).
 */
class RankStage(size: Size, private val top: Float, private val shift: Float) {
    private val high = size.height - top; private val wide = high * ASPECT; private val left = size.width - wide + shift
    val area = Rect(left, top, left + wide, top + high)
    fun piece(scale: Float = 1f) = Rect(Offset(left + wide * AT_X, top + high * AT_Y), high * TALL * scale / 2)
    fun piece(pose: RankPose) = piece(pose.scale).let { val w = it.width * (1 + pose.squash); val h = it.height * (1 - pose.squash); Rect(Offset(it.center.x - w / 2, it.center.y - h / 2 + it.height * pose.fall), Size(w, h)) }
    /** The banner; whatever it does not reach, above it or beside it, continues in its reflection. */
    fun cloth(picture: ImageBitmap) = ShaderBrush(BitmapShader(picture.asAndroidBitmap(), Shader.TileMode.MIRROR, Shader.TileMode.MIRROR).apply {
        filterMode = BitmapShader.FILTER_MODE_LINEAR
        setLocalMatrix(Matrix().apply { setScale(wide / picture.width, high / picture.height); postTranslate(left, top) })
    })

    companion object {
        private const val ASPECT = 3.5f; private const val TALL = 1.25f; private const val AT_X = .82857f; private const val AT_Y = .52f
        /** How much of a card's right side the piece takes, for a stage this high. The words get the rest. */
        fun taken(high: Dp, shift: Dp = 0.dp) = high * (ASPECT * .31f) - shift
    }
}

/** What a piece is doing: the frames it is between, how large, how visible, how much of its shadow has arrived, how far it is above its place (in pieces) and how squashed. */
class RankPose(val seen: Between, val scale: Float = 1f, val alpha: Float = 1f, val near: Float = 1f, val fall: Float = 0f, val squash: Float = 0f)

/**
 * The picture of a rank: its banner, its piece, and quiet behind the words. Level 0 is the mould, with a pellet of clay for
 * each solve. The piece follows the phone's tilt while [follow]. [top] is room above for the clock.
 */
@Composable
fun RankArt(level: Int, modifier: Modifier = Modifier, rusty: Boolean = false, pellets: Int = 0, detail: Detail = Detail.Full, top: Dp = 0.dp, shift: Dp = 0.dp, follow: Boolean = LocalMotion.current) {
    val sheet = if (rusty) Sheet.Rusty else Sheet.Sway
    val frames = if (level == 0) null else rankSheet(RankLook.of(level).name, sheet, detail, follow && LocalMotion.current && LocalTilt.current?.present == true)
    val at = swinging(rusty, frames != null)
    RankScene(level, modifier, rusty, pellets, detail, top, shift, { if (it == sheet) frames else null }) { RankPose(Turntable.sway(at(), sheet)) }
}

/** Follows the tilt while [live]; the answer is for [Turntable.sway]. Asks for frames only while something moves. */
@Composable
fun swinging(rusty: Boolean, live: Boolean): () -> Float {
    val tilt = LocalTilt.current; val swing = remember(rusty) { Swing(rusty) }; var at by remember(rusty) { mutableFloatStateOf(swing.at) }
    if (live && tilt != null) {
        DisposableEffect(tilt) { tilt.watch(); onDispose { tilt.leave() } }
        LaunchedEffect(tilt, swing) {
            fun target() = (tilt.lean + 1) / 2
            var last = 0L
            while (true) {
                if (swing.settled(target())) { snapshotFlow(::target).first { !swing.settled(it) }; last = 0L }
                withFrameNanos { now -> if (last != 0L) swing.step(target(), ((now - last) / 1e9f).coerceAtMost(.05f)); last = now; at = swing.at }
            }
        }
    }
    return { at }
}

/** What [RankScene] is made of, from back to front. */
private enum class Layer { Ground, Piece, Quiet }

/**
 * Draws a rank in any [pose], with whichever [sheets] are at hand; without the one it needs, the piece stays at rest. While it
 * is [arriving], its [RankWorld] works on the piece and lights the card, [clock] seconds in.
 */
@Composable
fun RankScene(level: Int, modifier: Modifier, rusty: Boolean = false, pellets: Int = 0, detail: Detail = Detail.Full, top: Dp = 0.dp, shift: Dp = 0.dp, sheets: (Sheet) -> ImageBitmap? = { null }, arriving: Boolean = false, clock: () -> Float = { 0f }, pose: () -> RankPose) {
    val look = RankLook.of(level, rusty); val old = if (rusty) "-rusty" else ""
    val banner = rankStill("${look.name}-banner$old", detail); val bare = rankStill(if (arriving) "${look.name}-empty" else null, detail)
    val still = rankStill(if (level == 0) null else look.name + old, detail); val clay = if (level == 0) clay(pellets) else null
    val whole = banner != null && (still != null || level == 0)
    val shown by animateFloatAsState(if (whole) 1f else 0f, tween(200), label = "rank")

    fun Modifier.layers(which: Set<Layer>) = drawWithCache {
        val stage = RankStage(size, top.toPx(), shift.toPx())
        val ground = banner?.let(stage::cloth); val empty = bare?.let(stage::cloth)
        val scrim = Brush.horizontalGradient(0f to look.low, .26f to look.low.copy(alpha = .82f), .46f to look.low.copy(alpha = .36f), .64f to look.low.copy(alpha = 0f))
        onDrawBehind {
            if (Layer.Ground in which) drawRect(look.low)
            if (!whole) return@onDrawBehind
            val now = if (level == 0) null else pose()
            if (Layer.Ground in which) { if (empty != null && now != null && now.near < 1f) { drawRect(empty, alpha = shown); drawRect(ground!!, alpha = now.near) } else drawRect(ground!!, alpha = shown) }
            if (Layer.Piece in which) {
                if (now != null && still != null) piece(still, sheets, stage.piece(now), now, shown)
                clay?.let { drawImage(it, dstOffset = stage.area.topLeft.round(), dstSize = IntSize(stage.area.width.roundToInt(), stage.area.height.roundToInt()), alpha = shown) }
            }
            if (Layer.Quiet in which) {
                drawRect(scrim)
                // Where the reflection begins, the pattern turns back: quiet there too.
                if (stage.area.top > 0) drawRect(Brush.verticalGradient(.55f to look.low, 1f to look.low.copy(alpha = 0f), endY = stage.area.top * 1.12f), size = Size(size.width, stage.area.top * 1.12f))
            }
        }
    }

    val world = if (arriving && level > 0) RankWorld.of(look.name) else null
    if (world == null) { Spacer(modifier.layers(Layer.entries.toSet())); return }
    val paint = remember(world) { world.piece?.let(::RuntimeShader) }; val glow = remember(world) { world.glow?.let(::RuntimeShader) }
    val shape = remember(still) { still?.let(::softened) }
    Box(modifier) {
        Spacer(Modifier.fillMaxSize().layers(setOf(Layer.Ground)))
        Spacer(Modifier.fillMaxSize().graphicsLayer {
            renderEffect = paint?.let { val at = RankStage(size, top.toPx(), shift.toPx()).piece(pose()); it.setFloatUniform("uPiece", at.center.x, at.center.y, at.width); it.setFloatUniform("uT", clock()); RenderEffect.createRuntimeShaderEffect(it, "content").asComposeRenderEffect() }
        }.layers(setOf(Layer.Piece)))
        Canvas(Modifier.fillMaxSize()) {
            val at = RankStage(size, top.toPx(), shift.toPx()).piece(); val t = clock()
            if (glow != null && shape != null && whole) {
                glow.setFloatUniform("uPiece", at.center.x, at.center.y, at.width); glow.setFloatUniform("uT", t); glow.setFloatUniform("uUnit", 1.dp.toPx())
                glow.setFloatUniform("uShapeSize", shape.width.toFloat(), shape.height.toFloat()); glow.setInputShader("uShape", BitmapShader(shape, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR })
                drawRect(ShaderBrush(glow), blendMode = BlendMode.Plus)
            }
            world.sparks?.run { draw(t, at.center, at.width) }
        }
        Spacer(Modifier.fillMaxSize().layers(setOf(Layer.Quiet)))
    }
}

/** The outline of a piece gone soft, for the light around it: so few pixels that they melt into each other. */
private fun softened(picture: ImageBitmap): Bitmap {
    val plain = picture.asAndroidBitmap().let { if (it.config == Bitmap.Config.HARDWARE) it.copy(Bitmap.Config.ARGB_8888, false) else it }
    var small = plain; while (small.width > 12) small = Bitmap.createScaledBitmap(small, maxOf(12, small.width / 2), maxOf(12, small.height / 2), true)
    return small
}

/** Counting the pellets takes a moment, so the ones already there stay until the new picture is ready. */
@Composable
private fun clay(count: Int): ImageBitmap? {
    val assets = LocalContext.current.assets
    return produceState<ImageBitmap?>(null, count) { value = RankPictures.pellets(assets, count) }.value
}

private fun Offset.round() = IntOffset(x.roundToInt(), y.roundToInt())

/** Two neighbouring frames blended. The one at rest is drawn from the still, which is sharper. */
private fun DrawScope.piece(still: ImageBitmap, sheets: (Sheet) -> ImageBitmap?, at: Rect, pose: RankPose, shown: Float) {
    fun draw(shot: Shot?, alpha: Float, mode: BlendMode = BlendMode.SrcOver) {
        val sheet = shot?.takeIf { !it.still }?.sheet; val picture = sheet?.let(sheets)
        val w = if (picture == null) still.width else picture.width / sheet.across; val i = if (picture == null) 0 else shot.frame; val across = sheet?.across ?: 1
        drawImage(picture ?: still, IntOffset(i % across * w, i / across * w), IntSize(w, w), at.topLeft.round(), IntSize(at.width.roundToInt(), at.height.roundToInt()), alpha, blendMode = mode)
    }
    val (a, b, mix) = pose.seen; val alpha = shown * pose.alpha
    if (sheets(a.sheet) == null || sheets(b.sheet) == null) return draw(null, alpha)
    if (mix < .004f) return draw(a, alpha)
    // Added together on a layer of their own, so what both frames share stays solid.
    val canvas = drawContext.canvas; canvas.saveLayer(at, Paint().also { it.alpha = alpha })
    draw(a, 1 - mix); draw(b, mix, BlendMode.Plus)
    canvas.restore()
}
