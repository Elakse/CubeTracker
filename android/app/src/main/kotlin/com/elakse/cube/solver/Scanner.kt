package com.elakse.cube.solver

import android.content.Context
import android.hardware.camera2.CaptureRequest
import android.util.Log
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.util.concurrent.Executors

/** One look at the nine squares: the colour of each and how even it is, small for a plain sticker. */
class Glance(val colours: IntArray, val rough: IntArray)

/**
 * The back camera reading a grid of nine squares in the middle of a square picture. It only reports colours;
 * what they mean is for [com.elakse.cube.core.Reading]. Nothing is recorded or kept.
 */
@Stable
class Scanner(private val context: Context, private val owner: LifecycleOwner) {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = ContextCompat.getMainExecutor(context)
    private val shape = ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy(AspectRatio.RATIO_4_3, AspectRatioStrategy.FALLBACK_RULE_AUTO)).build()
    private val preview = Preview.Builder().setResolutionSelector(shape).build()
    private val reader = ImageAnalysis.Builder().setResolutionSelector(shape).setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888).setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
    private var provider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var closed = false

    /** What it sees now, about thirty times a second. */
    var glance by mutableStateOf<Glance?>(null); private set
    var torch by mutableStateOf(false); private set
    /** Set when there is no camera to use. */
    var missing by mutableStateOf(false); private set

    fun show(view: PreviewView) { preview.surfaceProvider = view.surfaceProvider }

    fun open() {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            if (closed) return@addListener
            try {
                val cameras = future.get().also { provider = it }
                cameras.unbindAll()
                reader.setAnalyzer(worker) { image -> val seen = image.use(::read); main.execute { if (!closed) glance = seen } }
                camera = cameras.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, reader)
            } catch (e: Exception) { Log.e("CubeTracker", "The scanner did not open", e); missing = true }
        }, main)
    }
    fun close() { closed = true; reader.clearAnalyzer(); provider?.unbind(preview, reader); worker.shutdown() }

    fun light(on: Boolean) { torch = on; camera?.cameraControl?.enableTorch(on) }

    /** Keeps the camera's idea of white from the first side on, so that a colour is the same in every photograph. */
    @androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
    fun settle(on: Boolean) {
        val control = camera?.cameraControl ?: return
        runCatching { Camera2CameraControl.from(control).setCaptureRequestOptions(CaptureRequestOptions.Builder().setCaptureRequestOption(CaptureRequest.CONTROL_AWB_LOCK, on).build()) }
    }

    private fun read(image: ImageProxy): Glance {
        val plane = image.planes[0]; val bytes = plane.buffer; val row = plane.rowStride; val step = plane.pixelStride
        val cell = minOf(image.width, image.height) * GRID / 3f; val turn = image.imageInfo.rotationDegrees
        val colours = IntArray(9); val rough = IntArray(9); val r = IntArray(SAMPLES * SAMPLES); val g = IntArray(r.size); val b = IntArray(r.size)
        for (i in 0..8) {
            var n = 0
            for (sy in 0 until SAMPLES) for (sx in 0 until SAMPLES) {
                // From the middle of the cell only, away from the gaps between stickers.
                val u = (i % 3 - 1 + (sx / (SAMPLES - 1f) - .5f) * .5f) * cell; val v = (i / 3 - 1 + (sy / (SAMPLES - 1f) - .5f) * .5f) * cell
                val (dx, dy) = when (turn) { 90 -> v to -u; 180 -> -u to -v; 270 -> -v to u; else -> u to v }
                val at = (image.height / 2 + dy).toInt().coerceIn(0, image.height - 1) * row + (image.width / 2 + dx).toInt().coerceIn(0, image.width - 1) * step
                r[n] = bytes[at].toInt() and 255; g[n] = bytes[at + 1].toInt() and 255; b[n] = bytes[at + 2].toInt() and 255; n++
            }
            // The middle value ignores a logo or a glint; what is left between the quarters tells an even patch from an edge.
            r.sort(); g.sort(); b.sort(); val m = n / 2; val q = n / 5
            colours[i] = (r[m] shl 16) or (g[m] shl 8) or b[m]
            rough[i] = maxOf(r[n - 1 - q] - r[q], g[n - 1 - q] - g[q], b[n - 1 - q] - b[q])
        }
        return Glance(colours, rough)
    }

    companion object {
        /** How much of the picture's width the nine squares take. */
        const val GRID = .72f
        private const val SAMPLES = 9
    }
}
