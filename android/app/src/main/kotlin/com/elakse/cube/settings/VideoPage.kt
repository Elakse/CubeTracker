package com.elakse.cube.settings

import com.elakse.cube.design.Swap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.design.BarKey
import com.elakse.cube.design.Fmt
import com.elakse.cube.design.Glyph
import com.elakse.cube.design.IconKey
import com.elakse.cube.design.Label
import com.elakse.cube.design.TextSegments
import com.elakse.cube.design.TopRow
import com.elakse.cube.design.palette
import com.elakse.cube.ui.LocalApp
import com.elakse.cube.ui.LocalState
import com.elakse.cube.ui.settings
import com.elakse.cube.video.CameraEye
import com.elakse.cube.video.LocalCamera

private val HEIGHTS = listOf(480, 720, 1080)
private val RATES = listOf(24, 30, 60)
private val LIMITS = listOf(0, 10, 15, 20, 30, 60, 120)

/** Frame the shot and choose how solves are filmed. */
@Composable
fun VideoPage() {
    val app = LocalApp.current; val state = LocalState.current; val s = settings(); val p = palette; val ids by app.videos.ids.collectAsState()
    val size = remember(ids) { app.videos.size() }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        TopRow(if (ids.isEmpty()) "" else "${Fmt.count(ids.size)}  ·  ${Fmt.size(size)}", state::back) { IconKey(Glyph.Flip, "Switch camera") { app.prefs.update { it.copy(videoFront = !it.videoFront) } } }
        CameraEye(LocalCamera.current, Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), RoundedCornerShape(32.dp))
        Column(Modifier.padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 18.dp), Arrangement.spacedBy(10.dp)) {
            TextSegments(HEIGHTS.map { "${it}p" }, HEIGHTS.indexOf(s.videoHeight), { i -> app.prefs.update { it.copy(videoHeight = HEIGHTS[i]) } }, Modifier.fillMaxWidth())
            TextSegments(RATES.map { "$it fps" }, RATES.indexOf(s.videoFps), { i -> app.prefs.update { it.copy(videoFps = RATES[i]) } }, Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BarKey(Glyph.Clock, "Film the inspection", on = s.videoInspection) { app.prefs.update { it.copy(videoInspection = !it.videoInspection) } }
                Box(Modifier.weight(1f))
                fun step(by: Int) = app.prefs.update { it.copy(videoMax = LIMITS[(LIMITS.indexOf(it.videoMax).coerceAtLeast(0) + by).coerceIn(0, LIMITS.lastIndex)]) }
                IconKey(Glyph.Minus, "Shorter") { step(-1) }; Box(Modifier.width(86.dp).height(48.dp), Alignment.Center) { Swap(s.videoMax, at = Alignment.Center) { Label(if (it == 0) "All" else "≤ $it s", 19.sp, weight = 600, color = if (it == 0) p.muted else p.ink) } }; IconKey(Glyph.Plus, "Longer") { step(1) }
            }
        }
    }
}
