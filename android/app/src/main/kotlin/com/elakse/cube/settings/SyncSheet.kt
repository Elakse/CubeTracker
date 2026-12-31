package com.elakse.cube.settings

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.data.Sync
import com.elakse.cube.design.BarKey
import com.elakse.cube.design.Field
import com.elakse.cube.design.Fmt
import com.elakse.cube.design.Glyph
import com.elakse.cube.design.Icon
import com.elakse.cube.design.IconKey
import com.elakse.cube.design.Label
import com.elakse.cube.design.Sheet
import com.elakse.cube.design.palette
import com.elakse.cube.ui.LocalApp
import com.elakse.cube.ui.settings
import kotlinx.coroutines.launch

/** Links the computer the first time, then shows how the link is doing. */
@Composable
fun SyncSheet(open: Boolean, onClose: () -> Unit) {
    val app = LocalApp.current; val s = settings(); val status by app.sync.status.collectAsState(); val scope = rememberCoroutineScope(); val p = palette
    Sheet(open, onClose) {
        val host = s.computer
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), Arrangement.spacedBy(14.dp)) {
            if (host != null) Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                Icon(Glyph.Sync, size = 34.dp, color = when (status) { Sync.Status.Refused -> p.danger; Sync.Status.Away -> p.muted; else -> p.accent })
                Column(Modifier.weight(1f)) {
                    Label(when (status) { Sync.Status.Working -> "Syncing"; Sync.Status.Done -> "Up to date"; Sync.Status.Refused -> "Link again"; else -> "Computer away" }, 20.sp, weight = 700)
                    Label(if (s.lastSync > 0) Fmt.ago(s.lastSync) else host, 14.sp, color = p.muted)
                }
                IconKey(Glyph.Loop, "Sync now", color = p.accent) { app.sync.now() }; IconKey(Glyph.Close, "Unlink") { app.sync.forget() }
            } else {
                var found by remember { mutableStateOf<String?>(null) }; var looked by remember { mutableStateOf(false) }; var address by remember { mutableStateOf("") }; var code by remember { mutableStateOf("") }; var wrong by remember { mutableStateOf(false) }; var trying by remember { mutableStateOf(false) }
                LaunchedEffect(open) { if (open) { looked = false; found = app.sync.find(); looked = true } }
                val target = found ?: address.trim()
                fun link() { if (code.length != 6 || target.isEmpty() || trying) return; trying = true; scope.launch { wrong = !app.sync.pair(target, code); if (wrong) code = ""; trying = false } }
                if (!looked) Row(Modifier.fillMaxWidth().padding(vertical = 24.dp), Arrangement.Center) {
                    val spin by rememberInfiniteTransition(label = "look").animateFloat(0f, 360f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "spin"); Icon(Glyph.Loop, Modifier.graphicsLayer { rotationZ = spin }, 34.dp, p.accent)
                } else {
                    Label(if (found != null) "Computer found" else "Open Sync CubeTracker.cmd", 20.sp, weight = 700)
                    if (found == null) Field(address, { address = it.take(40); wrong = false }, "192.168.0.10", Modifier.fillMaxWidth(), mono = true)
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                        Field(code, { v -> code = v.filter { it.isDigit() }.take(6); wrong = false }, "Code on the computer", Modifier.weight(1f), focus = found != null, mono = true, onDone = { link() })
                        BarKey(Glyph.Check, "Link", on = code.length == 6 && target.isNotEmpty(), onClick = { link() })
                    }
                    if (wrong) Label("No link. Check the code and the network.", 15.sp, weight = 600, color = p.danger)
                }
            }
        }
    }
}
