package com.elakse.cube.reward

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.elakse.cube.core.Effect
import com.elakse.cube.core.Reward
import com.elakse.cube.design.Inter
import com.elakse.cube.design.Label
import com.elakse.cube.design.palette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay

private val OUT = CubicBezierEasing(.16f, 1f, .3f, 1f)
private fun ease(t: Float) = t.coerceIn(0f, 1f).let { 1 - (1 - it) * (1 - it) * (1 - it) }
private fun part(t: Float, from: Float, to: Float) = ((t - from) / (to - from)).coerceIn(0f, 1f)

/** How long each effect stays if nobody touches the screen, in milliseconds. */
private fun Effect.length() = when (this) {
    Effect.None -> 0; Effect.Ripple -> 700; Effect.Thud, Effect.Accident -> 3200; Effect.Breach, Effect.Seal -> 2600
    Effect.Shatter, Effect.Settle -> 4200; Effect.Prism -> 4600; Effect.Unlock, Effect.Oxidation, Effect.Polish -> 0   // these keep their own time
}
/** Effects that take the whole screen; the others leave the result in view and touches pass through them. */
private val Effect.covers get() = !onCard && this !in setOf(Effect.None, Effect.Ripple, Effect.Thud, Effect.Accident)

/** Effects painted on black, whatever the theme. */
val Effect.dark get() = covers && this != Effect.Breach && this != Effect.Seal

/** Celebrates (or teases) a solve. A touch ends it at once. */
@Composable
fun RewardStage(reward: Reward?, serial: Int, onDone: () -> Unit) {
    if (reward == null) return
    if (reward.effect.onCard) key(serial, reward) { TitleStage(reward, onDone) }
    else key(serial, reward) {
        val clock = remember { Animatable(0f) }; val out = remember { Animatable(0f) }
        val length = reward.effect.length() / 1000f
        LaunchedEffect(Unit) { clock.animateTo(length, tween(reward.effect.length(), easing = LinearEasing)); out.animateTo(1f, tween(260)); onDone() }
        val view = LocalView.current
        LaunchedEffect(Unit) { if (reward.big) repeat(3) { view.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM); delay(90) } }
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - out.value }.then(if (reward.effect.covers) Modifier.pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume(); onDone() } } else Modifier), Alignment.Center) {
            val t = clock.value
            when (reward.effect) {
                Effect.None -> Unit
                Effect.Ripple -> Ripple(t)
                Effect.Thud, Effect.Accident -> Unit   // the Timer writes the remark itself, where the cube is
                Effect.Shatter, Effect.Settle -> Record(reward, t)
                Effect.Prism -> Prism(reward, t)
                Effect.Breach, Effect.Seal -> Barrier(reward, t)
                else -> Unit
            }
        }
    }
}

@Composable
private fun Ripple(t: Float) { val p = palette; Canvas(Modifier.fillMaxSize()) { val k = ease(t / .7f); drawCircle(p.accent.copy(alpha = .35f * (1 - k)), size.width * .7f * k, Offset(size.width / 2, size.height * .56f), style = Stroke(3.dp.toPx() * (1 - k) + 1)) } }

private class Shard(val shape: Path, val drift: Offset, val spin: Float)

/** A best single breaks the old time apart; a best average lines up the solves that made it. */
@Composable
private fun Record(reward: Reward, t: Float) {
    val p = palette; val single = reward.effect == Effect.Shatter
    val gold = Color(0xFFF0C56A); val measurer = rememberTextMeasurer()
    val burst = if (single) .42f else 0f
    val cells = remember { cracks(Random(7)) }
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Color(0xFF0A0804).copy(alpha = ease(t / .25f)))
        val after = (t - burst).coerceAtLeast(0f); val c = Offset(size.width / 2, size.height * .45f)
        rays(c, gold, ease(after / 1.2f), after * 5f)
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFC454).copy(alpha = .5f * ease(after / .5f)), Color(0xFFFF9628).copy(alpha = .12f * ease(after / .5f)), Color.Transparent), c, size.width * .75f), size.width * .75f, c)
        if (single && reward.old.isNotEmpty()) {
            val style = TextStyle(gold, (size.width / density / (reward.old.length * .56f)).sp, FontWeight(600), fontFamily = Inter, letterSpacing = (-.04).em)
            val text = measurer.measure(reward.old, style); val w = text.size.width.toFloat(); val h = text.size.height.toFloat()
            val at = Offset(c.x - w / 2, c.y - h / 2); val fly = ease(after / 1.6f); val fade = if (t < burst) 1f else 1f - part(after, .5f, 1.9f)
            for (shard in cells) withTransform({
                translate(at.x + shard.drift.x * size.width * .75f * fly, at.y + shard.drift.y * size.height * .42f * fly + size.height * .12f * fly * fly)
                rotate(shard.spin * fly, Offset(w / 2, h / 2))
            }) {
                val clip = Path().apply { addPath(shard.shape); transform(androidx.compose.ui.graphics.Matrix().apply { scale(w, h) }) }
                clipPath(clip) { drawText(text, alpha = fade * ease(t / .2f)) }
            }
            if (t < burst) { val shake = part(t, .15f, burst); drawCircle(Color.White.copy(alpha = .25f * shake), size.width * .5f * shake, c, blendMode = BlendMode.Plus) }
        }
        if (after > .001f && after < .35f) drawRect(Color(0xFFFFF1CC).copy(alpha = .8f * (1 - after / .35f)))
        if (reward.bars.isNotEmpty()) bars(reward.bars, gold, after)
    }
    Hero(reward.hero, reward.line, (t - burst).coerceAtLeast(0f), Color(0xFFFFFBE9), gold)
}

/** Splits a unit square around an off-centre point, like glass hit once. */
private fun cracks(random: Random): List<Shard> {
    val hub = Offset(.46f, .54f); val edge = listOf(Offset(0f, 0f), Offset(.3f, 0f), Offset(.62f, 0f), Offset(1f, 0f), Offset(1f, .45f), Offset(1f, 1f), Offset(.66f, 1f), Offset(.34f, 1f), Offset(0f, 1f), Offset(0f, .5f))
    return edge.indices.map { i ->
        val a = edge[i]; val b = edge[(i + 1) % edge.size]; val mid = (a + b) / 2f - hub; val far = hypot(mid.x, mid.y).coerceAtLeast(.01f)
        Shard(Path().apply { moveTo(hub.x, hub.y); lineTo(a.x, a.y); lineTo(b.x, b.y); close() }, mid / far * (.6f + random.nextFloat() * .5f), (random.nextFloat() - .5f) * 130f)
    }
}

private fun DrawScope.rays(c: Offset, color: Color, k: Float, spin: Float) {
    if (k <= 0) return
    val far = size.height; val path = Path()
    rotate(spin, c) {
        for (i in 0 until 26) { val a = i * 2 * PI / 26; val w = .026; path.moveTo(c.x, c.y); path.lineTo(c.x + (cos(a - w) * far).toFloat(), c.y + (sin(a - w) * far).toFloat()); path.lineTo(c.x + (cos(a + w) * far).toFloat(), c.y + (sin(a + w) * far).toFloat()); path.close() }
        drawPath(path, Brush.radialGradient(0f to Color.Transparent, .12f to color.copy(alpha = .24f * k), .9f to Color.Transparent, center = c, radius = far * (.25f + .45f * k)))
    }
}

private fun DrawScope.bars(values: List<Double>, color: Color, t: Float) {
    val ok = values.filter { it.isFinite() }; if (ok.isEmpty()) return
    val low = ok.min() * .9; val high = ok.max(); val gap = 8.dp.toPx(); val room = size.width * .56f; val w = (room - gap * (values.size - 1)) / values.size; val base = size.height * .72f; val tall = size.height * .1f
    values.forEachIndexed { i, v ->
        val k = ease((t - .25f - i * .045f) / .5f); val h = if (v.isFinite()) tall * (((v - low) / (high - low).coerceAtLeast(.01)).toFloat().coerceIn(.12f, 1f)) else tall
        drawRoundRect(color.copy(alpha = if (v.isFinite()) .9f * k else .3f * k), Offset(size.width * .22f + i * (w + gap), base - h * k), Size(w, h * k), androidx.compose.ui.geometry.CornerRadius(w / 2.5f))
    }
}

/** The figure of the moment: it lands large and settles. */
@Composable
private fun Hero(hero: String, line: String, t: Float, ink: Color, second: Color, glow: Boolean = false) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val land = ease(t / .55f); val size = minOf(150f, (maxWidth.value - 36) / (hero.length.coerceAtLeast(3) * .56f))
    Column(Modifier.align(Alignment.TopCenter).offset(y = maxHeight * .45f - (size * .62f).dp).fillMaxWidth().padding(horizontal = 12.dp), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
        Label(hero, size.sp, Modifier.graphicsLayer { val s = 1.9f - .9f * land; scaleX = s; scaleY = s; alpha = part(t, 0f, .12f) }, weight = 700, color = ink, tight = true, shadow = if (glow) androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = .45f), Offset(0f, 6f), 48f) else null)
        if (line.isNotEmpty()) Label(line, 23.sp, Modifier.graphicsLayer { alpha = part(t, .5f, .8f); translationY = (1 - ease((t - .5f) / .5f)) * 24.dp.toPx() }, weight = 600, color = second, tight = false, align = TextAlign.Center, lines = 2)
    }
}

/** Several records at once: one white beam splits into a colour for each. */
@Composable
private fun Prism(reward: Reward, t: Float) {
    val colours = listOf(Color(0xFFFF5D6C), Color(0xFFFFC24D), Color(0xFF58E0A0), Color(0xFF6FA8FF)); val p = palette
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Color(0xFF07080C).copy(alpha = ease(t / .25f)))
        val c = Offset(size.width / 2, size.height * .33f); val beam = ease(t / .4f); val fan = ease((t - .3f) / .7f)
        drawLine(Brush.linearGradient(listOf(Color.Transparent, Color.White)), Offset(-20f, c.y + size.height * .10f), Offset(-20f + (c.x + 20f) * beam, c.y + size.height * .10f * (1 - beam)), 5.dp.toPx(), StrokeCap.Round)
        val n = reward.records.size
        for (i in 0 until n) for (k in 0..5) {
            val a = (-.20f + .58f * (i + k / 6f) / n) ; val end = c + Offset(size.width * .75f, size.width * .75f * a * 1.3f) * fan
            drawLine(colours[i % 4].copy(alpha = .30f * fan * (1 - t / 9f)), c, end, 14.dp.toPx() * fan, StrokeCap.Butt, blendMode = BlendMode.Plus)
        }
        val s = 34.dp.toPx() * ease(t / .3f)
        drawPath(Path().apply { moveTo(c.x, c.y - s * 1.1f); lineTo(c.x + s, c.y + s * .7f); lineTo(c.x - s, c.y + s * .7f); close() }, Color(0xFF07080C)); drawPath(Path().apply { moveTo(c.x, c.y - s * 1.1f); lineTo(c.x + s, c.y + s * .7f); lineTo(c.x - s, c.y + s * .7f); close() }, Color.White.copy(alpha = .9f), style = Stroke(2.5.dp.toPx()))
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(Modifier.align(Alignment.TopCenter).offset(y = maxHeight * .47f).width(290.dp), Arrangement.spacedBy(6.dp)) {
            reward.records.forEachIndexed { i, (name, value) ->
                val k = (t - .6f - i * .14f) / .5f
                Row(Modifier.fillMaxWidth().graphicsLayer { alpha = part(k, 0f, .5f); translationX = (1 - ease(k)) * 60.dp.toPx() }, Arrangement.SpaceBetween, Alignment.Bottom) {
                    Label(name, 20.sp, Modifier.padding(bottom = 7.dp), weight = 600, color = colours[i % 4]); Label(value, 48.sp, weight = 700, color = Color.White, tight = true)
                }
            }
        }
    }
}

/** Crossing a barrier: the line snaps on the way down, and closes again on the way up. */
@Composable
private fun Barrier(reward: Reward, t: Float) {
    val p = palette; val down = reward.effect == Effect.Breach
    val jag = remember { val r = Random(3); List(15) { (r.nextFloat() - .5f) * 2f } }
    val tone = if (down) p.accent else p.danger
    Canvas(Modifier.fillMaxSize()) {
        drawRect(p.bg.copy(alpha = .96f * ease(t / .22f)))
        val y = size.height * .45f; val open = if (down) ease((t - .4f) / .7f) else 1f - ease((t - .15f) / .55f)
        val lift = open * size.height * .19f; val bend = if (down) part(t, .15f, .4f) else 1f
        for (side in listOf(-1f, 1f)) {
            val path = Path(); jag.forEachIndexed { i, j -> val x = size.width * i / (jag.size - 1f); val yy = y + side * lift + j * 13.dp.toPx() * bend * (if (open > .02f) 1f else .4f); if (i == 0) path.moveTo(x, yy) else path.lineTo(x, yy) }
            drawPath(path, tone, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        }
        if (down && t > .4f && t < .65f) drawRect(tone.copy(alpha = .35f * (1 - (t - .4f) / .25f)))
    }
    Hero(reward.hero, reward.line, (t - if (down) .42f else .7f).coerceAtLeast(0f), if (down) p.ink else p.muted, p.trend)
}
