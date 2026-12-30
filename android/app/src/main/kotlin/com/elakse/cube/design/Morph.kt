package com.elakse.cube.design

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

/** Where the screens change, so that something in one can become something in the next. The shell provides it. */
@OptIn(ExperimentalSharedTransitionApi::class)
class Morph(val shared: SharedTransitionScope, val screen: AnimatedVisibilityScope)
val LocalMorph = staticCompositionLocalOf<Morph?> { null }

/** Two things with the same [key] in two screens are one: it travels and changes size between them. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.morph(key: String): Modifier {
    val at = LocalMorph.current ?: return this
    if (!LocalMotion.current) return this
    return with(at.shared) { this@morph.sharedBounds(rememberSharedContentState(key), at.screen, boundsTransform = { _, _ -> spring(.88f, 340f) }, resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds) }
}
