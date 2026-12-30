package com.elakse.cube.cube

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.view.TextureView
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween

/** The one drawing thread and its OpenGL context, shared by every realistic cube in the app. */
internal object CubeEngine {
    private val thread = HandlerThread("cube").apply { start() }
    val handler = Handler(thread.looper)
    private var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var context: EGLContext = EGL14.EGL_NO_CONTEXT
    private var config: EGLConfig? = null
    private var idle: EGLSurface = EGL14.EGL_NO_SURFACE
    private var painter: CubePainter? = null
    /** Set when this phone cannot draw them; screens then use the simple cube. */
    var broken by mutableStateOf(false)

    private fun start(app: Context) {
        if (painter != null) return
        display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        check(EGL14.eglInitialize(display, IntArray(2), 0, IntArray(2), 1)) { "No EGL" }
        fun choose(samples: Int): EGLConfig? {
            val wanted = intArrayOf(EGL14.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR, EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8, EGL14.EGL_DEPTH_SIZE, 24,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT or EGL14.EGL_PBUFFER_BIT, EGL14.EGL_SAMPLE_BUFFERS, if (samples > 0) 1 else 0, EGL14.EGL_SAMPLES, samples, EGL14.EGL_NONE)
            val found = arrayOfNulls<EGLConfig>(1); val count = IntArray(1)
            return if (EGL14.eglChooseConfig(display, wanted, 0, found, 0, 1, count, 0) && count[0] > 0) found[0] else null
        }
        config = checkNotNull(choose(4) ?: choose(2) ?: choose(0)) { "No EGL configuration" }
        context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0)
        check(context != EGL14.EGL_NO_CONTEXT) { "No OpenGL ES 3" }
        idle = EGL14.eglCreatePbufferSurface(display, config, intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0)
        check(EGL14.eglMakeCurrent(display, idle, idle, context)) { "OpenGL did not start" }
        painter = CubePainter(app.assets)
    }
    fun run(app: Context, block: () -> Unit) = handler.post {
        if (!broken) try { start(app); block() } catch (e: Throwable) { Log.e("CubeTracker", "The realistic cube is off", e); broken = true }
    }
    fun surface(texture: SurfaceTexture): EGLSurface = EGL14.eglCreateWindowSurface(display, config, texture, intArrayOf(EGL14.EGL_NONE), 0)
    fun release(surface: EGLSurface) { EGL14.eglMakeCurrent(display, idle, idle, context); EGL14.eglDestroySurface(display, surface) }
    fun paint(surface: EGLSurface, scene: Scene, width: Int, height: Int): Boolean {
        if (!EGL14.eglMakeCurrent(display, surface, surface, context)) return false
        painter!!.draw(scene, width, height)
        return EGL14.eglSwapBuffers(display, surface)
    }
}

/** A see-through view that shows the latest [scene]. Frames asked for while one is being drawn are merged. */
internal class CubeView(context: Context, private val onFirst: () -> Unit) : TextureView(context), TextureView.SurfaceTextureListener {
    @Volatile private var scene: Scene? = null
    private var surface: EGLSurface? = null
    private var texture: SurfaceTexture? = null
    @Volatile private var queued = false
    private var drawn = false
    private var quick = false
    private val app = context.applicationContext

    init { isOpaque = false; surfaceTextureListener = this }

    fun show(next: Scene) {
        // The screen drops to a slower rate a few seconds after the last touch; a cube that is turning asks for the fast one.
        val turning = next.pose.turn != null
        if (turning != quick && Build.VERSION.SDK_INT >= 35) { quick = turning; requestedFrameRate = if (turning) View.REQUESTED_FRAME_RATE_CATEGORY_HIGH else View.REQUESTED_FRAME_RATE_CATEGORY_DEFAULT }
        scene = next; ask()
    }
    private fun ask() {
        if (queued) return
        queued = true
        CubeEngine.run(app) {
            queued = false
            val now = scene ?: return@run; val source = texture ?: return@run
            val on = surface ?: CubeEngine.surface(source).also { surface = it }
            if (CubeEngine.paint(on, now, wide, high) && !drawn) { drawn = true; post(onFirst) }
        }
    }
    private var wide = 1; private var high = 1
    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) { CubeEngine.handler.post { texture = st; wide = w; high = h; post(::ask) }; }
    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) { CubeEngine.handler.post { wide = w; high = h }; ask() }
    override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
        CubeEngine.handler.post { surface?.let(CubeEngine::release); surface = null; texture = null; st.release() }
        return false
    }
}

@Composable
internal fun CubeStage(scene: Scene, modifier: Modifier = Modifier) {
    var ready by remember { mutableStateOf(false) }
    val alpha by animateFloatAsState(if (ready) 1f else 0f, tween(220), label = "cube")
    AndroidView({ CubeView(it) { ready = true } }, modifier.graphicsLayer { this.alpha = alpha }) { it.show(scene) }
}

