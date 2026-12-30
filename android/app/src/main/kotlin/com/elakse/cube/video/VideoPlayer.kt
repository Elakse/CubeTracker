package com.elakse.cube.video

import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.elakse.cube.design.Glyph
import com.elakse.cube.design.Grid
import com.elakse.cube.design.Icon
import com.elakse.cube.design.IconKey
import com.elakse.cube.design.Label
import com.elakse.cube.design.Slider
import com.elakse.cube.design.palette
import com.elakse.cube.design.press
import com.elakse.cube.feel.Cue
import com.elakse.cube.feel.LocalFeel
import java.io.File
import kotlinx.coroutines.launch

/** Plays one recording: tap to pause, drag to look for a moment, slow it down and, with [onExport], take it out of the app. */
@Composable
fun VideoPlayer(file: File, modifier: Modifier = Modifier, onExport: (suspend () -> Boolean)? = null) {
    val player = remember(file) { MediaPlayer() }
    var ready by remember(file) { mutableStateOf(false) }
    var playing by remember(file) { mutableStateOf(false) }
    var at by remember(file) { mutableFloatStateOf(0f) }
    var speed by remember { mutableFloatStateOf(1f) }
    var ratio by remember(file) { mutableFloatStateOf(9f / 16f) }
    fun play(on: Boolean) { if (!ready) return; if (on) { player.playbackParams = player.playbackParams.setSpeed(speed); player.start() } else player.pause(); playing = on }
    DisposableEffect(file) {
        runCatching {
            player.setDataSource(file.path); player.isLooping = true
            player.setOnVideoSizeChangedListener { _, w, h -> if (w > 0 && h > 0) ratio = w.toFloat() / h }
            player.setOnPreparedListener { ready = true; play(true) }
            player.prepareAsync()
        }
        onDispose { player.release() }
    }
    LaunchedEffect(playing) { while (playing) withFrameMillis { runCatching { at = player.currentPosition.toFloat() / player.duration.coerceAtLeast(1) } } }
    Column(modifier, Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
            AndroidView({ context ->
                TextureView(context).apply {
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) { runCatching { player.setSurface(Surface(st)) } }
                        override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) = Unit
                        override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                        override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean { runCatching { player.setSurface(null) }; return true }
                    }
                }
            }, Modifier.aspectRatio(ratio, matchHeightConstraintsFirst = ratio < 1f).clip(RoundedCornerShape(24.dp)).press(if (playing) "Pause" else "Play") { play(!playing) }.fillMaxSize())
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconKey(if (playing) Glyph.Pause else Glyph.Play, if (playing) "Pause" else "Play", color = palette.accent) { play(!playing) }
            Slider(at, { at = it; if (ready) player.seekTo((it * player.duration).toLong(), MediaPlayer.SEEK_CLOSEST) }, "Position", Modifier.weight(1f))
            Box(Modifier.press("Speed") { speed = when (speed) { 1f -> .5f; .5f -> .25f; else -> 1f }; if (playing) play(true) }.padding(14.dp)) { Label(if (speed == 1f) "1×" else if (speed == .5f) "½×" else "¼×", 17.sp, weight = 600, color = palette.muted) }
            if (onExport != null) ExportKey(file, onExport)
        }
    }
}

private enum class Exporting { Ready, Working, Done, Failed }

/** Saves the recording to the phone's gallery; its icon says how that went. */
@Composable
private fun ExportKey(file: File, onExport: suspend () -> Boolean) {
    var how by remember(file) { mutableStateOf(Exporting.Ready) }; val scope = rememberCoroutineScope(); val feel = LocalFeel.current; val p = palette
    Box(Modifier.size(Grid.key).press("Export video", how != Exporting.Working && how != Exporting.Done) { how = Exporting.Working; scope.launch { val ok = onExport(); how = if (ok) Exporting.Done else Exporting.Failed; feel.play(if (ok) Cue.Success else Cue.Mistake) } }, Alignment.Center) {
        Crossfade(how, label = "export") { now ->
            Icon(when (now) { Exporting.Done -> Glyph.Check; Exporting.Failed -> Glyph.Close; else -> Glyph.Export }, color = when (now) { Exporting.Done -> p.accent; Exporting.Working -> p.faint; Exporting.Failed -> p.danger; else -> p.muted })
        }
    }
}
