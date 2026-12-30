package com.elakse.cube.design

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * How things come, go and change, the same everywhere: nothing appears or disappears from one frame to the next.
 * One thing that becomes another: Swap. Something that may be there, in a place of its own: Reveal. Something that makes room
 * for itself: Unfold. The first showing of a line among others: arrive. Something that goes from one screen to the next: morph.
 */

/** One thing turns into another when [state] changes. */
@Composable
fun <T> Swap(state: T, modifier: Modifier = Modifier, at: Alignment = Alignment.TopStart, content: @Composable AnimatedContentScope.(T) -> Unit) {
    val move = LocalMotion.current
    AnimatedContent(state, modifier, {
        if (!move) EnterTransition.None togetherWith ExitTransition.None
        else ((fadeIn(tween(190, 50)) + scaleIn(tween(280, easing = FastOutSlowInEasing), .94f)) togetherWith fadeOut(tween(110))).using(SizeTransform(clip = false))
    }, at, label = "swap", content = content)
}

/** Something that may be there or not; its place does not move what is around it. */
@Composable
fun Reveal(visible: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val move = LocalMotion.current
    AnimatedVisibility(visible, modifier, if (move) fadeIn(tween(160)) + scaleIn(spring(.62f, 520f), .7f) else EnterTransition.None, if (move) fadeOut(tween(130)) + scaleOut(tween(150), .8f) else ExitTransition.None) { content() }
}

/** Something that opens its own room in a column, and closes it. */
@Composable
fun Unfold(visible: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val move = LocalMotion.current
    AnimatedVisibility(visible, modifier, if (move) fadeIn(tween(220, 60)) + expandVertically(spring(.9f, 480f)) else EnterTransition.None, if (move) fadeOut(tween(120)) + shrinkVertically(spring(1f, 700f)) else ExitTransition.None) { content() }
}

/** Comes in the first time it is shown, from [rise] below and a little after the [place]s before it. */
fun Modifier.arrive(place: Int = 0, rise: Dp = 18.dp) = composed {
    val move = LocalMotion.current; val k = remember { Animatable(if (move) 0f else 1f) }
    LaunchedEffect(Unit) { k.animateTo(1f, tween(360, place.coerceAtMost(10) * 38, FastOutSlowInEasing)) }
    graphicsLayer { alpha = k.value; translationY = (1f - k.value) * rise.toPx() }
}
