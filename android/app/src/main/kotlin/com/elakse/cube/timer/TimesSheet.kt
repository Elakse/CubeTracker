package com.elakse.cube.timer

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.core.Penalty
import com.elakse.cube.core.Stats
import com.elakse.cube.core.Times
import com.elakse.cube.data.History
import com.elakse.cube.design.Grid
import com.elakse.cube.design.Label
import com.elakse.cube.design.palette
import com.elakse.cube.design.press
import kotlinx.coroutines.launch

val SHEET_PEEK = 88.dp

/** The averages at the foot of the Timer; pull it up for every time in the category. */
@Composable
fun TimesSheet(history: History?, away: Boolean, onOpen: (String) -> Unit) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val density = LocalDensity.current; val scope = rememberCoroutineScope()
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 56.dp
    val foot = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + Grid.nav
    val travel = with(density) { (maxHeight - top - foot - SHEET_PEEK).toPx() }
    val up = remember { Animatable(0f) }
    var target by remember { mutableStateOf(false) }
    val hidden by animateFloatAsState(if (away) 1f else 0f, spring(.9f, 300f), label = "away")
    fun settle(open: Boolean) { target = open; scope.launch { up.animateTo(if (open) 1f else 0f, spring(.86f, 340f)) } }
    fun drag(dy: Float) { scope.launch { up.snapTo((up.value - dy / travel).coerceIn(0f, 1f)) } }
    fun release(v: Float) = settle(if (v > 900) false else if (v < -900) true else if (target) up.value > .82f else up.value > .18f)
    LaunchedEffect(away) { if (away && target) settle(false) }
    BackHandler(target) { settle(false) }

    val nested = remember(travel) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset = if (up.value < 1f && available.y < 0) { drag(available.y); Offset(0f, available.y) } else Offset.Zero
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset = if (available.y > 0 && source == NestedScrollSource.UserInput) { drag(available.y); Offset(0f, available.y) } else Offset.Zero
            override suspend fun onPreFling(available: Velocity): Velocity = if (up.value < 1f) { release(available.y); available } else Velocity.Zero
        }
    }
    Box(Modifier.padding(top = top).fillMaxSize()) { Column(
        Modifier.fillMaxSize().graphicsLayer { translationY = travel * (1f - up.value) + hidden * 260.dp.toPx() }
            .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)).background(palette.paper).pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } },
    ) {
        Column(
            Modifier.fillMaxWidth().height(SHEET_PEEK).draggable(rememberDraggableState { drag(it) }, Orientation.Vertical, onDragStopped = { release(it) }, interactionSource = remember { MutableInteractionSource() })
                .press("Times") { settle(!target) }.padding(horizontal = 16.dp),
        ) {
            Box(Modifier.fillMaxWidth().height(22.dp), Alignment.Center) { Box(Modifier.size(36.dp, 4.dp).clip(CircleShape).background(palette.faint)) }
            val profile = history?.profile; val values = history?.values ?: DoubleArray(0)
            Row(Modifier.fillMaxWidth()) {
                Stat("best", profile?.best?.takeIf { it.isFinite() }, palette.accent); Stat("mean", profile?.takeIf { it.valid > 0 }?.let { it.sum / it.valid })
                Stat("ao5", Stats.average(values, 5)); Stat("ao12", Stats.average(values, 12))
            }
        }
        if (up.value > .01f && history != null) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 10.dp).graphicsLayer { alpha = up.value }) {
                val best = history.profile.averages
                Stat("best ao5", best[5]?.takeIf { it.isFinite() }, palette.accent); Stat("best ao12", best[12]?.takeIf { it.isFinite() }, palette.accent); Stat("ao100", Stats.average(history.values, 100)); Stat("best ao100", best[100]?.takeIf { it.isFinite() }, palette.accent)
            }
            AllTimes(history, Modifier.weight(1f).nestedScroll(nested).graphicsLayer { alpha = up.value }, PaddingValues(12.dp, 0.dp, 12.dp, foot + 28.dp), onOpen)
        }
    }
    // The list fades out before it reaches the navigation.
    if (up.value > .01f) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(foot + 34.dp).graphicsLayer { alpha = up.value }.background(Brush.verticalGradient(0f to palette.paper.copy(alpha = 0f), .3f to palette.paper))) }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.Stat(name: String, value: Double?, color: Color = palette.ink) = Column(Modifier.weight(1f), Arrangement.spacedBy(1.dp), Alignment.CenterHorizontally) {
    Label(Times.format(value), 21.sp, weight = 600, color = if (value == null) palette.faint else color, tight = true); Label(name, 12.5.sp, color = palette.muted)
}

@Composable
private fun AllTimes(history: History, modifier: Modifier, padding: PaddingValues, onOpen: (String) -> Unit) {
    val n = history.size; val best = history.profile.best; val p = palette
    LazyVerticalGrid(GridCells.Fixed(4), modifier.fillMaxWidth(), rememberLazyGridState(), padding) {
        items(n, { history.solves[n - 1 - it].id }) { i ->
            val s = history.solves[n - 1 - i]
            Box(Modifier.height(50.dp).press { onOpen(s.id) }, Alignment.Center) {
                Label(Times.format(s.value) + if (s.penalty == Penalty.Plus2) "+" else "", 17.sp, mono = true, weight = if (s.value == best) 600 else 500, color = if (s.penalty == Penalty.Dnf) p.muted else p.grade(history.standing(s.value)))
            }
        }
    }
}
