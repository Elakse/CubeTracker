package com.elakse.cube.reward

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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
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
import com.elakse.cube.reward.RankPictures.Detail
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
    val moving = LocalMotion.current; val unlock = reward.effect == Effect.Unlock; val view = LocalView.current; val p = palette
    val sway = rankSheet(RankLook.of(reward.level).name, Sheet.Sway, Detail.Full, moving && unlock); val turn = rankSheet(RankLook.of(reward.level).name, Sheet.Turn, Detail.Full, moving && unlock)
    val loaded by rememberUpdatedState(sway != null && turn != null)
    val length = if (unlock) Unlocking.LAST else 2.4f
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
                if (!home && t >= Unlocking.TURN) { home = true; view.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM) }
            }
        }
        delay(STAY); seen.animateTo(0f, tween(260)); onDone()
    }
    val swing = swinging(false, moving && unlock && t >= length && sway != null)
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = seen.value }) {
        // The page steps back behind the card, and one ring leaves the time.
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(0f to p.bg, .425f to p.bg, .458f to p.bg.copy(alpha = 0f)))
            val k = (t / 1.2f).coerceIn(0f, 1f); val out = 1 - (1 - k) * (1 - k) * (1 - k)
            if (moving && unlock && k > 0f && k < 1f) for (i in 0..2) drawCircle(p.accent.copy(alpha = .4f * (1 - k) * (1 - i * .3f)), (size.width * (.2f + .6f * out) - i * 26.dp.toPx()).coerceAtLeast(0f), Offset(size.width / 2, size.height * .53f), style = Stroke(2.5f.dp.toPx() * (1 - k) + 1))
        }
        BoxWithConstraints(
            Modifier.align(BiasAlignment(0f, -.45f)).padding(horizontal = 16.dp).fillMaxWidth().height(HIGH)
                .graphicsLayer { val s = .94f + .06f * seen.value; scaleX = s; scaleY = s }.clip(RoundedCornerShape(30.dp)).pointerInput(Unit) { detectTapGestures { onDone() } },
        ) {
            val card = Modifier.fillMaxSize(); val back = reward.effect == Effect.Polish
            if (unlock) RankScene(reward.level, card, sheets = { when (it) { Sheet.Sway -> sway; Sheet.Turn -> turn; else -> null } }, arriving = moving, shift = NUDGE) {
                if (t >= length) RankPose(Turntable.sway(swing())) else RankPose(Turntable.around(Unlocking.yaw(t)), Unlocking.size(t), Unlocking.shown(t), Unlocking.near(t))
            } else {
                // The new state spreads from the piece, like a stain or like a cloth wiping it off.
                RankArt(reward.level, card, rusty = back, shift = NUDGE, follow = false)
                RankArt(reward.level, card.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
                    drawContent()
                    val k = ((t - .5f) / (length - .5f)).coerceIn(0f, 1f); val reach = size.width * 1.15f; val edge = k * k * (3 - 2 * k) * 1.3f
                    if (k < 1f) drawRect(Brush.radialGradient((edge - .3f).coerceIn(0f, .998f) to Color.Black, edge.coerceIn(.001f, 1f) to if (edge >= 1.3f) Color.Black else Color.Transparent, center = Offset(size.width - 92.dp.toPx(), size.height * .45f), radius = reach), blendMode = BlendMode.DstIn)
                }, rusty = !back, shift = NUDGE, follow = false)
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
