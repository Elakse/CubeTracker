package com.elakse.cube.solver

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import com.elakse.cube.core.Cube
import com.elakse.cube.core.Face
import com.elakse.cube.core.Reading
import com.elakse.cube.ui.LocalState

/** Where the person is: showing the sides, checking what was understood, or following the moves. */
enum class Stop { Scan, Check, Guide }

/** The cube in the person's hands, as far as it is known. */
@Stable
class RealCube {
    var stop by mutableStateOf(Stop.Scan)
    val photos = mutableStateMapOf<Face, IntArray>()
    var faces by mutableStateOf(Cube().colours()); private set
    /** Stickers whose colour was a close call. */
    var doubt by mutableStateOf(emptySet<Int>()); private set
    var fault by mutableStateOf<Reading.Fault?>(null); private set

    fun understand(result: Reading.Result) { faces = result.faces; doubt = result.doubt; fault = Reading.fault(faces); stop = Stop.Check }
    fun paint(sticker: Int, colour: Face) { faces = faces.toMutableList().also { it[sticker] = colour }; doubt = doubt - sticker; fault = Reading.fault(faces) }
    fun rescan() { photos.clear(); stop = Stop.Scan }
}

/**
 * Takes someone who knows nothing about cubes from a scrambled one in their hands to a solved one: show the six
 * sides, check the result, then copy one slow turn at a time.
 */
@Composable
fun SolverPage(scramble: String?) {
    val state = LocalState.current; val view = LocalView.current
    val cube = remember { RealCube().also { c -> if (scramble != null) c.understand(Reading.Result(Cube().apply(scramble).colours(), emptySet())) } }
    DisposableEffect(view) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }
    // Back goes one stop back, never straight out of a half-followed solution.
    BackHandler(cube.stop != Stop.Scan) { if (cube.stop == Stop.Guide) cube.stop = Stop.Check else cube.rescan() }
    Box(Modifier.fillMaxSize()) {
        AnimatedContent(cube.stop, transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(120)) }, label = "solver") { stop ->
            when (stop) {
                Stop.Scan -> ScanStop(cube, state::back)
                Stop.Check -> CheckStop(cube)
                Stop.Guide -> GuideStop(cube, state::back)
            }
        }
    }
}
