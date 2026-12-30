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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.core.Effect
import com.elakse.cube.core.Reward
import com.elakse.cube.core.Sheet
import com.elakse.cube.core.Turntable
import com.elakse.cube.core.Unlocking
import com.elakse.cube.design.Label
import com.elakse.cube.design.LocalMotion
import com.elakse.cube.design.palette
import com.elakse.cube.feel.Cue
import com.elakse.cube.feel.LocalFeel
import com.elakse.cube.reward.RankPictures.Detail
import kotlin.math.pow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** What happens to a rank happens inside its card, where the scramble was; the time below stays in view. */
val Effect.onCard get() = this == Effect.Unlock || this == Effect.Oxidation || this == Effect.Polish

private const val STAY = 6000L
private val HIGH = 176.dp
private val NUDGE = 14.dp

/** A title won, rusting or shining again. Tapping the card puts it away; the next solve does too. */
@Composable
fun TitleStage(reward: Reward, onDone: () -> Unit) {
    val moving = LocalMotion.current; val unlock = reward.effect == Effect.Unlock; val feel = LocalFeel.current; val p = palette
    val sway = rankSheet(RankLook.of(reward.level).name, Sheet.Sway, Detail.Full, moving && unlock); val turn = rankSheet(RankLook.of(reward.level).name, Sheet.Turn, Detail.Full, moving && unlock)
    val loaded by rememberUpdatedState(sway != null && turn != null)
    val length = if (unlock) Unlocking.LAST else if (reward.effect == Effect.Polish) 1.9f else 3.1f
    // Seconds since the piece began to move; before that it waits out of sight for its frames.
    var t by remember { mutableFloatStateOf(if (moving) -1f else length) }; val seen = remember { Animatable(0f) }
    LaunchedEffect(Unit) { seen.animateTo(1f, tween(320)) }
    LaunchedEffect(Unit) {
        if (moving) {
            // It should take a blink. If not, the card is complete without the turn.
            val go = !unlock || withTimeoutOrNull(3000) { snapshotFlow { loaded }.first { it } } != null
            if (!go) t = length
            var last = 0L; var home = !unlock
            while (t < length) withFrameNanos { now ->
                t = if (t < 0) 0f else t + ((now - last) / 1e9f).coerceAtMost(.05f); last = now
                if (!home && t >= Unlocking.TURN) { home = true; feel.play(Cue.Solved) }
            }
        }
        delay(STAY); seen.animateTo(0f, tween(260)); onDone()
    }
    val swing = swinging(false, moving && unlock && t >= length && sway != null)
    val world = remember(reward) { RankWorld.of(RankLook.of(reward.level).name) }; val rings = remember { Rings() }; val wear = remember { RuntimeShader(Shaders.WEAR) }
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = seen.value }) {
        // The page steps back behind the card, and one ring leaves the time.
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(0f to p.bg, .425f to p.bg, .458f to p.bg.copy(alpha = 0f)))
            if (moving && unlock && t > 0f && t < 1.2f) rings.run { draw(center, if (p.dark) Color.White else p.ink, p.dark, Ring(70 + 700 * out(t / 1.6f), .8f * (1 - t / 1.2f).pow(1.6f), 48f, 80f)) }
        }
        BoxWithConstraints(
            Modifier.align(BiasAlignment(0f, -.45f)).padding(horizontal = 16.dp).fillMaxWidth().height(HIGH)
                .graphicsLayer { val s = .94f + .06f * seen.value; scaleX = s; scaleY = s }.clip(RoundedCornerShape(30.dp)).pointerInput(Unit) { detectTapGestures { onDone() } },
        ) {
            val card = Modifier.fillMaxSize(); val back = reward.effect == Effect.Polish
            if (unlock) RankScene(reward.level, card, sheets = { when (it) { Sheet.Sway -> sway; Sheet.Turn -> turn; else -> null } }, arriving = moving && t < length, shift = NUDGE, clock = { t.coerceAtLeast(0f) }) {
                val drop = world.drop
                if (t >= length) RankPose(Turntable.sway(swing()))
                else if (drop != null) RankPose(Turntable.around(Unlocking.yaw(t)), 1f, Unlocking.shown(t), drop.near(t), drop.fall(t), drop.wobble(t))
                else RankPose(Turntable.around(Unlocking.yaw(t)), Unlocking.size(t), Unlocking.shown(t), Unlocking.near(t))
            } else {
                // The state it is leaving lies over the new one: rust eats it from many places at once, a cloth takes it off from side to side.
                RankArt(reward.level, card, rusty = !back, shift = NUDGE, follow = false)
                val k = ((t - .5f) / (length - .5f)).coerceIn(0f, 1f)
                if (k < 1f) RankArt(reward.level, card.graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen; val piece = RankStage(size, 0f, NUDGE.toPx()).piece()
                    wear.setFloatUniform("uRes", size.width, size.height); wear.setFloatUniform("uPiece", piece.center.x, piece.center.y, piece.width); wear.setFloatUniform("uK", k); wear.setFloatUniform("uClean", if (back) 1f else 0f); wear.setFloatUniform("uT", t.coerceAtLeast(0f))
                    renderEffect = RenderEffect.createRuntimeShaderEffect(wear, "content").asComposeRenderEffect()
                }, rusty = back, shift = NUDGE, follow = false)
            }
            val from = RankLook.of(reward.level, back); val to = RankLook.of(reward.level, reward.effect == Effect.Oxidation); val k = ((t - .5f) / 1.2f).coerceIn(0f, 1f)
            val room = maxWidth - RankStage.taken(HIGH, NUDGE) - 30.dp
            Column(Modifier.align(Alignment.CenterStart).padding(start = 24.dp).width(room), Arrangement.spacedBy(6.dp)) {
                Label(reward.hero, minOf(38f, room.value / (reward.hero.length * .56f)).sp, weight = 800, color = lerp(from.accent, to.accent, k), tight = true)
                if (reward.line.isNotEmpty()) Label(reward.line, 15.sp, weight = 600, color = lerp(from.sub, to.sub, k), lines = 3, height = 19.sp)
            }
        }
    }
}
