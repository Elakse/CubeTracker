package com.elakse.cube.stats

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.core.Stats
import com.elakse.cube.core.Titles
import com.elakse.cube.design.Fmt
import com.elakse.cube.design.Label
import com.elakse.cube.design.palette
import com.elakse.cube.design.press
import java.time.format.TextStyle
import java.util.Locale

private fun path(line: Figures.Line, w: Float, y: (Double) -> Float) = Path().apply { for (i in line.at.indices) if (i == 0) moveTo(line.at[0] * w, y(line.value[0])) else lineTo(line.at[i] * w, y(line.value[i])) }

/** Every solve as a dot and an average over them. Slide a finger across to read any moment. */
@Composable
fun TrendChart(figures: Figures, window: Int, cursor: Int?, onCursor: (Int?) -> Unit, modifier: Modifier = Modifier) {
    val p = palette; val line = figures.lines.getValue(window); val dots = figures.dots
    Canvas(modifier.pointerInput(line) {
        if (line.at.isEmpty()) return@pointerInput
        fun near(x: Float): Int { val at = x / size.width; return line.at.indices.minBy { kotlin.math.abs(line.at[it] - at) } }
        detectHorizontalDragGestures({ onCursor(near(it.x)) }, { onCursor(null) }, { onCursor(null) }) { change, _ -> change.consume(); onCursor(near(change.position.x)) }
    }) {
        fun y(v: Double) = (size.height * (1 - (v - figures.low) / (figures.high - figures.low)).coerceIn(0.0, 1.0)).toFloat()
        drawPoints(dots.at.indices.map { Offset(dots.at[it] * size.width, y(dots.value[it])) }, PointMode.Points, p.dot.copy(alpha = if (figures.values.size > 400) .75f else 1f), (if (figures.values.size > 200) 2.6f else 5f).dp.toPx(), StrokeCap.Round)
        drawPath(path(line, size.width, ::y), p.accent, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        if (cursor != null && cursor in line.at.indices) {
            val c = Offset(line.at[cursor] * size.width, y(line.value[cursor]))
            drawLine(p.ink.copy(alpha = .35f), Offset(c.x, 0f), Offset(c.x, size.height), 1.5.dp.toPx())
            drawCircle(p.bg, 8.dp.toPx(), c); drawCircle(p.accent, 8.dp.toPx(), c, style = Stroke(4.dp.toPx()))
        }
    }
}

@Composable
fun ShareChart(line: DoubleArray, modifier: Modifier = Modifier) {
    val p = palette
    Canvas(modifier) {
        if (line.size < 2) return@Canvas
        val step = maxOf(1, line.size / 300); val at = line.indices.step(step).toList(); val high = (line.max() * 1.12).coerceIn(.08, 1.0)
        fun x(i: Int) = i / (line.size - 1f) * size.width
        fun y(v: Double) = (size.height * (1 - v / high)).toFloat().coerceIn(2f, size.height)
        val top = Path().apply { at.forEachIndexed { k, i -> if (k == 0) moveTo(0f, y(line[i])) else lineTo(x(i), y(line[i])) }; lineTo(size.width, y(line.last())) }
        drawPath(Path().apply { addPath(top); lineTo(size.width, size.height); lineTo(0f, size.height); close() }, p.soft)
        drawPath(top, p.accent, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** How many solves fall in each stretch of time. The tallest bar carries its count; tap any other to read it. */
@Composable
fun Bars(bins: List<Stats.Bin>, best: Double, picked: Int?, onPick: (Int) -> Unit, modifier: Modifier = Modifier) {
    val p = palette; val most = bins.maxOfOrNull { it.count } ?: return; val tallest = bins.indexOfFirst { it.count == most }; val shown = picked?.takeIf { it in bins.indices } ?: tallest
    Column(modifier) {
        Row(Modifier.fillMaxWidth().height(176.dp), Arrangement.spacedBy(4.dp), Alignment.Bottom) {
            bins.forEachIndexed { i, b ->
                val tall by animateFloatAsState(b.count.toFloat() / most, spring(.8f, 200f), label = "bar")
                Column(Modifier.weight(1f).press("${Titles.label(b.from)}: ${b.count}") { onPick(i) }, Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
                    if (i == shown) Label(Fmt.count(b.count), 13.sp, Modifier.wrapContentWidth(unbounded = true), weight = 600)
                    Box(Modifier.fillMaxWidth().height((148 * tall).dp.coerceAtLeast(4.dp)).clip(RoundedCornerShape(9.dp)).background(if (i == shown) p.accent else p.heat[2]))
                }
            }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) { bins.forEachIndexed { i, b -> Box(Modifier.weight(1f).height(26.dp), Alignment.BottomCenter) { if (bins.size < 9 || i % 2 == 0) Label(Titles.label(b.from), 13.sp, Modifier.wrapContentWidth(unbounded = true), color = p.muted) } } }
    }
}

@Composable
fun Weekdays(counts: IntArray, modifier: Modifier = Modifier) {
    val p = palette; val most = counts.max().coerceAtLeast(1)
    Row(modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.Bottom) {
        counts.forEachIndexed { i, c ->
            val k = c.toFloat() / most
            Column(Modifier.weight(1f), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height((8 + 80 * k).dp).clip(RoundedCornerShape(12.dp)).background(if (c == most) p.accent else p.heat[(1 + k * 2.99f).toInt().coerceAtMost(3)]))
                Label("MTWTFSS"[i].toString(), 13.sp, color = p.muted)
            }
        }
    }
}

@Composable
fun Heat(figures: Figures, modifier: Modifier = Modifier) {
    val p = palette; val busy = figures.days.filter { it > 0 }.sorted().let { if (it.isEmpty()) 1 else it[(it.size - 1) * 9 / 10] }
    val today = java.time.LocalDate.now().toEpochDay() - figures.firstDay.toEpochDay()
    Column(modifier, Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
            for (w in 0 until Figures.WEEKS) {
                val day = figures.firstDay.plusWeeks(w.toLong()); val label = day.dayOfMonth <= 7
                Box(Modifier.weight(1f).height(18.dp)) { if (label) Label(day.month.getDisplayName(TextStyle.SHORT, Locale.US), 13.sp, Modifier.wrapContentWidth(Alignment.Start, unbounded = true), color = p.muted) }
            }
        }
        Canvas(Modifier.fillMaxWidth().aspectRatio(Figures.WEEKS / 7f)) {
            val gap = 4.dp.toPx(); val cell = (size.width - gap * (Figures.WEEKS - 1)) / Figures.WEEKS
            for (i in figures.days.indices) if (i <= today) {
                val n = figures.days[i]; val shade = if (n == 0) 0 else (1 + (n.toFloat() / busy * 3.2f).toInt()).coerceAtMost(4)
                drawRoundRect(p.heat[shade], Offset(i / 7 * (cell + gap), i % 7 * (cell + gap)), androidx.compose.ui.geometry.Size(cell, cell), androidx.compose.ui.geometry.CornerRadius(cell * .28f))
            }
        }
    }
}
