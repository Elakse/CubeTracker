package com.elakse.cube.design

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.activity.compose.BackHandler
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.elakse.cube.feel.Cue
import com.elakse.cube.feel.LocalFeel

/**
 * Anything that can be tapped: it gives way a little under the finger. [cue] is what a tap feels like, null when what it
 * sets in motion is felt instead; [down] is for keys that are felt going down as well.
 */
fun Modifier.press(label: String? = null, enabled: Boolean = true, onLong: (() -> Unit)? = null, cue: Cue? = Cue.Tap, down: Cue? = null, onClick: () -> Unit) = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.93f else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "press")
    val feel = LocalFeel.current
    if (down != null) LaunchedEffect(pressed) { if (pressed) feel.play(down) }
    graphicsLayer { scaleX = scale; scaleY = scale }
        .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier)
        .combinedClickable(source, null, enabled, role = Role.Button, onLongClick = onLong?.let { { feel.play(Cue.Latch(true)); it() } }, hapticFeedbackEnabled = false, onClick = { if (cue != null) feel.play(cue); onClick() })
}

@Composable
fun IconKey(glyph: Glyph, label: String, modifier: Modifier = Modifier, color: Color = palette.muted, size: Dp = 24.dp, box: Dp = Grid.key, fill: Boolean = glyph.filled, onClick: () -> Unit) =
    Box(modifier.size(box).press(label, onClick = onClick), Alignment.Center) { val ink by animateColorAsState(color, label = "ink"); Swap(glyph, at = Alignment.Center) { Icon(it, size = size, color = ink, fill = fill) } }

/** A choice between a few options; the filled thumb slides to the chosen one. */
@Composable
fun <T> Segments(options: List<T>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier, describe: (T) -> String = { it.toString() }, content: @Composable (T, Color) -> Unit) {
    val at by animateFloatAsState(options.indexOf(selected).coerceAtLeast(0).toFloat(), spring(0.8f, Spring.StiffnessMediumLow), label = "thumb")
    val p = palette
    Arrival(selected, { kotlin.math.abs(at - options.indexOf(selected)) < .1f }, Cue.Select)
    Row(
        modifier.height(Grid.bar).clip(RoundedCornerShape(22.dp)).background(p.raise).padding(4.dp).drawBehindThumb(at, options.size, p.solid),
    ) {
        for (option in options) {
            val on = option == selected
            val color by animateColorAsState(if (on) p.onSolid else p.muted, label = "segment")
            Box(Modifier.weight(1f).fillMaxHeight().semantics { this.selected = on }.press(describe(option), cue = if (on) Cue.Tap else Cue.Release) { onSelect(option) }, Alignment.Center) { content(option, color) }
        }
    }
}

/** Plays [cue] when something set off by a change of [key] gets [there], not when it leaves. Nothing on the first showing. */
@Composable
fun Arrival(key: Any?, there: () -> Boolean, cue: Cue) {
    val feel = LocalFeel.current; val arrived by rememberUpdatedState(there); val what by rememberUpdatedState(cue); var known by remember { mutableStateOf(key) }
    LaunchedEffect(key) { if (known != key) { known = key; snapshotFlow { arrived() }.first { it }; feel.play(what) } }
}
private fun Modifier.drawBehindThumb(at: Float, count: Int, color: Color) = drawBehind {
    val w = size.width / count
    drawRoundRect(color, Offset(at * w, 0f), Size(w, size.height), CornerRadius(18.dp.toPx()))
}

@Composable
fun TextSegments(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, size: TextUnit = 16.sp) =
    Segments(options.indices.toList(), selected, onSelect, modifier, { options[it] }) { i, color -> Label(options[i], if (options[i] == "∞") 24.sp else size, weight = 600, color = color) }

/** A square button on the thumb bar, beside the segments. */
@Composable
fun BarKey(glyph: Glyph, label: String, on: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val back by animateColorAsState(if (on) palette.solid else palette.raise, label = "barkey")
    val ink by animateColorAsState(if (on) palette.onSolid else palette.muted, label = "ink")
    Box(modifier.size(Grid.bar).press(label, onClick = onClick).clip(RoundedCornerShape(22.dp)).background(back), Alignment.Center) { Swap(glyph, at = Alignment.Center) { Icon(it, color = ink) } }
}

/** The main action of a screen. */
@Composable
fun MainKey(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.(Color) -> Unit) {
    val back by animateColorAsState(if (enabled) palette.solid else palette.raise, label = "main")
    val ink = if (enabled) palette.onSolid else palette.faint
    Row(modifier.height(Grid.bar).press(label, enabled, cue = Cue.Release, down = Cue.Press, onClick = onClick).clip(RoundedCornerShape(22.dp)).background(back), Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) { content(ink) }
}

/** Where each screen keeps its one row of controls: over a soft fade, just above the navigation when it has [tabs] below. */
@Composable
fun BoxScope.ThumbBar(tabs: Boolean = true, content: @Composable RowScope.() -> Unit) = Column(
    Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Brush.verticalGradient(0f to palette.bg.copy(alpha = 0f), 0.36f to palette.bg)).padding(top = 28.dp),
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), Arrangement.spacedBy(8.dp), content = content)
    Spacer(Modifier.navigationBarsPadding().height(if (tabs) 6.dp + Grid.nav else 14.dp))
}
/** Space a list leaves at its end so nothing stays under the bar. */
val barSpace = Grid.bar + Grid.nav + 60.dp

@Composable
fun Toggle(on: Boolean, modifier: Modifier = Modifier) {
    val x by animateDpAsState(if (on) 20.dp else 0.dp, spring(0.6f, Spring.StiffnessMedium), label = "knob")
    val back by animateColorAsState(if (on) palette.solid else palette.faint, label = "track")
    Arrival(on, { if (on) x > 17.dp else x < 3.dp }, Cue.Toggle(on))
    Box(modifier.size(50.dp, 30.dp).clip(CircleShape).background(back).padding(4.dp)) { Box(Modifier.offset { IntOffset(x.roundToPx(), 0) }.size(22.dp).clip(CircleShape).background(if (on) palette.onSolid else palette.paper)) }
}

/** A line to drag along, felt as a fine wheel. With [stops] it is felt at each of them instead. */
@Composable
fun Slider(value: Float, onChange: (Float) -> Unit, label: String, modifier: Modifier = Modifier, stops: Int = 0, onDone: () -> Unit = {}) {
    val p = palette; val feel = LocalFeel.current; val marks by rememberUpdatedState(if (stops > 0) stops else TEETH)
    val change by rememberUpdatedState(onChange); val done by rememberUpdatedState(onDone)
    Canvas(
        modifier.fillMaxWidth().height(40.dp).semantics { contentDescription = label; stateDescription = "${(value * 100).roundToInt()}%" }.pointerInput(Unit) {
            awaitEachGesture {
                val knob = 11.dp.toPx()
                fun at(x: Float) = ((x - knob) / (size.width - 2 * knob)).coerceIn(0f, 1f)
                var last = -1f
                fun go(x: Float) {
                    val to = at(x)
                    if (last < 0f) feel.play(Cue.Tap)
                    else if (to != last && (to == 0f || to == 1f)) feel.play(Cue.Limit)
                    else if ((to * marks).toInt() != (last * marks).toInt()) feel.play(if (marks == TEETH) Cue.Tooth else Cue.Stop)
                    last = to; change(to)
                }
                val down = awaitFirstDown(); down.consume(); go(down.position.x)
                horizontalDrag(down.id) { it.consume(); go(it.position.x) }
                done()
            }
        },
    ) {
        val knob = 11.dp.toPx(); val x = knob + value.coerceIn(0f, 1f) * (size.width - 2 * knob); val y = size.height / 2
        drawLine(p.faint, Offset(knob, y), Offset(size.width - knob, y), 6.dp.toPx(), StrokeCap.Round)
        drawLine(p.accent, Offset(knob, y), Offset(x, y), 6.dp.toPx(), StrokeCap.Round)
        drawCircle(p.accent, knob, Offset(x, y))
    }
}

/** Teeth in the whole length of a slider: speed is felt as how fast they pass. */
private const val TEETH = 50

/** OK, +2 and DNF: the same control wherever a time can be judged. */
@Composable
fun RowScope.PenaltyKeys(penalty: com.elakse.cube.core.Penalty, onSet: (com.elakse.cube.core.Penalty) -> Unit) {
    for (p in com.elakse.cube.core.Penalty.entries) {
        val on = p == penalty
        val back by animateColorAsState(if (on) palette.soft else Color.Transparent, label = "penalty")
        Box(Modifier.weight(1f).height(Grid.bar).semantics { selected = on }.press(cue = Cue.Select) { onSet(p) }.clip(RoundedCornerShape(18.dp)).background(back), Alignment.Center) {
            val ink by animateColorAsState(if (on) palette.accent else palette.muted, label = "ink"); Label(p.code.ifEmpty { "OK" }, 18.sp, weight = 600, color = ink)
        }
    }
}

/** Counts the sheets that are open, so what floats at the foot of the screen can step aside. */
class Cover { var count by androidx.compose.runtime.mutableIntStateOf(0) }
val LocalCover = androidx.compose.runtime.staticCompositionLocalOf { Cover() }

/** A sheet from the bottom edge. Drag it down, tap outside or go back to close it. */
@Composable
fun Sheet(open: Boolean, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val shift = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    var shown by remember { mutableStateOf(open) }
    val feel = LocalFeel.current
    /** Whether letting go here would close it. */
    var leaving by remember { mutableStateOf(false) }
    LaunchedEffect(open) {
        if (open) { shown = true; leaving = false; feel.play(Cue.Open); var landed = false; shift.animateTo(0f, spring(0.86f, 380f)) { if (!landed && value < .02f) { landed = true; feel.play(Cue.Settle(.35f)) } } }
        else if (shown) { feel.play(Cue.Close); shift.animateTo(1f, tween(200)); shown = false }
    }
    val cover = LocalCover.current
    if (open) androidx.compose.runtime.DisposableEffect(cover) { cover.count++; onDispose { cover.count-- } }
    if (!shown) return
    BackHandler(open, onClose)
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = (1f - shift.value).coerceIn(0f, 1f) }.background(Color(0x99040705)).pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume(); onClose() } })
        var height by remember { mutableStateOf(1) }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().graphicsLayer { height = size.height.toInt().coerceAtLeast(1); translationY = shift.value.coerceAtLeast(-0.02f) * size.height }
                .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)).background(palette.paper).pointerInput(Unit) { awaitEachGesture { awaitFirstDown(false) } }
                .imePadding().navigationBarsPadding().padding(bottom = 20.dp),
        ) {
            Box(
                Modifier.fillMaxWidth().height(28.dp).pointerInput(Unit) {
                    detectVerticalDragGestures(onDragEnd = { if (shift.value > 0.2f) onClose() else scope.launch { shift.animateTo(0f, spring(0.86f, 380f)) } }) { change, dy -> change.consume(); val to = (shift.value + dy / height).coerceIn(0f, 1f); if ((to > .2f) != leaving) { leaving = to > .2f; feel.play(Cue.Edge(leaving)) }; scope.launch { shift.snapTo(to) } }
                }, Alignment.Center,
            ) { Box(Modifier.size(36.dp, 4.dp).clip(CircleShape).background(palette.faint)) }
            content()
        }
    }
}

/** A way back for a few seconds after something is removed; the ring is the time left. */
@Composable
fun BoxScope.Undo(state: UndoState, bottom: Dp) {
    val left = remember { Animatable(1f) }; val feel = LocalFeel.current
    val action = state.action
    LaunchedEffect(action) { if (action != null) { feel.play(Cue.Away); left.snapTo(1f); left.animateTo(0f, tween(6000, easing = LinearEasing)); state.action = null } }
    AnimatedVisibility(action != null, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = bottom), fadeIn() + scaleIn(spring(0.6f), 0.6f), fadeOut() + scaleOut()) {
        val p = palette
        Box(Modifier.size(60.dp).press("Undo", cue = Cue.Back) { state.action?.invoke(); state.action = null }.clip(CircleShape).background(p.solid), Alignment.Center) {
            Canvas(Modifier.fillMaxSize().padding(5.dp)) { drawArc(p.onSolid.copy(alpha = 0.55f), -90f, 360f * left.value, false, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round)) }
            Icon(Glyph.Reset, color = p.onSolid)
        }
    }
}
class UndoState { var action by mutableStateOf<(() -> Unit)?>(null) }

@Composable
fun Field(value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier, focus: Boolean = false, mono: Boolean = false, lines: Int = 1, size: TextUnit = 18.sp, glyph: Glyph? = null, onDone: () -> Unit = {}) {
    val requester = remember { FocusRequester() }
    if (focus) LaunchedEffect(Unit) { runCatching { requester.requestFocus() } }
    Row(modifier.clip(RoundedCornerShape(20.dp)).background(palette.raise).padding(horizontal = 16.dp, vertical = 14.dp), Arrangement.spacedBy(12.dp), if (lines > 1) Alignment.Top else Alignment.CenterVertically) {
        if (glyph != null) Icon(glyph, size = 22.dp, color = palette.muted)
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Label(hint, size, color = palette.muted, mono = mono)
            BasicTextField(
                value, onChange, Modifier.fillMaxWidth().focusRequester(requester).semantics { contentDescription = hint }, textStyle = TextStyle(palette.ink, size, FontWeight(500), fontFamily = if (mono) Mono else Inter),
                singleLine = lines == 1, minLines = if (lines > 1) 3 else 1, maxLines = lines, cursorBrush = SolidColor(palette.accent),
                keyboardOptions = KeyboardOptions(if (mono) KeyboardCapitalization.None else KeyboardCapitalization.Sentences, imeAction = if (lines == 1) ImeAction.Done else ImeAction.Default), keyboardActions = KeyboardActions { onDone() },
            )
        }
    }
}

/** A large tappable line in a sheet. */
@Composable
fun SheetRow(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, glyph: Glyph? = null, on: Boolean = false, color: Color = if (on) palette.accent else palette.ink, trailing: @Composable () -> Unit = {}) =
    Row(modifier.fillMaxWidth().height(58.dp).press(onClick = onClick).padding(horizontal = Grid.margin), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
        if (glyph != null) Icon(glyph, color = if (color == palette.ink) palette.muted else color)
        Label(text, 19.sp, Modifier.weight(1f), weight = 600, color = color)
        trailing()
    }

/** The row at the top of every full-screen page: a way out, a name, and up to two tools. */
@Composable
fun TopRow(title: String, onBack: () -> Unit, back: Glyph = Glyph.Back, quiet: Boolean = false, tools: @Composable RowScope.() -> Unit = {}) = Box(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 12.dp)) {
    IconKey(back, "Back", Modifier.align(Alignment.CenterStart), color = palette.ink, onClick = onBack)
    Label(title, if (quiet) 15.sp else 18.sp, Modifier.align(Alignment.Center), weight = if (quiet) 500 else 600, color = if (quiet) palette.muted else palette.ink)
    Row(Modifier.align(Alignment.CenterEnd), content = tools)
}

/** Keeps the clock readable once a full-bleed list has scrolled under it. */
@Composable
fun BoxScope.TopShade(on: Boolean) {
    val shade by animateFloatAsState(if (on) 1f else 0f, label = "shade")
    Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().graphicsLayer { alpha = shade }.background(Brush.verticalGradient(0f to palette.bg, .7f to palette.bg.copy(alpha = .94f), 1f to palette.bg.copy(alpha = 0f))).statusBarsPadding().height(14.dp))
}

@Composable fun Gap(height: Dp) = Spacer(Modifier.height(height))
@Composable fun RowScope.Push() = Spacer(Modifier.weight(1f).width(0.dp))
