package com.elakse.cube.settings

import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.core.Csv
import com.elakse.cube.core.Cube
import com.elakse.cube.core.Puzzle
import com.elakse.cube.cube.Cross
import com.elakse.cube.cube.CubePicture
import com.elakse.cube.cube.Orbit
import com.elakse.cube.cube.Pose
import com.elakse.cube.data.Model
import com.elakse.cube.data.Settings
import com.elakse.cube.data.Sync
import com.elakse.cube.data.TimerStyle
import com.elakse.cube.design.Fmt
import com.elakse.cube.design.Glyph
import com.elakse.cube.design.Grid
import com.elakse.cube.design.Icon
import com.elakse.cube.design.Label
import com.elakse.cube.design.Segments
import com.elakse.cube.design.Sheet
import com.elakse.cube.design.SheetRow
import com.elakse.cube.design.Toggle
import com.elakse.cube.design.TopRow
import com.elakse.cube.design.Unfold
import com.elakse.cube.design.palette
import com.elakse.cube.design.press
import com.elakse.cube.core.LibraryFile
import com.elakse.cube.feel.Cue
import com.elakse.cube.look.SAMPLE
import com.elakse.cube.timer.look
import com.elakse.cube.ui.LocalApp
import com.elakse.cube.ui.LocalState
import com.elakse.cube.ui.Page
import com.elakse.cube.ui.settings
import com.elakse.cube.ui.workspace
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A switch in Settings. To add one: a field in [Settings] and a line here. */
private class Switch(val glyph: Glyph, val label: String, val on: (Settings) -> Boolean, val set: (Settings, Boolean) -> Settings)
private val SWITCHES = listOf(
    Switch(Glyph.Clock, "Inspection", { it.inspection }) { s, v -> s.copy(inspection = v) },
    Switch(Glyph.Sound, "Voice", { it.voice }) { s, v -> s.copy(voice = v, inspection = s.inspection || v) },
    Switch(Glyph.Tap, "Tap to start", { it.tapToStart }) { s, v -> s.copy(tapToStart = v) },
    Switch(Glyph.Dots, "Hide time", { it.hideTime }) { s, v -> s.copy(hideTime = v) },
    Switch(Glyph.Keypad, "Manual input", { it.manual }) { s, v -> s.copy(manual = v) },
    Switch(Glyph.Loop, "Scramble animation", { it.scrambleAnimation }) { s, v -> s.copy(scrambleAnimation = v) },
    Switch(Glyph.Net, "Flat net", { it.net }) { s, v -> s.copy(net = v) },
)

@Composable
fun SettingsPage() {
    val app = LocalApp.current; val state = LocalState.current; val s = settings(); val p = palette; val context = LocalContext.current; val scope = rememberCoroutineScope(); val space = workspace()
    var backup by remember { mutableStateOf(false) }; var sync by remember { mutableStateOf(false) }; var busy by remember { mutableStateOf(false) }
    fun tell(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    fun work(block: suspend () -> String) { busy = true; scope.launch { tell(runCatching { block() }.getOrElse { "That file could not be read" }); busy = false } }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) work {
            val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }.orEmpty()
            val added = withContext(Dispatchers.IO) { LibraryFile.open(context.contentResolver.openInputStream(uri)!!).use { input -> if (name.endsWith(".csv", true)) app.store.importCsv(input.readText(), name.dropLast(4).ifBlank { "Imported" }, Puzzle.Three) else app.store.importLibrary(input) } }
            "+${Fmt.count(added)}"
        }
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri: Uri? -> if (uri != null) work { withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri, "wt")!!.use(app.store::export) }; "Saved" } }
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri: Uri? -> val h = space.active; if (uri != null && h != null) work { withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri, "wt")!!.bufferedWriter().use { it.write(Csv.write(h.solves)) } }; "Saved" } }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        TopRow("", state::back)
        Fan(s) { state.open(Page.Appearance) }
        val scroll = rememberScrollState(); val under by animateFloatAsState(if (scroll.canScrollBackward) 1f else 0f, label = "under")
        // Only the list moves; it fades out under the cubes, which stay.
        Column(Modifier.weight(1f).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent { drawContent(); drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = 1f - under), 1f to Color.Black, endY = 28.dp.toPx()), blendMode = BlendMode.DstIn) }.verticalScroll(scroll).padding(top = 10.dp)) {
            for (w in SWITCHES) SwitchRow(w.glyph, w.label, w.on(s)) { v -> app.prefs.update { w.set(it, v) } }
            SwitchRow(Glyph.Spark, "Effects", s.effects) { v -> app.prefs.update { it.copy(effects = v) } }
            Unfold(s.effects) { TimerStyles(s.timerStyle, Modifier.fillMaxWidth().padding(horizontal = Grid.margin).padding(top = 6.dp, bottom = 12.dp)) { v -> app.prefs.update { it.copy(timerStyle = v) } } }
            SwitchRow(Glyph.Buzz, "Haptics", s.feel.on, { state.open(Page.Haptics) }) { v -> app.prefs.update { it.copy(feel = it.feel.copy(on = v)) }; if (v) state.open(Page.Haptics) }
            SwitchRow(Glyph.Video, "Video", s.video, { state.open(Page.VideoSetup) }) { v -> app.prefs.update { it.copy(video = v) }; if (v) state.open(Page.VideoSetup) }
            Row(Modifier.fillMaxWidth().height(50.dp).press("Debug") { state.open(Page.Debug) }.padding(horizontal = Grid.margin), Arrangement.spacedBy(18.dp), Alignment.CenterVertically) { Icon(Glyph.Flask, size = 23.dp, color = p.muted); Label("Debug", 17.sp, Modifier.weight(1f)); Icon(Glyph.Next, size = 20.dp, color = p.muted) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 10.dp, bottom = 14.dp)) {
            val status by app.sync.status.collectAsState()
            Action(Glyph.Import, "Import", if (busy) p.faint else p.accent) { if (!busy) open.launch(arrayOf("application/json", "text/*", "application/octet-stream")) }
            Action(Glyph.Export, "Backup", p.accent) { backup = true }
            Action(Glyph.Sync, "Sync", when (status) { Sync.Status.Off, Sync.Status.Away -> p.muted; Sync.Status.Refused -> p.danger; else -> p.accent }) { if (app.cloud.available) state.open(Page.Account) else sync = true }
        }
    }
    Sheet(backup, { backup = false }) {
        SheetRow("Everything", { backup = false; save.launch("QBo backup ${LocalDate.now()}.qbo") }, glyph = Glyph.Layers)
        SheetRow("${space.active?.name.orEmpty()} times", { backup = false; csv.launch("${space.active?.name}.csv") }, glyph = Glyph.List)
    }
    SyncSheet(sync) { sync = false }
}

/** How the timer moves: rings, a mark for each second or a thread. */
@Composable
internal fun TimerStyles(style: TimerStyle, modifier: Modifier = Modifier, onChoose: (TimerStyle) -> Unit) = Segments(TimerStyle.entries, style, onChoose, modifier, { "${it.name} timer" }) { it, color -> Icon(it.look.glyph, size = 24.dp, color = color, weight = 1.6f) }

@Composable
internal fun SwitchRow(glyph: Glyph, label: String, on: Boolean, onOpen: (() -> Unit)? = null, onChange: (Boolean) -> Unit) =
    Row(Modifier.fillMaxWidth().height(50.dp).semantics { role = Role.Switch; toggleableState = if (on) ToggleableState.On else ToggleableState.Off }.press(cue = if (on && onOpen != null) Cue.Tap else Cue.Release) { onOpen?.takeIf { on }?.invoke() ?: onChange(!on) }.padding(horizontal = Grid.margin), Arrangement.spacedBy(18.dp), Alignment.CenterVertically) {
        Icon(glyph, size = 23.dp, color = if (on) palette.accent else palette.muted); Label(label, 17.sp, Modifier.weight(1f)); Toggle(on, if (onOpen != null) Modifier.press("$label switch", cue = Cue.Release) { onChange(!on) } else Modifier)
    }

@Composable
private fun androidx.compose.foundation.layout.RowScope.Action(glyph: Glyph, label: String, color: Color, onClick: () -> Unit) =
    Column(Modifier.weight(1f).press(label, onClick = onClick).padding(vertical = 10.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) { Icon(glyph, size = 25.dp, color = color); Label(label, 13.sp, color = palette.muted) }

/** The chosen cube with its neighbours behind it: the way into Appearance. */
@Composable
private fun Fan(s: Settings, onOpen: () -> Unit) {
    val pose = remember(s.cube.cross) { Pose.of(Cube().apply("$SAMPLE ${Cross.turns[s.cube.cross].orEmpty()}")) }; val all = Model.entries
    Box(Modifier.fillMaxWidth().height(172.dp).press("Appearance", onClick = onOpen), Alignment.Center) {
        for (side in intArrayOf(-1, 1)) CubePicture(pose, s.cube.copy(model = all[(s.cube.model.ordinal + side + all.size) % all.size]), remember { Orbit() }, Modifier.offset(x = (side * 104).dp, y = 14.dp).height(124.dp).aspectRatio(1.02f).graphicsLayer { alpha = .45f })
        CubePicture(pose, s.cube, remember { Orbit() }, Modifier.fillMaxHeight().aspectRatio(1.02f))
    }
}
