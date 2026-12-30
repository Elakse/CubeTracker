package com.elakse.cube

import android.app.Application
import com.elakse.cube.data.Cloud
import com.elakse.cube.data.Prefs
import com.elakse.cube.data.Scrambles
import com.elakse.cube.data.Store
import com.elakse.cube.data.Sync
import com.elakse.cube.video.VideoFiles
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** The few objects that live as long as the app. */
class App : Application() {
    lateinit var prefs: Prefs; private set
    /** Whether the startup animation has had its turn since the app was launched. */
    var greeted = false
    lateinit var store: Store; private set
    lateinit var scrambles: Scrambles; private set
    lateinit var sync: Sync; private set
    lateinit var videos: VideoFiles; private set
    lateinit var cloud: Cloud; private set

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this); store = Store(this, prefs); scrambles = Scrambles(this); videos = VideoFiles(this); sync = Sync(this, store, prefs); cloud = Cloud(this, store, prefs, videos); sync.paused = { cloud.on }
        CoroutineScope(Dispatchers.IO).launch { val space = store.state.first { it.ready }; val alive = space.histories.flatMapTo(HashSet()) { h -> h.solves.map { it.id } }; if (alive.isNotEmpty()) videos.prune(alive) }
    }
}
