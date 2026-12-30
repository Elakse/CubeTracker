package com.elakse.cube.solves

import com.elakse.cube.design.Swap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.elakse.cube.core.Penalty
import com.elakse.cube.core.Times
import com.elakse.cube.cube.Drive
import com.elakse.cube.cube.Fill
import com.elakse.cube.cube.MoveGrid
import com.elakse.cube.cube.MoveReel
import com.elakse.cube.cube.Orbit
import com.elakse.cube.cube.PlayKey
import com.elakse.cube.cube.PlayerCube
import com.elakse.cube.cube.PlayerSlider
import com.elakse.cube.cube.orbit
import com.elakse.cube.cube.rememberReplay
import com.elakse.cube.cube.rememberScramble
import com.elakse.cube.data.with
import com.elakse.cube.design.Fmt
import com.elakse.cube.design.Glyph
import com.elakse.cube.design.Grid
import com.elakse.cube.design.IconKey
import com.elakse.cube.design.PenaltyKeys
import com.elakse.cube.design.TopRow
import com.elakse.cube.design.palette
import com.elakse.cube.timer.BigTime
import com.elakse.cube.feel.Cue
import com.elakse.cube.feel.LocalFeel
import com.elakse.cube.ui.LocalApp
import com.elakse.cube.ui.LocalState
import com.elakse.cube.ui.settings
import com.elakse.cube.ui.workspace
import com.elakse.cube.video.VideoPlayer
import kotlinx.coroutines.launch

/** One solve: its time, its scramble played on the cube, its recording and its note. */
@Composable
fun SolvePage(category: String, id: String) {
    val app = LocalApp.current; val state = LocalState.current; val settings = settings(); val p = palette
    val history = workspace().histories.firstOrNull { it.id == category }
    val at = history?.indexOf(id) ?: -1
    if (history == null || at < 0) { LaunchedEffect(Unit) { state.back() }; return }
    val solve = history.solves[at]; val video = id in app.videos.ids.collectAsState().value
    val clipboard = LocalClipboard.current; val scope = rememberCoroutineScope(); val context = LocalContext.current
    var note by remember(id) { mutableStateOf(false) }; var watching by remember(id) { mutableStateOf(false) }
    val time = Times.format(solve.value) + if (solve.penalty == Penalty.Plus2) "+" else ""; val name = listOfNotNull("QBo", time.replace(':', 'm'), solve.date?.let { Fmt.day(it).toString() }).joinToString(" ")
    var sending by remember(id) { mutableStateOf(false) }; val feel = LocalFeel.current; var removing by remember(id) { mutableStateOf(false) }
    val replay = solve.replay
    val player = if (replay != null) rememberReplay(solve.scramble, replay) else rememberScramble(solve.scramble, settings.cube.cross, history.puzzle.size); val orbit = remember { Orbit() }
    LaunchedEffect(player) { if (replay == null) player.seek(player.moves.size) }
    Drive(player) { 3.2f }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        TopRow(listOfNotNull(solve.date?.let { "${Fmt.date(it)}  ${Fmt.hour(it)}" }, "#${Fmt.count(at + 1)}").joinToString("  ·  "), state::back, Glyph.Down, quiet = true) {
            Swap(watching) { if (it) IconKey(Glyph.Share, "Share video", color = if (sending) p.faint else p.muted) { if (!sending) { sending = true; scope.launch { app.videos.share(id, name, time)?.let(context::startActivity) ?: feel.play(Cue.Mistake); sending = false } } }
            else if (solve.scramble.isNotEmpty()) IconKey(Glyph.Copy, "Copy scramble") { scope.launch { clipboard.setClipEntry(ClipEntry(android.content.ClipData.newPlainText("Scramble", solve.scramble))) } } }
        }
        Box(Modifier.fillMaxWidth().height(112.dp), Alignment.Center) { BigTime(Times.format(solve.value) + if (solve.penalty == Penalty.Plus2) "+" else "", if (solve.value == history.profile.best) p.accent else if (solve.penalty == Penalty.Dnf) p.muted else p.ink, 96) }
        Swap(watching && video, Modifier.weight(1f)) { filmed ->
            if (filmed) VideoPlayer(app.videos.file(id), Modifier.fillMaxSize().padding(horizontal = 12.dp)) { app.videos.export(id, name, time) }
            else Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) { PlayerCube(player, settings.cube, orbit, Modifier.heightIn(max = Fill.watched).fillMaxHeight().aspectRatio(1f, matchHeightConstraintsFirst = true).orbit(orbit)) }
                if (player.moves.isNotEmpty()) {
                    if (replay != null) MoveReel(player, Modifier.padding(horizontal = 20.dp)) else MoveGrid(player, Modifier.padding(horizontal = 20.dp))
                    PlayerSlider(player, Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
                    PlayKey(player, Modifier.align(Alignment.CenterHorizontally))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 18.dp, bottom = 14.dp), Arrangement.spacedBy(2.dp), Alignment.CenterVertically) {
            PenaltyKeys(solve.penalty) { app.store.replace(category, solve.with(it)) }
            if (video) IconKey(Glyph.Video, "Video", color = if (watching) p.accent else p.muted, box = Grid.bar) { watching = !watching }
            IconKey(Glyph.Note, "Note", color = if (solve.note.isNotBlank()) p.accent else p.muted, box = Grid.bar) { note = true }
            IconKey(Glyph.Trash, "Delete", box = Grid.bar) { removing = true }
        }
    }
    NoteSheet(solve.takeIf { note }, { note = false }) { app.store.replace(category, it) }
    RemoveSheet(listOf(solve).takeIf { removing }, { removing = false }) { state.undo.action = app.store.remove(category, listOf(solve)); state.back() }
}
