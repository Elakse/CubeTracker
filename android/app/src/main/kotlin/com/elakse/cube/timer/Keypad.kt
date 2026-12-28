package com.elakse.cube.timer

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.core.Penalty
import com.elakse.cube.design.Glyph
import com.elakse.cube.design.Icon
import com.elakse.cube.design.Label
import com.elakse.cube.design.palette
import com.elakse.cube.design.press
import com.elakse.cube.ui.LocalApp

/** Digits for typed times, with the penalties beside them. */
@Composable
fun Keypad(model: TimerModel, modifier: Modifier = Modifier) = Column(modifier) {
    val app = LocalApp.current; val p = palette
    for (row in 0..2) Row(Modifier.weight(1f).fillMaxWidth()) {
        for (d in row * 3 + 1..row * 3 + 3) Key("$d", { model.type(d) }) { Label("$d", 32.sp) }
        when (row) {
            0 -> Key("Erase", model::erase) { Icon(Glyph.Erase, size = 28.dp, color = p.muted) }
            else -> {
                val penalty = if (row == 1) Penalty.Plus2 else Penalty.Dnf; val on = model.typedPenalty == penalty
                val back by animateColorAsState(if (on) p.soft else Color.Transparent, label = "key")
                Key(penalty.code, { model.typedPenalty = if (on) Penalty.None else penalty }, back = back) { Label(penalty.code, 20.sp, weight = 600, color = if (on) p.accent else p.muted) }
            }
        }
    }
    Row(Modifier.weight(1f).fillMaxWidth()) {
        Key("New scramble", { app.store.state.value.active?.let { app.scrambles.next(it.puzzle) } }) { Icon(Glyph.Reset, size = 26.dp, color = p.muted) }
        Key("0", { model.type(0) }) { Label("0", 32.sp) }
        val some = model.typed.isNotEmpty() || model.typedPenalty == Penalty.Dnf
        val back by animateColorAsState(if (some) p.solid else p.raise, label = "save")
        Key("Save", model::enter, 2f, back) { Icon(Glyph.Check, size = 28.dp, color = if (some) p.onSolid else p.faint, weight = 2.4f) }
    }
}

@Composable
private fun RowScope.Key(label: String, onClick: () -> Unit, span: Float = 1f, back: Color = Color.Transparent, content: @Composable () -> Unit) =
    Box(Modifier.weight(span).fillMaxHeight().padding(3.dp).press(label, onClick = onClick).clip(RoundedCornerShape(24.dp)).background(back), Alignment.Center) { content() }
