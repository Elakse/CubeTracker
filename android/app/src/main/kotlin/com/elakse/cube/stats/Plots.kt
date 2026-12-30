package com.elakse.cube.stats

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.core.Insight
import com.elakse.cube.core.Stats
import com.elakse.cube.design.Fmt
import com.elakse.cube.design.Grid
import com.elakse.cube.design.Inter
import com.elakse.cube.design.Label
import com.elakse.cube.design.LocalMotion
import com.elakse.cube.design.Palette
import com.elakse.cube.design.palette
import com.elakse.cube.reward.mix
import com.elakse.cube.reward.out
import com.elakse.cube.reward.part
import kotlin.math.abs
import kotlin.math.ceil

/** What the front and the screens of Insights draw with. Everything here takes its size from where it is, so a small drawing and its large one are the same. */

internal val Glide = CubicBezierEasing(.2f, .8f, .2f, 1f)

/** Heights that grow from nothing one after another, and go on to the next ones when the figures change. */
internal class Rising { private var from = FloatArray(0); private var to = FloatArray(0); val along = Animatable(1f)
    suspend fun go(next: FloatArray, still: Boolean) {
        if (next.contentEquals(to)) return
        val now = FloatArray(to.size, ::at); from = if (now.size == next.size) now else FloatArray(next.size); to = next
        if (still) along.snapTo(1f) else { along.snapTo(0f); along.animateTo(1f, tween(620, easing = Glide)) }
    }
    // Read before anything else, or a chart drawn while still empty would never hear that it has to be drawn again.
    fun at(i: Int): Float { val now = along.value; val late = if (to.size < 2) 0f else i / (to.size - 1f) * .35f; return if (i !in to.indices) 0f else mix(from[i], to[i], out(part(now, late, late + .65f))) }
}
@Composable
internal fun rising(heights: FloatArray): Rising { val r = remember { Rising() }; val move = LocalMotion.current; LaunchedEffect(heights) { r.go(heights, !move) }; return r }

/** Runs from 0 to 1 once, when what it belongs to appears. */
@Composable
internal fun arriving(key: Any? = Unit, ms: Int = 800): Animatable<Float, *> { val move = LocalMotion.current; val a = remember(key) { Animatable(if (move) 0f else 1f) }; LaunchedEffect(a) { a.animateTo(1f, tween(ms, easing = Glide)) }; return a }

/** A figure that runs to its value from where it was. */
@Composable
internal fun Figure(value: Double, size: TextUnit, modifier: Modifier = Modifier, color: Color = palette.ink, write: (Double) -> String) {
    val move = LocalMotion.current; val real = value.isFinite(); val shown = remember { Animatable(if (real) (if (move) value * .84 else value).toFloat() else 0f) }
    LaunchedEffect(value) { if (real) { if (move) shown.animateTo(value.toFloat(), tween(520, easing = Glide)) else shown.snapTo(value.toFloat()) } }
    Label(write(if (!real) value else if (shown.isRunning) shown.value.toDouble() else value), size, modifier, weight = 600, height = size, color = color)
}

/** The head of a screen: its figure and one line about it. */
@Composable
internal fun Head(say: String, won: Boolean = false, modifier: Modifier = Modifier, figure: @Composable () -> Unit) =
    Column(modifier.fillMaxWidth().padding(horizontal = Grid.margin), Arrangement.spacedBy(8.dp)) { figure(); Label(say, 17.sp, weight = 600, color = if (won) palette.accent else palette.muted) }

internal fun DrawScope.words(m: TextMeasurer, text: String, at: Offset, color: Color, size: TextUnit = 13.sp, side: Float = .5f, weight: Int = 500) {
    val l = m.measure(text, TextStyle(color, size, FontWeight(weight), fontFamily = Inter, fontFeatureSettings = "tnum"), softWrap = false, maxLines = 1)
    drawText(l, topLeft = Offset((at.x - l.size.width * side).coerceIn(0f, (this.size.width - l.size.width).coerceAtLeast(0f)), at.y - l.size.height / 2f))
}
internal fun DrawScope.bar(color: Color, x: Float, y: Float, w: Float, h: Float) { if (h > 0f) drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(minOf(6.dp.toPx(), w / 2.4f, h / 2))) }

/** Shares of all, so that spreads of different sizes can be compared. */
internal fun shares(bins: List<Stats.Bin>): FloatArray { val all = bins.sumOf { it.count }.coerceAtLeast(1); return FloatArray(bins.size) { bins[it].count.toFloat() / all } }
internal val List<Stats.Bin>.step get() = if (size > 1) this[1].from - this[0].from else 1.0
internal val List<Stats.Bin>.end get() = last().from + step

/** Bars standing on [base], the tallest of [peak] reaching [top]; [tone] colours each. */
internal fun DrawScope.spread(rise: Rising, count: Int, peak: Float, top: Float, base: Float, tone: (Int) -> Color) {
    val w = size.width / count; for (i in 0 until count) { val h = maxOf(rise.at(i) / peak * (base - top), 2.dp.toPx()); bar(tone(i), i * w + w * .09f, base - h, w * .82f, h) }
}
/** The seconds under a spread: as many as fit. */
internal fun DrawScope.scale(m: TextMeasurer, bins: List<Stats.Bin>, y: Float, color: Color) {
    val w = size.width / bins.size; val every = ceil(40.dp.toPx() / w).toInt().coerceAtLeast(1)
    for (i in bins.indices step every) words(m, com.elakse.cube.core.Titles.label(bins[i].from), Offset(i * w, y), color, side = if (i == 0) 0f else .5f)
}

/** Each stretch of a session, up when it is faster than the session's mean and down when slower. */
internal fun heights(form: Insight.Form) = FloatArray(form.stretches.size) { form.stretches[it]?.toFloat() ?: 0f }
internal fun DrawScope.stretches(form: Insight.Form, rise: Rising, p: Palette, height: Float = size.height) {
    val most = form.stretches.maxOf { abs(it ?: 0.0) }.toFloat().coerceAtLeast(.01f); val w = size.width / form.stretches.size; val mid = height / 2
    form.stretches.forEachIndexed { i, v -> if (v != null) { val h = abs(rise.at(i)) / most * (mid - 1); bar(if (i == form.best) p.accent else if (v < 0) p.heat[2] else p.faint, i * w + w * .08f, if (v < 0) mid - h else mid, w * .84f, h) } }
}

/** The rolling average, drawn as far as [along]. Lower is faster and stays lower. */
internal class Course(line: Figures.Line, size: Size, top: Float, bottom: Float) {
    private val low = line.value.min(); private val high = line.value.max(); private val w = size.width; private val a = top; private val b = size.height - bottom
    fun x(at: Float) = at * w
    fun y(v: Double) = (b - (v - low) / (high - low).coerceAtLeast(1e-6) * (b - a)).toFloat()
    val path = Path().apply { for (i in line.at.indices) if (i == 0) moveTo(x(line.at[0]), y(line.value[0])) else lineTo(x(line.at[i]), y(line.value[i])) }
}
internal fun DrawScope.course(c: Course, line: Figures.Line, along: Float, color: Color, floor: Float? = null) {
    val drawn = if (along >= 1f) c.path else Path().also { PathMeasure().apply { setPath(c.path, false) }.run { getSegment(0f, length * along, it) } }
    if (floor != null) drawPath(Path().apply { addPath(c.path); lineTo(c.x(line.at.last()), floor); lineTo(c.x(line.at.first()), floor); close() }, Brush.verticalGradient(listOf(color.copy(alpha = .30f * along), color.copy(alpha = 0f)), endY = floor))
    drawPath(drawn, color, style = Stroke(2.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}
internal fun many(n: Int, one: String, more: String = "${one}s") = "${Fmt.count(n)} ${if (n == 1) one else more}"
