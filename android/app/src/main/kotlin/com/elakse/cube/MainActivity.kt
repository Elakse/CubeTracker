package com.elakse.cube

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import com.elakse.cube.feel.PhoneFeel
import com.elakse.cube.data.Mode
import com.elakse.cube.reward.Tilt
import com.elakse.cube.ui.AppState
import com.elakse.cube.ui.Preview
import com.elakse.cube.ui.Shell
import com.elakse.cube.ui.settings
import com.elakse.cube.video.Camera
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.isSystemInDarkTheme

class MainActivity : ComponentActivity() {
    private var state by mutableStateOf(AppState())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as App; val camera = Camera(this, this, app.videos); val tilt = Tilt(this); val feel = PhoneFeel(this)
        if (BuildConfig.DEBUG) Preview.apply(app, intent)?.let { state = it }
        setContent {
            val settings by app.prefs.state.collectAsState()
            LaunchedEffect(settings.feel) { feel.tune(settings.feel) }
            val dark = when (settings.mode) { Mode.System -> isSystemInDarkTheme(); Mode.Light -> false; else -> true }
            LaunchedEffect(dark) {
                val clear = android.graphics.Color.TRANSPARENT
                val style = if (dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
                enableEdgeToEdge(style, style); window.isNavigationBarContrastEnforced = false
            }
            key(state) { Shell(app, camera, tilt, feel, state) }
        }
    }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); if (BuildConfig.DEBUG) Preview.apply(application as App, intent)?.let { state = it } }
    override fun onStart() { super.onStart(); (application as App).run { sync.now(); cloud.now() } }
}
