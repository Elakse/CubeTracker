package com.elakse.cube.solver

import com.elakse.cube.design.Reveal
import com.elakse.cube.design.Swap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.core.Alg
import com.elakse.cube.core.Cube
import com.elakse.cube.core.Turn
import com.elakse.cube.core.Words
import com.elakse.cube.cube.CubePicture
import com.elakse.cube.cube.Orbit
import com.elakse.cube.cube.Pose
import com.elakse.cube.cube.orbit
import com.elakse.cube.design.BarKey
import com.elakse.cube.design.Glyph
import com.elakse.cube.design.Grid
import com.elakse.cube.design.Icon
import com.elakse.cube.design.IconKey
import com.elakse.cube.design.Label
import com.elakse.cube.design.MainKey
import com.elakse.cube.design.TopRow
import com.elakse.cube.design.palette
import com.elakse.cube.feel.Cue
import com.elakse.cube.feel.LocalFeel
import com.elakse.cube.ui.LocalApp
import com.elakse.cube.ui.settings
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * One turn at a time. The cube on screen makes it slowly, over and over, until the person has made it too and says so.
 * Step 0 is how to hold the cube, and the step after the last move is the solved cube.
 */
@Composable
fun GuideStop(cube: RealCube, onLeave: () -> Unit) {
    val app = LocalApp.current; val feel = LocalFeel.current; val p = palette; val look = settings().cube.copy(shadow = false)
    val start = remember { Cube.of(cube.faces) }
    val moves by produceState<List<String>?>(null) { value = withContext(Dispatchers.Default) { if (start.solved) emptyList() else Alg.tokens(app.scrambles.solver.solve(start)) } }
    var step by remember { mutableIntStateOf(0) }
    val orbit = remember { Orbit(yaw = FACING) }
    val list = moves
    val over = list != null && step > list.size
    val move = list?.getOrNull(step - 1)
    val before = remember(list, step) { start.copy().also { c -> list?.take((step - 1).coerceAtLeast(0))?.forEach { c.turn(Turn.of(it)) } } }
    val still = remember(before) { Pose.of(before) }
    val turned = remember(step) { Animatable(0f) }
    LaunchedEffect(move, step) {
        if (move == null) return@LaunchedEffect
        val quarters = abs(Turn.of(move).quarters)
        while (true) { turned.snapTo(0f); delay(450); turned.animateTo(1f, tween(1300 * quarters, easing = FastOutSlowInEasing)); feel.play(Cue.Notch(quarters > 1)); delay(900) }
    }
    LaunchedEffect(over) { if (over) { feel.play(Cue.Solved); Animatable(orbit.yaw).animateTo(orbit.yaw + 360f, tween(5200, easing = LinearEasing)) { orbit.yaw = value } } }
    fun go(to: Int) { step = to; orbit.yaw = FACING; orbit.pitch = 0f }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        TopRow(if (list == null || move == null) "" else "$step / ${list.size}", { cube.stop = Stop.Check }) { Reveal(move != null) { IconKey(Glyph.Scan, "Lost? Scan again") { cube.rescan() } } }
        val part by animateFloatAsState(if (list.isNullOrEmpty()) 0f else (step - 1f).coerceAtLeast(0f) / list.size, label = "progress")
        Box(Modifier.fillMaxWidth().padding(horizontal = Grid.margin).height(4.dp).clip(CircleShape).background(p.raise)) { Box(Modifier.fillMaxWidth(part).height(4.dp).clip(CircleShape).background(p.accent)) }
        CubePicture(if (move == null || turned.value == 0f) still else still.turning(Turn.of(move), turned.value), look, orbit, Modifier.weight(1f).fillMaxWidth().padding(8.dp).orbit(orbit))
        Swap(step to (list == null), Modifier.fillMaxWidth().height(136.dp).padding(horizontal = 24.dp)) { (at, waiting) ->
            val m = list?.getOrNull(at - 1)
            Column(Modifier.fillMaxSize(), Arrangement.spacedBy(8.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                when {
                    waiting -> Label("Working it out", 24.sp, weight = 700)
                    at == 0 -> { Label("Hold it like this", 30.sp, weight = 700); Label("Green middle facing you, white middle up. Keep it that way until the end.", 16.sp, color = p.muted, lines = 2, align = TextAlign.Center, height = 21.sp) }
                    m == null -> Label("Solved!", 46.sp, weight = 700, color = p.accent)
                    else -> {
                        val words = remember(m) { Words.of(m) }
                        Label("${words.part} ${words.way}${if (words.twice) ", twice" else ""}", 29.sp, weight = 700, align = TextAlign.Center, lines = 2, height = 33.sp)
                        Label(m, 26.sp, mono = true, weight = 600, color = p.accent)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp), Arrangement.spacedBy(8.dp)) {
            if (list != null) {
                Reveal(step > 0 && !over) { BarKey(Glyph.Back, "Back one turn") { go(step - 1) } }
                val text = if (over) "Done" else if (step == 0) (if (list.isEmpty()) "Next" else "Ready") else if (step == list.size) "Last one, done" else "Done, next"
                MainKey(text, { if (over) onLeave() else go(step + 1) }, Modifier.weight(1f)) { ink -> Icon(if (step == 0) Glyph.Next else Glyph.Check, color = ink, weight = 2.4f); Label(text, 18.sp, weight = 700, color = ink) }
            } else Box(Modifier.height(Grid.bar))
        }
    }
}
/** Turns the usual view so that green really looks like the side facing the person. */
private const val FACING = 21f
