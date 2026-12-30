package com.elakse.cube.timer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.core.Stats
import com.elakse.cube.core.Times
import com.elakse.cube.data.History
import com.elakse.cube.design.Label
import com.elakse.cube.design.Swap
import com.elakse.cube.design.palette

/** How the library is going, in four figures straight on the page. They are only read: a touch on them starts the timer. */
@Composable
fun Averages(history: History?, modifier: Modifier = Modifier) = Row(modifier.fillMaxWidth()) {
    val profile = history?.profile; val values = history?.values ?: DoubleArray(0)
    Figure("best", profile?.best?.takeIf { it.isFinite() }, palette.accent); Figure("mean", profile?.takeIf { it.valid > 0 }?.let { it.sum / it.valid })
    Figure("ao5", Stats.average(values, 5)); Figure("ao12", Stats.average(values, 12))
}

@Composable
private fun RowScope.Figure(name: String, value: Double?, color: Color = palette.ink) = Column(Modifier.weight(1f), Arrangement.spacedBy(1.dp), Alignment.CenterHorizontally) {
    Swap(value, at = Alignment.Center) { Label(Times.format(it), 17.sp, weight = 600, color = if (it == null) palette.faint else color, tight = true) }; Label(name, 12.sp, color = palette.muted)
}
