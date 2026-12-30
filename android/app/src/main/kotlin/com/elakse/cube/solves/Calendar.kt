package com.elakse.cube.solves

import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedContent
import com.elakse.cube.design.Swap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.data.History
import com.elakse.cube.design.Fmt
import com.elakse.cube.design.Glyph
import com.elakse.cube.design.IconKey
import com.elakse.cube.design.Label
import com.elakse.cube.design.palette
import com.elakse.cube.design.press
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A month at a time, shaded by how much was solved. Tap a day; tap another for everything between. */
@Composable
fun CalendarPicker(history: History, from: LocalDate?, to: LocalDate?, onPick: (LocalDate?, LocalDate?) -> Unit) {
    val counts = remember(history) { HashMap<LocalDate, Int>().also { m -> for (s in history.solves) s.date?.let { m.merge(Fmt.day(it), 1, Int::plus) } } }
    val busy = remember(counts) { counts.values.sorted().let { if (it.isEmpty()) 1 else it[(it.size - 1) * 9 / 10] } }
    var month by remember { mutableStateOf(YearMonth.from(from ?: history.solves.lastOrNull()?.date?.let(Fmt::day) ?: LocalDate.now())) }
    val p = palette
    Column(Modifier.padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            IconKey(Glyph.Back, "Earlier") { month = month.minusMonths(1) }
            Swap(month, at = Alignment.Center) { Label(it.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)), 20.sp, weight = 700, align = TextAlign.Center) }
            IconKey(Glyph.Next, "Later") { month = month.plusMonths(1) }
        }
        Row(Modifier.fillMaxWidth()) { for (d in "MTWTFSS") Box(Modifier.weight(1f).height(30.dp), Alignment.Center) { Label(d.toString(), 13.sp, color = p.muted) } }
        AnimatedContent(month, transitionSpec = { val way = if (targetState > initialState) 1 else -1; (slideInHorizontally(spring(.9f, 420f)) { it / 3 * way } + fadeIn(tween(180))) togetherWith (slideOutHorizontally(spring(1f, 420f)) { -it / 3 * way } + fadeOut(tween(120))) }, label = "month") { month -> Column {
        val lead = month.atDay(1).dayOfWeek.value - 1
        for (week in 0..5) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
            for (i in 0..6) {
                val n = week * 7 + i - lead + 1
                Box(Modifier.weight(1f).aspectRatio(1.08f).padding(vertical = 2.dp), Alignment.Center) {
                    if (n in 1..month.lengthOfMonth()) {
                        val day = month.atDay(n); val c = counts[day] ?: 0; val on = from != null && day >= from && day <= (to ?: from)
                        val shade = if (c == 0) 0 else (1 + (c.toFloat() / busy * 2.6f).toInt()).coerceAtMost(3)
                        Box(Modifier.fillMaxWidth().aspectRatio(1.08f).press(Fmt.date(day), c > 0 || from != null) {
                            if (from == null || from != to) onPick(day, day) else if (day == from) onPick(null, null) else onPick(minOf(day, from), maxOf(day, from))
                        }.clip(RoundedCornerShape(15.dp)).background(if (on) p.solid else if (c > 0) p.heat[shade] else androidx.compose.ui.graphics.Color.Transparent), Alignment.Center) {
                            Label("$n", 16.sp, weight = 600, color = if (on) p.onSolid else if (c > 0) p.ink else p.faint)
                        }
                    }
                }
            }
        }
        } }
    }
}
