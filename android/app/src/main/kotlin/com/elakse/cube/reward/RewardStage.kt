package com.elakse.cube.reward

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.elakse.cube.core.Effect
import com.elakse.cube.core.Reward
import com.elakse.cube.data.TimerStyle
import com.elakse.cube.design.Inter
import com.elakse.cube.design.Label
import com.elakse.cube.design.LocalMotion
import com.elakse.cube.design.Palette
import com.elakse.cube.design.palette
import com.elakse.cube.feel.Cue
import com.elakse.cube.feel.LocalFeel
import com.elakse.cube.ui.settings
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay

/**
 * How long each effect moves, in seconds, and when what it has to say arrives. After that the words stay a while.
 * The time is always the subject: an effect happens to it, one idea each, and shorter the more often it is seen.
 */
private enum class Act(val length: Float, val says: Float) {
    Ripple(.7f, 9f), Compass(1.7f, 9f), Cloth(1.15f, 9f), Slip(2.15f, 9f), Heavy(2.4f, 9f), Glass(3.2f, 2.37f), Level(3.4f, 3.0f), Spectrum(2f, 9f), Dive(3.1f, 1.55f), Surface(3.1f, 1.37f);
    companion object {
        fun of(effect: Effect, style: TimerStyle) = when (effect) {
            Effect.Accident -> Slip; Effect.Thud -> Heavy; Effect.Shatter -> Glass; Effect.Settle -> Level; Effect.Prism -> Spectrum
            Effect.Breach -> Dive; Effect.Seal -> Surface; else -> stop(style)
        }
        /** How an ordinary solve ends. */
        private fun stop(style: TimerStyle) = when (style) { TimerStyle.Water -> Ripple; TimerStyle.Seconds -> Compass; TimerStyle.Thread -> Cloth }
    }
    /** Whether something stays to be read when the movement ends. */
    val speaks get() = says < 9f || this == Spectrum
}
/** How long the words stay if nobody touches the screen. */
private const val STAY = 5000L

/** The time an effect is about and the room it has for its words, in pixels; [unit] is one dp and [tall] the size of the figures. */
@Stable
internal class Scene(val time: Rect, val room: Rect, val screen: Size, val unit: Float, val tall: Float) {
    val middle = time.center
    /** The top of the figures and the line they stand on, in dp from the middle. */
    val cap = -tall * .37f; val foot = tall * .37f; val wide = time.width / unit
    /** A circle with room for the time, in dp. */
    val round = maxOf(tall * 1.12f, wide / 2 + tall * .30f)
}

/** Celebrates (or teases) a solve, on the time itself: [digits] is the one on screen. The next solve, or a tap on the words, ends it. */
@Composable
fun RewardStage(reward: Reward?, serial: Int, digits: Digits, onDone: () -> Unit) {
    if (reward == null || reward.effect == Effect.None) return
    if (reward.effect.onCard) key(serial, reward) { TitleStage(reward, onDone) } else key(serial, reward) { Play(reward, digits, onDone) }
}

@Composable
private fun Play(reward: Reward, digits: Digits, onDone: () -> Unit) {
    val style = settings().timerStyle; val act = remember { Act.of(reward.effect, style) }; val moving = LocalMotion.current; val p = palette
    var t by remember { if (moving) digits.pose = act.pose(0f, digits.size); mutableFloatStateOf(if (moving) 0f else act.length) }; val gone = remember { Animatable(0f) }
    val density = LocalDensity.current.density; val window = LocalWindowInfo.current.containerSize.let { Size(it.width.toFloat(), it.height.toFloat()) }
    fun pose(t: Float): DigitPose {
        val from = digits.from(window)
        return when (act) {
            Act.Compass -> digits.nudged(t, from, density, ::compassArrives)
            Act.Cloth -> digits.nudged(t, from, density) { clothArrives(it * density, clothReach(from, window)) }
            else -> act.pose(t, digits.size)
        }
    }
    DisposableEffect(digits) { onDispose { digits.rest() } }
    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        while (t < act.length) { digits.pose = pose(t); withFrameNanos { now -> t += ((now - last) / 1e9f).coerceAtMost(.05f); last = now } }
        digits.rest(); if (act.speaks) delay(STAY); gone.animateTo(1f, tween(if (act.speaks) 260 else 1)); onDone()
    }
    Beats(act, reward) { t }
    BoxWithConstraints(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - gone.value }) {
        val density = LocalDensity.current; val screen = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat()); val top = WindowInsets.statusBars.getTop(density) + with(density) { 56.dp.toPx() }
        // With no timer behind, the effect brings a time of its own.
        val borrowed = digits.place != null; val text = if (borrowed) digits.text else reward.sample; val size = if (borrowed) digits.size else 100f
        val time = digits.place ?: with(density) { Size(text.length * size.sp.toPx() * .53f, size.sp.toPx() * 1.2f) }.let { Rect(Offset((screen.width - it.width) / 2, (screen.height - it.height) / 2), it) }
        val room = if (time.center.y > screen.height * .35f) Rect(0f, top, screen.width, time.top) else Rect(0f, time.bottom, screen.width, screen.height * .66f)
        val scene = remember(time, room) { Scene(time, room, screen, density.density, size * density.fontScale) }

        if (act.speaks) Hush(room, act, p) { t }
        when (act) {
            Act.Ripple -> Ripple(scene, p) { t }
            Act.Compass -> Compass(scene, digits.from(screen), p) { t }
            Act.Cloth -> Cloth(scene, digits.from(screen), p) { t }
            Act.Slip -> Unit
            Act.Heavy -> Shelf(scene, p) { t }
            Act.Glass -> Pane(scene, reward.old, size, p) { t }
            Act.Level -> Levels(scene, reward, p) { t }
            Act.Spectrum -> Spectrum(scene, reward, text, size, p) { t }
            Act.Dive, Act.Surface -> Water(scene, reward, act == Act.Surface, text, size, p) { t }
        }
        if (!borrowed) Copy(text, size, scene.middle, Modifier.posed { digits.pose })
        val saying by remember { derivedStateOf { act.speaks && t > act.says } }
        if (saying || act == Act.Spectrum) Words(scene, onDone) { if (act != Act.Spectrum) Said(reward, p) { t - act.says } }
    }
}

/** What is happening to the time [t] seconds in, with figures [tall] high. Hidden, it is being drawn by the effect. */
private fun Act.pose(t: Float, tall: Float) = when (this) {
    Act.Slip -> slip(t); Act.Heavy -> heavy(t, tall); Act.Glass -> through(t); Act.Spectrum -> DigitPose(alpha = apart(t)); Act.Dive, Act.Surface -> DigitPose(alpha = 0f)
    Act.Ripple, Act.Compass, Act.Cloth, Act.Level -> DigitPose()
}

/** What a debug preview works on: the timer always has a time of its own. */
private val Reward.sample get() = when (effect) { Effect.Shatter -> hero; Effect.Accident -> "1.87"; Effect.Thud -> "21.37"; else -> "9.41" }

/** What is felt, when it is seen. */
@Composable
private fun Beats(act: Act, reward: Reward, clock: () -> Float) {
    val feel = LocalFeel.current; val moving = LocalMotion.current
    LaunchedEffect(Unit) {
        val beats: List<Pair<Float, Cue>> = when (act) {
            Act.Glass -> listOf(HIT to Cue.Settle(.55f), GO to Cue.Success)
            Act.Level -> listOf(1.45f to Cue.Settle(.3f), 2.05f to Cue.Success)
            Act.Spectrum -> reward.records.indices.map { .87f + it * .07f to Cue.Reveal(it) } + (1.6f to Cue.Success)
            Act.Dive -> listOf(.80f to Cue.Settle(.8f)); Act.Surface -> listOf(.62f to Cue.Settle(.4f))
            Act.Heavy -> listOf(.26f to Cue.Settle(1f)); Act.Slip -> listOf(.02f to Cue.Mistake)
            Act.Ripple, Act.Compass, Act.Cloth -> emptyList()
        }
        if (!moving) { beats.lastOrNull()?.let { feel.play(it.second) }; return@LaunchedEffect }
        for ((at, cue) in beats) { while (clock() < at) withFrameNanos { }; feel.play(cue) }
    }
}

// ---- Words ----

/** The page steps back where the words go. */
@Composable
private fun Hush(room: Rect, act: Act, p: Palette, clock: () -> Float) = Canvas(Modifier.fillMaxSize()) {
    val k = soft(0f, .35f, clock()); val below = room.top > size.height * .2f; val air = 28.dp.toPx()
    val from = if (below) room.top else 0f; val to = if (below) room.bottom + air else room.bottom
    val clear = p.bg.copy(alpha = 0f); val solid = p.bg.copy(alpha = k)
    drawRect(Brush.verticalGradient(0f to if (below) clear else solid, (if (below) air / (to - from) else 0f) to solid, 1f - air / (to - from) to solid, 1f to clear, startY = from, endY = to), Offset(0f, from), Size(size.width, to - from))
}

/** Where the words are; a tap there puts them away. */
@Composable
private fun Words(scene: Scene, onDone: () -> Unit, content: @Composable () -> Unit) = with(LocalDensity.current) {
    Box(Modifier.offset(y = scene.room.top.toDp()).fillMaxWidth().height(scene.room.height.toDp()).pointerInput(Unit) { detectTapGestures { onDone() } }, Alignment.Center) { content() }
}

/** One big figure and a line. */
@Composable
private fun Said(reward: Reward, p: Palette, since: () -> Float) {
    val (big, line) = when (reward.effect) { Effect.Shatter -> reward.line to "was ${reward.old}"; else -> reward.hero to reward.line }
    val tone = when (reward.effect) { Effect.Shatter, Effect.Settle -> p.gold; Effect.Breach -> p.accent; else -> p.trend }
    BoxWithConstraints(Modifier.padding(horizontal = 24.dp)) {
        val size = minOf(76f, maxWidth.value / (big.length.coerceAtLeast(3) * .56f))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Label(big, size.sp, Modifier.graphicsLayer { val k = out(since() / .5f); alpha = k; translationY = (1 - k) * 22.dp.toPx() }, weight = 700, color = tone, tight = true)
            if (line.isNotEmpty()) Label(line, 19.sp, Modifier.graphicsLayer { val k = out((since() - .12f) / .5f); alpha = k; translationY = (1 - k) * 16.dp.toPx() }, weight = 600, color = p.muted, align = TextAlign.Center, lines = 2)
        }
    }
}

// ---- An ordinary solve ----

@Composable
private fun Ripple(scene: Scene, p: Palette, clock: () -> Float) = Canvas(Modifier.fillMaxSize()) { val k = out(clock() / .7f); drawCircle(p.accent.copy(alpha = .35f * (1 - k)), size.width * .7f * k, scene.middle, style = Stroke(3.dp.toPx() * (1 - k) + 1)) }

// ---- Too fast to be true: the sign loses a screw, hangs there, and straightens itself ----

private fun slip(t: Float): DigitPose {
    val swing = 1.5f
    val turn = if (t < swing) 11 * (1 - exp(-t * 4.2f) * cos(t * 11)) else 11 * (1 - both((t - 1.72f) / .43f))
    return DigitPose(turn = turn, pivot = TransformOrigin(.04f, .26f))
}

// ---- The slowest yet: a time too heavy for its shelf ----

private const val FALL = .26f
private fun sag(t: Float, tall: Float) = if (t < FALL) 0f else tall * .15f * (1 - exp(-(t - FALL) * 5) * cos((t - FALL) * 15)) * (1 - both((t - 1.75f) / .5f))
private fun heavy(t: Float, tall: Float): DigitPose {
    val drop = if (t < FALL) -tall * .20f * (1 - (t / FALL).pow(2)) else 0f; val squash = if (t < FALL) 0f else exp(-(t - FALL) * 9) * .07f
    return DigitPose(dy = drop + sag(t, tall), scaleX = 1 + squash, scaleY = 1 - squash, pivot = TransformOrigin(.5f, .86f))
}
@Composable
private fun Shelf(scene: Scene, p: Palette, clock: () -> Float) = Canvas(Modifier.fillMaxSize()) {
    val t = clock(); val u = scene.unit; val c = scene.middle; val far = minOf(size.width * .42f, scene.time.width * .95f); val w = scene.time.width; val y = c.y + (scene.foot + scene.tall * .09f) * u; val s = sag(t, scene.tall) * u
    val tone = p.muted.copy(alpha = out(t / .2f) * (1 - soft(1.95f, 2.35f, t)) * .9f)
    drawPath(Path().apply { moveTo(c.x - far, y); cubicTo(c.x - far * .45f, y + s * .5f, c.x - w * .42f, y + s * 1.14f, c.x, y + s * 1.14f); cubicTo(c.x + w * .42f, y + s * 1.14f, c.x + far * .45f, y + s * .5f, c.x + far, y) }, tone, style = Stroke(2 * u, cap = StrokeCap.Round))
    for (way in listOf(-1, 1)) drawCircle(tone, 3.2f * u, Offset(c.x + far * way, y))
}

// ---- A best single: the old one is behind glass, the new one comes through it ----

private const val HIT = 1.05f; private const val GO = 1.42f
private fun through(t: Float) = when {
    t < .5f -> DigitPose(alpha = 0f)
    t < HIT -> into((t - .5f) / (HIT - .5f)).let { DigitPose(alpha = .26f * it, scaleX = .5f + .24f * it, scaleY = .5f + .24f * it, blur = 14 - 3 * it) }
    t < GO -> ((t - HIT) / (GO - HIT)).let { DigitPose(alpha = .26f + .08f * it, scaleX = .74f + .04f * it, scaleY = .74f + .04f * it, blur = 11 - 2 * it) }
    else -> out((t - GO) / .7f).let { DigitPose(alpha = .34f + .66f * it, scaleX = .78f + .22f * it, scaleY = .78f + .22f * it, blur = 9 * (1 - it)) }
}
/** Seconds the pieces have flown: fast, then almost still, then fast again. */
private fun flown(t: Float): Float {
    var s = 0f; var x = 0f
    while (x < t) { val rate = if (x < .07f) 2.1f else mix(mix(2.1f, .20f, out((x - .07f) / .12f)), 1.5f, soft(.62f, 1.07f, x)); s += rate * minOf(.008f, t - x); x += .008f }
    return s
}
@Composable
private fun Pane(scene: Scene, old: String, size: Float, p: Palette, clock: () -> Float) {
    val measurer = rememberTextMeasurer(cacheSize = 2); val rings = remember { Rings() }; val u = scene.unit
    val style = TextStyle(p.ink, size.sp, FontWeight(500), fontFamily = Inter, fontFeatureSettings = "tnum", letterSpacing = (-.045).em)
    val glass = remember(scene) { Glass(minOf(scene.round * 2 * 1.12f, scene.screen.width / u * 1.02f)) }
    val written = remember(scene, old, p) {
        val l = measurer.measure(old, style); val pad = 24 * u
        ImageBitmap((l.size.width + pad * 2).toInt().coerceAtLeast(1), (l.size.height + pad * 2).toInt().coerceAtLeast(1)).also { CanvasDrawScope().draw(Density(u), LayoutDirection.Ltr, Canvas(it), Size(it.width.toFloat(), it.height.toFloat())) { drawText(l, topLeft = Offset(pad, pad)) } }
    }
    Canvas(Modifier.fillMaxSize()) {
        val t = clock(); val after = t - GO
        if (p.dark && after > 0) { val reach = scene.round * (.95f + .9f * after) * u; drawCircle(Brush.radialGradient(0f to p.gold.copy(alpha = .34f * exp(-after * 2.6f)), .5f to p.gold.copy(alpha = .16f * exp(-after * 2.6f)), 1f to Color.Transparent, center = scene.middle, radius = reach), reach, scene.middle) }
        rings.run { fun ring(at: Float, power: Float, far: Float): Ring { val s = t - at; return Ring(20 + far * out(s / 1.3f), if (s > 0) power * (1 - (s / 1.2f).coerceIn(0f, 1f)).pow(1.7f) else 0f, 40f, 60 + 80 * maxOf(0f, s)) }; draw(scene.middle, if (p.dark) Color.White else p.ink, p.dark, ring(HIT, .55f, 420f), ring(GO, 1f, 900f)) }
        val kick = if (t > HIT && t < GO) exp(-(t - HIT) * 14) * 5 * u else 0f
        glass.draw(drawContext.canvas.nativeCanvas, scene.middle - Offset(0f, kick), u, written, soft(0f, .32f, t), if (t > HIT) out((t - HIT) / .30f) * scene.round * 1.4f else 0f, if (after > 0) flown(after) else 0f, p.dark, p.ink)
    }
}

// ---- A best average: the best and the worst step out, the rest settle on one line, under the old one ----

@Composable
private fun Levels(scene: Scene, reward: Reward, p: Palette, clock: () -> Float) {
    val measurer = rememberTextMeasurer(cacheSize = 8)
    Canvas(Modifier.fillMaxSize()) {
        val t = clock(); val u = scene.unit; val old = reward.old.seconds() ?: return@Canvas; val now = reward.hero.seconds() ?: return@Canvas; val all = reward.bars.ifEmpty { listOf(now) }
        val most = maxOf(all.filter { it.isFinite() }.maxOrNull() ?: now, old) * 1.06; val times = all.map { if (it.isFinite()) it else most }; val n = times.size
        val trimmed = reward.line.startsWith("ao$n "); val best = if (trimmed) times.indexOf(times.min()) else -1; val worst = if (trimmed) times.lastIndexOf(times.max()) else -1
        val left = 26 * u; val right = size.width - 74 * u; val low = minOf(times.min(), now); val high = maxOf(times.max(), old); val tall = minOf(scene.room.height - 90 * u, 190 * u); val floor = scene.room.center.y + tall / 2
        fun x(i: Int) = if (n < 2) (left + right) / 2 else mix(left + 12 * u, right - 12 * u, i / (n - 1f))
        fun y(v: Double) = floor - ((v - low) / (high - low).coerceAtLeast(.01)).toFloat() * tall
        val was = y(old); val rest = was + maxOf(26 * u, abs(y(now) - was)); val fade = 1 - soft(3f, 3.35f, t)
        fun note(text: String, at: Float, tone: Color, weight: Int) { val l = measurer.measure(text, TextStyle(tone, 15.sp, FontWeight(weight), fontFamily = Inter, fontFeatureSettings = "tnum")); drawText(l, topLeft = Offset(right + 12 * u, at - l.size.height / 2f)) }
        // The old average: a dashed line to get under.
        val a = out((t - .1f) / .4f) * fade; drawLine(p.muted.copy(alpha = .55f * a), Offset(left, was), Offset(mix(left, right, both((t - .05f) / .6f)), was), 1.5f * u, StrokeCap.Round, PathEffect.dashPathEffect(floatArrayOf(2 * u, 7 * u))); note(reward.old, was, p.muted.copy(alpha = a), 600)
        times.forEachIndexed { i, v ->
            val born = out((t - .1f - i * .035f) / .32f); if (born <= 0f) return@forEachIndexed
            val leaves = i == best || i == worst; val gone = if (leaves) soft(1.05f, 1.45f, t) else 0f; val s = t - 1.45f - abs(i - (n - 1) / 2f) * .025f; val settled = if (leaves || s <= 0) 0f else 1 - exp(-s * 5.2f) * cos(s * 13)
            val at = Offset(x(i), mix(y(v), rest, settled) + gone * (if (i == best) 16 else -16) * u); val tone = p.ink.copy(alpha = born * fade * (1 - gone * .85f))
            if (gone > .05f) drawCircle(tone, 5 * born * u, at, style = Stroke(1.6f * u)) else drawCircle(tone, 5 * born * u, at)
        }
        // They join up.
        val k = both((t - 2.05f) / .55f); if (k > 0f) { val mid = (left + right) / 2; val half = (right - left) / 2 * k; drawLine(p.gold.copy(alpha = fade), Offset(mid - half, rest), Offset(mid + half, rest), mix(2f, 4f, k) * u, StrokeCap.Round); note(reward.hero, rest, p.gold.copy(alpha = fade * out((t - 2.4f) / .3f)), 700) }
    }
}
/** A time as the rewards write it. */
private fun String.seconds(): Double? = split(':').let { if (it.size == 2) it[0].toDoubleOrNull()?.times(60)?.plus(it[1].toDoubleOrNull() ?: return null) else it[0].toDoubleOrNull() }

// ---- Several records at once: one time taken apart into everything it was made of ----

private const val SPLIT = .25f
private fun apart(t: Float) = if (t < SPLIT) 1f else soft(SPLIT + .9f, SPLIT + 1.5f, t)
@Composable
private fun Spectrum(scene: Scene, reward: Reward, text: String, size: Float, p: Palette, clock: () -> Float) {
    val smear = remember { RuntimeShader(Shaders.SPECTRUM) }; val hues = if (p.dark) DARK_HUES else LIGHT_HUES; val n = reward.records.size
    val split by remember { derivedStateOf { clock() in SPLIT..SPLIT + 1.15f } }
    if (split) Box(Modifier.fillMaxSize().graphicsLayer {
        val t = clock() - SPLIT; smear.setFloatUniform("uTone", p.ink.red, p.ink.green, p.ink.blue); smear.setFloatUniform("uAt", scene.middle.x, scene.middle.y); smear.setFloatUniform("uHalf", scene.wide / 2, scene.tall * .6f); smear.setFloatUniform("uUnit", scene.unit)
        smear.setFloatUniform("uSpread", minOf(scene.screen.width / scene.unit * .3f, scene.wide * .5f) * both(t / .85f)); smear.setFloatUniform("uDrop", -16 * into(t / .9f)); smear.setFloatUniform("uFade", 1 - soft(.62f, 1.04f, t)); smear.setFloatUniform("uDark", if (p.dark) 1f else 0f); smear.setFloatUniform("uT", t)
        renderEffect = RenderEffect.createRuntimeShaderEffect(smear, "content").asComposeRenderEffect()
    }) { Copy(text, size, scene.middle) }
    val row = 60f; val top = scene.room.center.y / scene.unit - row * n / 2
    BoxWithConstraints(Modifier.fillMaxSize()) {
        reward.records.forEachIndexed { i, (name, value) ->
            val home = top + row * i; val tone = hues[if (n < 2) 0 else Math.round(i * 3f / (n - 1))]
            Row(Modifier.align(Alignment.TopCenter).offset(y = home.dp).width(minOf(maxWidth - 64.dp, 290.dp)).height(row.dp).graphicsLayer { val k = out((clock() - .87f - i * .07f) / .78f); alpha = k; translationY = (1 - k) * (scene.middle.y - (home + row / 2) * scene.unit); val s = 1.7f - .7f * k; scaleX = s; scaleY = s }, Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Label(name, 20.sp, weight = 600, color = p.muted); Label(value, 46.sp, weight = 700, color = tone, tight = true)
            }
        }
    }
}
private val DARK_HUES = listOf(0xFFFF7A59, 0xFFFFD24D, 0xFF46E39B, 0xFF6FA3FF).map(::Color); private val LIGHT_HUES = listOf(0xFFD8431F, 0xFFB17A00, 0xFF0E9A5B, 0xFF2F66D8).map(::Color)

// ---- A barrier crossed: under it now, as in under water. Falling back above it is the same water, the other way ----

@Composable
private fun Water(scene: Scene, reward: Reward, up: Boolean, text: String, size: Float, p: Palette, clock: () -> Float) {
    val end = Act.Dive.length; val dry by remember { derivedStateOf { clock() >= end } }; if (dry) return
    val pool = remember { RuntimeShader(Shaders.WATER) }; val tone = if (up) p.trend else p.accent; val hit = if (up) .62f else .80f; val tall = scene.tall
    val high = scene.cap - tall * .10f; val low = scene.foot - tall * .13f; val rise = tall * .84f
    // The time: lifted out and dropped in, or pushed up from below until it floats.
    fun spot(t: Float) = if (up) { if (t < hit) tall * .16f * soft(0f, hit, t) else tall * .16f * exp(-(t - hit) * 3.2f) * cos((t - hit) * 8.5f) }
        else if (t < .46f) -rise * both(t / .46f) else if (t < hit) -rise * (1 - ((t - .46f) / (hit - .46f)).pow(2) * .55f) else if (t < hit + .12f) -rise * .45f * (1 - (t - hit) / .12f) else tall * .20f * exp(-(t - hit - .12f) * 3.4f) * sin((t - hit - .12f) * 9)
    fun line(t: Float) = if (up) mix(high, low, both((t - .25f) / .85f)) else high
    val drops = remember(scene) {
        Sparks(tone, if (p.dark) androidx.compose.ui.graphics.lerp(tone, Color.White, .5f) else tone, solid = true, stretch = .012f) { r ->
            if (up) List(18) { i -> Spark((i / 17f - .5f) * scene.wide * .9f, high + r.of(0f, tall * .5f), 0f, r.of(0f, 20f), .55f + r.of(0f, .7f), r.of(.5f, .8f), r.of(1.2f, 2.3f), pull = 900f) }
            else List(46) { val s = r.of(-1f, 1f); Spark(s * scene.wide * .42f, high, s * r.of(60f, 330f), -r.of(120f, 470f) * (1.15f - abs(s) * .6f), hit + r.of(0f, .07f), r.of(.55f, .95f), r.of(1.1f, 2.7f), pull = 1250f) }
        }
    }
    Box(Modifier.fillMaxSize().graphicsLayer {
        val t = clock(); val k = 1 - soft(end - .8f, end - .3f, t)
        pool.setFloatUniform("uTone", tone.red, tone.green, tone.blue); pool.setFloatUniform("uAt", scene.middle.x, scene.middle.y); pool.setFloatUniform("uRes", this.size.width, this.size.height); pool.setFloatUniform("uUnit", scene.unit)
        pool.setFloatUniform("uLine", line(t)); pool.setFloatUniform("uSplash", if (up) 11f else 30f); pool.setFloatUniform("uAge", maxOf(0f, t - hit)); pool.setFloatUniform("uIn", soft(0f, .4f, t) * (1 - soft(end - .8f, end, t)))
        pool.setFloatUniform("uDark", if (p.dark) 1f else 0f); pool.setFloatUniform("uDy", spot(t)); pool.setFloatUniform("uFall", if (up) k * (1 - soft(.5f, 1.1f, t)) else k); pool.setFloatUniform("uT", t)
        renderEffect = RenderEffect.createRuntimeShaderEffect(pool, "content").asComposeRenderEffect()
    }) { Copy(text, size, scene.middle) }
    Canvas(Modifier.fillMaxSize()) { drops.run { draw(clock(), scene.middle, scene.unit) } }
    // The surface carries the barrier's name.
    Label(reward.hero.filter { it.isDigit() || it == '.' }, 15.sp, Modifier.padding(start = 24.dp).offset(y = (scene.middle.y / scene.unit + high - 26).dp).graphicsLayer { val t = clock(); alpha = soft(0f, .35f, t) * (1 - soft(1.95f, 2.6f, t)); translationY = (line(t) - high) * scene.unit }, weight = 700, color = tone)
}
