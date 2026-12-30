package com.elakse.cube.cube

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.design.Glyph
import com.elakse.cube.design.Icon
import com.elakse.cube.design.Label
import com.elakse.cube.design.palette
import com.elakse.cube.design.press
import com.elakse.cube.feel.Cue
import com.elakse.cube.timer.LONG
import com.elakse.cube.timer.columns

/** The moves of a player as cells: tap one to stop there. A long scramble is [dense], so it leaves room for the cube. */
@Composable
fun MoveGrid(player: Player, modifier: Modifier = Modifier, dense: Boolean = player.moves.size > LONG, row: Dp = if (dense) 30.dp else 36.dp) = Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
    val p = palette; var at = 0; val across = columns(player.moves.size, if (dense) 9 else 8)
    for (line in player.moves.chunked(across)) Row(Modifier.fillMaxWidth(), if (player.moves.size <= 8) Arrangement.Center else Arrangement.Start) {
        for (move in line) {
            val i = at++; val on = i == player.current
            val back by animateColorAsState(if (on) p.solid else Color.Transparent, label = "move")
            Box(Modifier.weight(1f, fill = true).height(row).press(move, cue = Cue.Select) { player.seek(i + 1) }.clip(RoundedCornerShape(12.dp)).background(back), Alignment.Center) {
                Label(move, if (dense) 16.sp else 18.sp, mono = true, color = if (on) p.onSolid else if (i < player.current) p.ink else p.muted)
            }
        }
        repeat(across - line.size) { Box(Modifier.weight(1f)) }
    }
}

/** A long list of moves in a window of its own that keeps the current one in sight. */
@Composable
fun MoveReel(player: Player, modifier: Modifier = Modifier, row: Dp = 36.dp) {
    val scroll = rememberScrollState(); val high = with(LocalDensity.current) { row.roundToPx() }; val across = columns(player.moves.size)
    LaunchedEffect(player.current / across) { scroll.animateScrollTo(((player.current / across - 1) * high).coerceAtLeast(0)) }
    MoveGrid(player, modifier.height(row * 3.5f).verticalScroll(scroll), false, row)
}

/** The round play button shared by every player. */
@Composable
fun PlayKey(player: Player, modifier: Modifier = Modifier, size: Dp = 68.dp) =
    Box(modifier.size(size).press(if (player.playing) "Pause" else "Play", cue = Cue.Release, down = Cue.Press) { player.toggle() }.clip(RoundedCornerShape(size * .36f)).background(palette.solid), Alignment.Center) {
        Icon(if (player.playing) Glyph.Pause else Glyph.Play, size = 28.dp, color = palette.onSolid, weight = 2.4f)
    }
