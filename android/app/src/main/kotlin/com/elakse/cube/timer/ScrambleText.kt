package com.elakse.cube.timer

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.design.Inter
import com.elakse.cube.design.Label
import com.elakse.cube.design.palette
import com.elakse.cube.design.press

/** How many columns fill a block of moves most evenly: at most [most], in as few lines as that allows. */
fun columns(count: Int, most: Int = 8): Int { if (count == 0) return most; val lines = (count + most - 1) / most; return (count + lines - 1) / lines }

/**
 * A scramble in two or three centred lines. Each move takes the room of its own letters and the space between any two is
 * the same, so U' R is no further apart than F2 U2. It is as large as [large] allows and the widest line fits.
 */
@Composable
fun ScrambleText(scramble: String, modifier: Modifier = Modifier, large: Boolean = true, onClick: (() -> Unit)? = null) = BoxWithConstraints(modifier.fillMaxWidth()) {
    val long = scramble.count { it == ' ' } >= LONG; val top = if (long) 18f else if (large) 22f else 20f; val room = constraints.maxWidth; val density = LocalDensity.current; val measurer = rememberTextMeasurer()
    AnimatedContent(scramble, Modifier.fillMaxWidth().heightIn(min = (top * LINE * 2).dp).then(if (onClick != null) Modifier.press("New scramble", onClick = onClick) else Modifier), { (fadeIn(tween(200)) + slideInVertically { it / 8 }) togetherWith fadeOut(tween(120)) }, label = "scramble") { text ->
        val moves = text.split(' ').filter { it.isNotEmpty() }; val lines = moves.chunked(columns(moves.size, if (long) 12 else ACROSS))
        val size = remember(text, room, top) {
            val style = TextStyle(fontSize = top.sp, fontWeight = FontWeight(500), fontFamily = Inter, fontFeatureSettings = "tnum")
            fun widest(size: Float) = lines.maxOfOrNull { line -> line.sumOf { measurer.measure(it, style.copy(fontSize = size.sp)).size.width } + with(density) { (size * GAP).dp.roundToPx() } * (line.size - 1) } ?: 0
            // Letters are rounded to whole pixels at each size, so what fits is measured at that size, never worked out from another.
            var size = top; while (size > 8f) { val wide = widest(size); if (wide <= room) break; size = minOf(size * room / wide, size - .1f) }
            size
        }
        Column(Modifier.fillMaxWidth()) {
            for (line in lines) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy((size * GAP).dp, Alignment.CenterHorizontally)) { for (move in line) Label(move, size.sp, Modifier.wrapContentWidth(unbounded = true), height = (size * LINE).sp, color = palette.ink, tight = false) }
        }
    }
}

/** A scramble of more moves than these, like a 4x4's, is written smaller. */
const val LONG = 24

/** Moves in a line; the space between two and the height of a line, for the size of the letters. */
private const val ACROSS = 11; private const val GAP = .54f; const val LINE = 1.44f
