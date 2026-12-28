package com.elakse.cube.data

import android.content.Context
import android.media.MediaPlayer

/** The spoken "eight" and "twelve" of an inspection. Never the same take twice in a row. */
class InspectionVoice(private val context: Context) {
    private val last = HashMap<Int, Int>()
    private var player: MediaPlayer? = null

    fun say(second: Int) {
        val name = when (second) { 8 -> "eight"; 12 -> "twelve"; else -> return }
        val take = (1..10).filter { it != last[second] }.random(); last[second] = take
        stop()
        player = runCatching {
            context.assets.openFd("voice/inspection-$name-${"%02d".format(take)}.mp3").use { f -> MediaPlayer().apply { setDataSource(f.fileDescriptor, f.startOffset, f.length); prepare(); start() } }
        }.getOrNull()
    }
    fun stop() { player?.release(); player = null }
}
