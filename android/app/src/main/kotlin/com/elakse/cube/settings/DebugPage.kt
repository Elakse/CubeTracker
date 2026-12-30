package com.elakse.cube.settings

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.core.Effect
import com.elakse.cube.core.Reward
import com.elakse.cube.core.TitleStatus
import com.elakse.cube.core.Puzzle
import com.elakse.cube.core.Titles
import com.elakse.cube.design.Glyph
import com.elakse.cube.design.Grid
import com.elakse.cube.design.Icon
import com.elakse.cube.design.Label
import com.elakse.cube.design.Slider
import com.elakse.cube.design.TextSegments
import com.elakse.cube.design.TopRow
import com.elakse.cube.design.palette
import com.elakse.cube.design.press
import com.elakse.cube.reward.Digits
import com.elakse.cube.reward.RankArt
import com.elakse.cube.reward.RankLook
import com.elakse.cube.reward.RankPictures
import com.elakse.cube.reward.RewardStage
import com.elakse.cube.reward.Samples
import com.elakse.cube.reward.onCard
import com.elakse.cube.stats.RankHeader
import com.elakse.cube.timer.Moment
import com.elakse.cube.timer.TimerMotion
import com.elakse.cube.ui.LocalApp
import com.elakse.cube.ui.LocalState
import com.elakse.cube.ui.settings

/** What the tools can do to the page: for now, play an effect over it. */
@Stable
private class Bench { var playing by mutableStateOf<Reward?>(null); var plays by mutableIntStateOf(0); var moment by mutableStateOf<Pair<Moment, Long>?>(null)
    fun play(reward: Reward) { playing = reward; moment = null; plays++ }
    fun play(what: Moment) { playing = null; moment = what to SystemClock.uptimeMillis() }
}

/** A tool of the debug panel. To add one: a line in [TOOLS] with what it shows. */
private class Tool(val name: String, val content: @Composable (Bench) -> Unit)
private val TOOLS = listOf(Tool("Before the first rank") { Mould() }, Tool("Ranks") { Ranks(it) }, Tool("Effects") { Effects(it) }, Tool("Timer") { TimerMoments(it) }, Tool("Startup") { Startup() })

@Composable
fun DebugPage() {
    val state = LocalState.current; val bench = remember { Bench() }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            TopRow("Debug", state::back)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding()) {
                for (tool in TOOLS) { Label(tool.name, 21.sp, Modifier.padding(start = 8.dp, top = 20.dp, bottom = 12.dp), weight = 700); tool.content(bench) }
                Box(Modifier.height(Grid.section))
            }
        }
        Stage(bench)
    }
}

/** Lays tools' buttons out in even rows. */
@Composable
private fun <T> Tiles(items: List<T>, across: Int, tile: @Composable BoxScope.(T) -> Unit, label: (T) -> String, onClick: (T) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    for (line in items.chunked(across)) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        for (item in line) Box(Modifier.weight(1f).height(84.dp).press(label(item)) { onClick(item) }.clip(RoundedCornerShape(24.dp)).background(palette.raise), Alignment.Center) { tile(item) }
        repeat(across - line.size) { Box(Modifier.weight(1f)) }
    }
}

/** The banner of Insights while no rank has been reached, with as much clay as wanted. */
@Composable
private fun Mould() {
    var count by remember { mutableIntStateOf(137) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RankHeader(TitleStatus(count, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, null, null, 0, false), Modifier, 0.dp) {}
        Slider(count / (Titles.WINDOW - 1f), { count = Math.round(it * (Titles.WINDOW - 1)) }, "Solves")
        TextSegments(FILLS.map { "$it" }, FILLS.indexOfLast { it <= count }, { count = FILLS[it] }, Modifier.fillMaxWidth())
    }
}
private val FILLS = listOf(0, 1, 125, 250, 375, 499)

@Composable
private fun Ranks(bench: Bench) = Tiles((1..Puzzle.Three.ladder.size).toList(), 2, { level ->
    RankArt(level, Modifier.fillMaxSize(), detail = RankPictures.Detail.List, follow = false); Label(Titles.label(Puzzle.Three.ladder[level - 1]), 27.sp, Modifier.align(Alignment.CenterStart).padding(start = 18.dp), weight = 800, color = RankLook.of(level).accent)
}, { "Sub ${Titles.label(Puzzle.Three.ladder[it - 1])}" }) { bench.play(Titles.rankUp(it)) }

/** Everything that is not reaching a rank. */
private val EFFECTS = linkedMapOf(
    Effect.Shatter to Glyph.Star, Effect.Settle to Glyph.Chart, Effect.Prism to Glyph.Layers, Effect.Breach to Glyph.TrendDown, Effect.Seal to Glyph.TrendUp,
    Effect.Oxidation to Glyph.Scratch, Effect.Polish to Glyph.Spark, Effect.Ripple to Glyph.Tap, Effect.Thud to Glyph.Clock, Effect.Accident to Glyph.Timer,
)

@Composable
private fun Effects(bench: Bench) = Tiles(EFFECTS.keys.toList(), 3, { effect ->
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) { Icon(EFFECTS.getValue(effect), color = palette.accent); Label(effect.name, 13.sp, color = palette.muted) }
}, { it.name }) { bench.play(Samples.of(it)) }

/** What the timer does around the time, in the style chosen in Settings. The stop is Ripple, among the effects. */
@Composable
private fun TimerMoments(bench: Bench) {
    val app = LocalApp.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TimerStyles(settings().timerStyle, Modifier.fillMaxWidth()) { v -> app.prefs.update { it.copy(timerStyle = v) } }
        Tiles(Moment.entries, 3, { Label(it.name, 15.sp, weight = 600) }, { it.name }) { bench.play(it) }
    }
}

@Composable
private fun Startup() { val state = LocalState.current; Tiles(listOf(Glyph.Play), 3, { Icon(it, color = palette.accent) }, { "Play the startup animation" }) { state.intro = true } }

@Composable
private fun BoxScope.Stage(bench: Bench) {
    bench.moment?.let { (what, since) ->
        BackHandler { bench.moment = null }
        Box(Modifier.fillMaxSize().background(palette.bg).press("Close") { bench.moment = null }, Alignment.Center) { TimerMotion(settings().timerStyle, what, since); Label("···", 100.sp, weight = 500, tight = true) }
    }
    val reward = bench.playing ?: return
    BackHandler { bench.playing = null }
    if (!reward.effect.onCard) Box(Modifier.fillMaxSize().background(palette.bg))
    // The Timer writes these two where its cube is; here they need a place of their own.
    if (reward.effect == Effect.Thud || reward.effect == Effect.Accident) Box(Modifier.fillMaxWidth().fillMaxHeight(.45f), Alignment.Center) { Label(reward.line, 27.sp, Modifier.padding(horizontal = 36.dp), weight = 700, color = palette.trend, align = TextAlign.Center, lines = 4, height = 34.sp) }
    RewardStage(reward, bench.plays, remember { Digits() }) { bench.playing = null }
}
