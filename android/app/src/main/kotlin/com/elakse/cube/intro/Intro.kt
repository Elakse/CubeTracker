package com.elakse.cube.intro

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext

/** A frame that takes longer than this, while the app loads underneath, delays the film instead of cutting it. */
private const val LONGEST = .034f

/** Plays the startup animation over the app, which is already there underneath. Any touch goes straight to the end. */
@Composable
fun Intro(frozen: Float?, onDark: (Boolean) -> Unit, onDone: () -> Unit) {
    val context = LocalContext.current; val film = remember { IntroFilm(context) }
    var t by remember { mutableFloatStateOf(frozen ?: 0f) }
    val dark by remember { derivedStateOf { t < IntroFilm.FLOOD + .15f } }
    LaunchedEffect(dark) { onDark(dark) }
    if (frozen == null) LaunchedEffect(Unit) {
        var last = 0L
        while (t < IntroFilm.END) withFrameNanos { now -> if (last != 0L) t += ((now - last) / 1e9f).coerceAtMost(LONGEST); last = now }
        onDone()
    }
    Canvas(Modifier.fillMaxSize().pointerInput(Unit) {
        awaitPointerEventScope { while (true) for (c in awaitPointerEvent().changes) { if (c.changedToDown() && t < IntroFilm.LEAVE) t = IntroFilm.LEAVE; c.consume() } }
    }) { with(film) { draw(t) } }
}
