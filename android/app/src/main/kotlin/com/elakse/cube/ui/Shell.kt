package com.elakse.cube.ui

import android.provider.Settings.Global
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.elakse.cube.App
import com.elakse.cube.blind.BlindPage
import com.elakse.cube.blind.LettersPage
import com.elakse.cube.core.Kind
import com.elakse.cube.design.CubeTheme
import com.elakse.cube.design.Glyph
import com.elakse.cube.design.Grid
import com.elakse.cube.design.Icon
import com.elakse.cube.design.LocalCover
import com.elakse.cube.design.LocalMorph
import com.elakse.cube.design.LocalMotion
import com.elakse.cube.design.Morph
import com.elakse.cube.design.Undo
import com.elakse.cube.design.palette
import com.elakse.cube.design.press
import com.elakse.cube.feel.Cue
import com.elakse.cube.feel.Feel
import com.elakse.cube.feel.LocalFeel
import com.elakse.cube.intro.Intro
import com.elakse.cube.look.AppearancePage
import com.elakse.cube.reward.LocalTilt
import com.elakse.cube.reward.RewardStage
import com.elakse.cube.reward.Tilt
import com.elakse.cube.settings.DebugPage
import com.elakse.cube.settings.AccountPage
import com.elakse.cube.settings.HapticsPage
import com.elakse.cube.settings.SettingsPage
import com.elakse.cube.settings.VideoPage
import com.elakse.cube.solver.SolverPage
import com.elakse.cube.solves.SolvePage
import com.elakse.cube.solves.SolvesScreen
import com.elakse.cube.stats.InsightPage
import com.elakse.cube.stats.RanksPage
import com.elakse.cube.stats.StatsScreen
import com.elakse.cube.timer.CategorySheet
import com.elakse.cube.timer.TimerModel
import com.elakse.cube.timer.TimerScreen
import com.elakse.cube.train.CasePage
import com.elakse.cube.train.RoundPage
import com.elakse.cube.train.TrainScreen
import com.elakse.cube.video.Camera
import com.elakse.cube.video.LocalCamera
import kotlinx.coroutines.flow.drop

/** The whole interface: four tabs, the pages that open over them, and what floats above both. */
@Composable
fun Shell(app: App, camera: Camera, tilt: Tilt, feel: Feel, state: AppState = remember { AppState() }) {
    CompositionLocalProvider(LocalApp provides app, LocalState provides state, LocalCamera provides camera, LocalCover provides state.cover, LocalTilt provides tilt, LocalFeel provides feel) {
        val settings = settings(); val space = workspace()
        val still = LocalContext.current.contentResolver.let { Global.getFloat(it, Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
        CubeTheme(settings.mode, settings.accent, settings.accentColor) {
            CompositionLocalProvider(LocalMotion provides (settings.effects && !still)) {
                val view = LocalView.current; val scope = rememberCoroutineScope()
                val model = remember {
                    TimerModel(app, scope, feel, camera)
                }
                remember(state) { if (!app.greeted) { app.greeted = true; state.intro = settings.effects && !still }; null }
                val lightClock = if (state.intro) false else state.darkTop?.takeIf { state.top == null && state.tab == Tab.Stats } ?: palette.dark
                LaunchedEffect(lightClock) { (view.context as? android.app.Activity)?.window?.let { WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars = !lightClock } }
                LaunchedEffect(Unit) { model.reward = state.demo ?: model.reward }
                Box(Modifier.fillMaxSize().background(palette.bg)) {
                    if (space.ready) {
                        Screens(state, model)
                        NavBar(state)
                        RewardStage(if (state.top == null && state.tab == Tab.Timer) model.reward else null, model.rewards, model.digits) { model.reward = null }
                        Undo(state.undo, if (state.top != null) 96.dp else if (space.active?.kind == Kind.Phone && state.tab == Tab.Timer) 104.dp + Grid.nav else 152.dp)
                        CategorySheet()
                    }
                    if (state.intro) Intro(state.introAt) { state.intro = false }
                }
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun Screens(state: AppState, model: TimerModel) {
    val saved = rememberSaveableStateHolder()
    BackHandler(state.pages.isNotEmpty() || state.tab != Tab.Timer) { if (state.pages.isNotEmpty()) state.back() else state.go(Tab.Timer) }
    val here: Any = state.top ?: Tab.entries
    SharedTransitionLayout { AnimatedContent(here to state.pages.size, transitionSpec = {
        val deeper = targetState.second.compareTo(initialState.second)
        if (deeper == 0) fadeIn(tween(180)) togetherWith fadeOut(tween(120))
        else (fadeIn(tween(200)) + slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 7 * deeper }) togetherWith (fadeOut(tween(140)) + slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { -it / 12 * deeper })
    }, label = "screens") { (screen, _) ->
        saved.SaveableStateProvider(if (screen is Page) screen.toString() else "tabs") {
            Box(Modifier.fillMaxSize().background(palette.bg)) {
                CompositionLocalProvider(LocalMorph provides Morph(this@SharedTransitionLayout, this@AnimatedContent)) { if (screen is Page) PageHost(screen) else Tabs(state, model) }
            }
        }
    } }
}

/** The four tabs side by side: a sideways drag takes them along, and a tap below brings one straight in. */
@Composable
private fun Tabs(state: AppState, model: TimerModel) {
    val feel = LocalFeel.current
    val shown = remember(state.jumps) { Animatable(if (state.jumps == 0) 1f else 0f) }
    LaunchedEffect(shown) { shown.animateTo(1f, tween(180)) }
    // A tab reached by dragging is felt as it takes over; one that was tapped already was.
    LaunchedEffect(state) { var known = state.jumps; snapshotFlow { state.tab }.drop(1).collect { if (state.jumps == known) feel.play(Cue.Select); known = state.jumps } }
    HorizontalPager(state.tabs, Modifier.fillMaxSize().graphicsLayer { alpha = shown.value }, userScrollEnabled = !((state.immersed || state.steady) && state.tab == Tab.Timer), key = { it }) { page ->
        when (Tab.entries[page]) {
            Tab.Timer -> TimerScreen(model)
            Tab.Solves -> SolvesScreen()
            Tab.Stats -> StatsScreen()
            Tab.Train -> TrainScreen()
        }
    }
}

@Composable
private fun PageHost(page: Page) = when (page) {
    Page.Settings -> SettingsPage()
    Page.Appearance -> AppearancePage()
    Page.Ranks -> RanksPage()
    is Page.Insight -> InsightPage(page.topic)
    Page.Blind -> BlindPage()
    Page.VideoSetup -> VideoPage()
    Page.Debug -> DebugPage()
    Page.Haptics -> HapticsPage()
    Page.Account -> AccountPage()
    is Page.Solver -> SolverPage(page.scramble)
    is Page.Letters -> LettersPage(page.scheme)
    is Page.SolveDetail -> SolvePage(page.category, page.id)
    is Page.Case -> CasePage(page.set, page.id)
    is Page.Round -> RoundPage(page.set, page.ids)
}

private val Tab.glyph get() = when (this) { Tab.Timer -> Glyph.Timer; Tab.Solves -> Glyph.List; Tab.Stats -> Glyph.Chart; Tab.Train -> Glyph.Dumbbell }

@Composable
private fun BoxScope.NavBar(state: AppState) {
    val away by animateFloatAsState(if (state.top != null || (state.immersed && state.tab == Tab.Timer) || state.cover.count > 0) 1f else 0f, spring(.9f, 320f), label = "nav")
    if (away >= 1f) return
    // On the Timer the bar has a ground of its own: above it a touch starts the clock, on it a touch goes elsewhere.
    val ground by animateColorAsState(if (state.tab == Tab.Timer) palette.paper else palette.paper.copy(alpha = 0f), label = "ground")
    Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().graphicsLayer { translationY = away * 140.dp.toPx(); alpha = 1f - away }.background(ground).pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } }.navigationBarsPadding().height(Grid.nav).padding(horizontal = 12.dp)) {
        for (tab in Tab.entries) {
            val on = tab == state.tab
            val color by animateColorAsState(if (on) palette.accent else palette.muted, label = "tab"); val lift by animateFloatAsState(if (on) 1.1f else 1f, spring(.5f, 500f), label = "lift")
            Box(Modifier.weight(1f).fillMaxHeight().semantics { selected = on }.press(tab.name, cue = if (on) Cue.Tap else Cue.Select) { state.go(tab) }, Alignment.Center) { Icon(tab.glyph, Modifier.graphicsLayer { scaleX = lift; scaleY = lift }, size = 26.dp, color = color, weight = if (on) 2.4f else 1.8f) }
        }
    }
}
