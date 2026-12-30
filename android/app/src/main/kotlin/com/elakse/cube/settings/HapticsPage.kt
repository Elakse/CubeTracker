package com.elakse.cube.settings

import androidx.compose.animation.core.animateFloatAsState
import com.elakse.cube.design.Unfold
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.data.Character
import com.elakse.cube.data.FeelSettings
import com.elakse.cube.data.Hold
import com.elakse.cube.design.Glyph
import com.elakse.cube.design.Grid
import com.elakse.cube.design.Label
import com.elakse.cube.design.Segments
import com.elakse.cube.design.Slider
import com.elakse.cube.design.TopRow
import com.elakse.cube.design.palette
import com.elakse.cube.design.press
import com.elakse.cube.feel.Cue
import com.elakse.cube.feel.LocalFeel
import com.elakse.cube.feel.Voices
import com.elakse.cube.timer.TimerEngine
import com.elakse.cube.ui.LocalApp
import com.elakse.cube.ui.LocalState
import com.elakse.cube.ui.settings
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** How the app feels in the hand. Every choice is felt as it is made. */
@Composable
fun HapticsPage() {
    val app = LocalApp.current; val state = LocalState.current; val feel = LocalFeel.current; val p = palette; val f = settings().feel
    fun set(block: (FeelSettings) -> FeelSettings) = app.prefs.update { it.copy(feel = block(it.feel)) }
    var tries by remember { mutableIntStateOf(0) }; var at by remember { mutableFloatStateOf(1f) }
    // The hold, as on the Timer: the drawing and the motor run on the same clock.
    LaunchedEffect(tries, f.hold) {
        if (tries == 0) return@LaunchedEffect
        // The choice itself is felt first, and is already in force.
        delay(280)
        feel.swell(TimerEngine.HOLD_MS.toInt()); at = 0f
        val start = withFrameNanos { it }
        while (at < 1f) withFrameNanos { at = ((it - start) / 1e6f / TimerEngine.HOLD_MS).coerceAtMost(1f) }
        feel.play(Cue.Ready)
    }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        TopRow("Haptics", state::back)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 10.dp)) {
            SwitchRow(Glyph.Buzz, "Haptics", f.on) { v -> set { it.copy(on = v) } }
            Unfold(!feel.allowed) { Label("Touch vibration is off in Android's settings", 14.sp, Modifier.padding(horizontal = Grid.margin, vertical = 6.dp), color = p.danger, lines = 2) }
            val awake by animateFloatAsState(if (f.on) 1f else .4f, label = "awake"); val turning by animateFloatAsState(if (f.cube) 1f else .4f, label = "turning")
            Column(Modifier.graphicsLayer { alpha = awake }) {
                Row(Modifier.fillMaxWidth().padding(horizontal = Grid.margin).padding(top = 22.dp), Arrangement.SpaceBetween) { Label("Strength", 17.sp); Label("${(f.strength * 100).roundToInt()}%", 17.sp, weight = 600, color = p.muted) }
                Slider(f.strength, { v -> set { it.copy(strength = (v * 100).roundToInt() / 100f) } }, "Strength", Modifier.padding(horizontal = 13.dp)) { feel.play(Cue.Ready) }
                Label("Character", 17.sp, Modifier.padding(start = Grid.margin, top = 30.dp, bottom = 12.dp))
                Segments(Character.entries, f.character, { c -> set { it.copy(character = c) } }, Modifier.fillMaxWidth().padding(horizontal = 20.dp), { it.name }) { c, color -> Label(c.name, 16.sp, weight = 600, color = color) }
                Label("Timer hold", 17.sp, Modifier.padding(start = Grid.margin, top = 34.dp, bottom = 12.dp))
                Segments(Hold.entries, f.hold, { h -> set { it.copy(hold = h) }; tries++ }, Modifier.fillMaxWidth().padding(horizontal = 20.dp), { it.name }) { h, color -> Label(h.name, 16.sp, weight = 600, color = color) }
                Swell(f.hold, { at }, Modifier.padding(horizontal = Grid.margin).padding(top = 22.dp).fillMaxWidth().height(84.dp).press("Try it", cue = null) { tries++ })
                Column(Modifier.padding(top = 26.dp)) {
                    SwitchRow(Glyph.Cube, "Cube turns", f.cube) { v -> set { it.copy(cube = v) } }
                    // Its place stays while the cube is silent, so nothing below it moves.
                    Column(Modifier.graphicsLayer { alpha = turning }) { SwitchRow(Glyph.Notch, "Only when a turn lands", f.landing) { v -> set { it.copy(landing = v) } } }
                    SwitchRow(Glyph.Tap, "Buttons and menus", f.touch) { v -> set { it.copy(touch = v) } }
                }
            }
        }
    }
}

/** The hold drawn as it is felt: the finger landing, what grows, and the knock that says it is ready. */
@Composable
private fun Swell(hold: Hold, at: () -> Float, modifier: Modifier) {
    val on = palette.accent; val off = palette.faint
    Canvas(modifier) {
        val now = at(); val wide = 4.dp.toPx(); val end = size.width - wide / 2
        fun bar(part: Float, high: Float, past: Boolean) = drawLine(if (past) on else off, Offset(wide / 2 + part * (end - wide / 2), size.height - wide / 2), Offset(wide / 2 + part * (end - wide / 2), size.height - wide / 2 - high * (size.height - wide)), wide, StrokeCap.Round)
        for (i in 0..BARS) {
            val part = i / (BARS + 4f); val time = i / BARS.toFloat()
            val high = when (hold) { Hold.Rise -> Voices.rise(time); Hold.Beat -> if (Voices.BEATS.any { abs(it - time) < .5f / BARS }) .3f + .5f * time else .05f; Hold.Quiet -> .05f }
            bar(part, if (i == 0) .5f else high, now >= time)
        }
        bar(1f, 1f, now >= 1f)
    }
}
private const val BARS = 34
