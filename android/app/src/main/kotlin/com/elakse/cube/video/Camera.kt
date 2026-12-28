package com.elakse.cube.video

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import android.util.Range
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.elakse.cube.data.Settings
import com.elakse.cube.design.Glyph
import com.elakse.cube.design.Icon
import com.elakse.cube.design.palette
import com.elakse.cube.ui.settings
import java.io.File

/**
 * Films each attempt. It starts with the attempt and what happens to the file is decided
 * afterwards: kept under the solve's id, or thrown away.
 */
@Stable
class Camera(private val context: Context, val owner: LifecycleOwner, private val files: VideoFiles) {
    private class Take(val file: File) { var id: String? = null; var drop = false; var closed = false }

    private var provider: ProcessCameraProvider? = null
    private var capture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private var take: Take? = null
    private var bound: String? = null
    private val main = ContextCompat.getMainExecutor(context)
    private val preview = Preview.Builder().build()
    var live by mutableStateOf(false); private set

    val allowed get() = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    fun show(view: PreviewView) { preview.surfaceProvider = view.surfaceProvider }

    /** Opens the camera with the chosen settings. Does nothing if it is already open with them. */
    fun open(settings: Settings) {
        val key = "${settings.videoFront}${settings.videoHeight}${settings.videoFps}"
        if (!allowed || bound == key || recording != null) return
        bound = key
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            if (bound != key) return@addListener
            try {
                val cameras = future.get().also { provider = it }
                cameras.unbindAll()
                val size = when { settings.videoHeight >= 1080 -> Quality.FHD; settings.videoHeight >= 720 -> Quality.HD; else -> Quality.SD }
                val video = VideoCapture.Builder(Recorder.Builder().setQualitySelector(QualitySelector.from(size, FallbackStrategy.lowerQualityOrHigherThan(size))).build())
                    .setTargetFrameRate(Range(settings.videoFps, settings.videoFps)).build()
                val side = if (settings.videoFront && cameras.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                try { cameras.bindToLifecycle(owner, side, preview, video) }
                catch (e: IllegalArgumentException) {   // this camera cannot film at that rate
                    val plain = VideoCapture.withOutput(Recorder.Builder().setQualitySelector(QualitySelector.from(size, FallbackStrategy.lowerQualityOrHigherThan(size))).build())
                    cameras.unbindAll(); cameras.bindToLifecycle(owner, side, preview, plain); capture = plain; live = true
                    return@addListener
                }
                capture = video; live = true
            } catch (e: Exception) { Log.e("CubeTracker", "The camera did not open", e); bound = null; live = false }
        }, main)
    }
    fun close() { if (recording != null) discard(); bound = null; live = false; capture = null; provider?.unbindAll() }

    @SuppressLint("MissingPermission")
    fun record() {
        val output = capture?.output ?: return
        discard()
        val now = Take(files.take()); take = now
        recording = output.prepareRecording(context, FileOutputOptions.Builder(now.file).build()).start(main) { event ->
            if (event is VideoRecordEvent.Finalize) { now.closed = true; if (event.hasError() && event.recordingStats.numBytesRecorded == 0L) now.drop = true; settle(now) }
        }
    }
    /** Stops filming and waits to be told what to do with the file. */
    fun hold() { recording?.stop(); recording = null }
    fun keep(id: String) { hold(); take?.let { it.id = id; settle(it) }; take = null }
    fun discard() { hold(); take?.let { it.drop = true; settle(it) }; take = null }
    private fun settle(t: Take) { if (!t.closed) return; val id = t.id; if (t.drop) t.file.delete() else if (id != null && t.file.exists()) files.keep(t.file, id) }
}

val LocalCamera = androidx.compose.runtime.staticCompositionLocalOf<Camera> { error("No camera") }

/** What the camera sees. Asks for permission the first time. */
@Composable
fun CameraEye(camera: Camera, modifier: Modifier = Modifier, shape: Shape = CircleShape) {
    val settings = settings()
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) camera.open(settings) }
    LaunchedEffect(settings.videoFront, settings.videoHeight, settings.videoFps) { if (camera.allowed) camera.open(settings) else ask.launch(Manifest.permission.CAMERA) }
    DisposableEffect(camera) { onDispose { camera.close() } }
    Box(modifier.clip(shape).background(palette.raise), Alignment.Center) {
        if (camera.allowed) AndroidView({ PreviewView(it).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE; scaleType = PreviewView.ScaleType.FILL_CENTER; camera.show(this) } }, Modifier.fillMaxSize())
        else Icon(Glyph.Video, size = 22.dp, color = palette.muted)
    }
}
