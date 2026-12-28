package com.elakse.cube.timer

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.design.Label
import com.elakse.cube.design.palette
import com.elakse.cube.design.press

/** How many columns fill a block of moves most evenly: at most [most], in as few lines as that allows. */
fun columns(count: Int, most: Int = 8): Int { if (count == 0) return most; val lines = (count + most - 1) / most; return (count + lines - 1) / lines }

/** A scramble as an even grid: each move keeps its own cell, close to the next, so two lines hold a whole one at a size that reads from a distance. */
@Composable
fun ScrambleText(scramble: String, modifier: Modifier = Modifier, large: Boolean = true, onClick: () -> Unit) = BoxWithConstraints(modifier.fillMaxWidth()) {
    val size = minOf(maxWidth.value / ACROSS * .65f, if (large) 24f else 21f)
    AnimatedContent(scramble, Modifier.fillMaxWidth().heightIn(min = (size * LINE * 2).dp).press("New scramble", onClick = onClick), { (fadeIn(tween(200)) + slideInVertically { it / 8 }) togetherWith fadeOut(tween(120)) }, label = "scramble") { text ->
        val moves = text.split(' ').filter { it.isNotEmpty() }; val across = columns(moves.size, ACROSS); val cell = maxWidth / across
        Column(Modifier.fillMaxWidth()) {
            for (line in moves.chunked(across)) Row { for (move in line) Label(move, size.sp, Modifier.width(cell), mono = true, align = TextAlign.Center, height = (size * LINE).sp, color = palette.ink) }
        }
    }
}

/** Moves in a line, and the height of a line for its letters. */
private const val ACROSS = 11; private const val LINE = 1.36f
