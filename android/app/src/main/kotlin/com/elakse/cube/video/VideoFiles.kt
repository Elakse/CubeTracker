package com.elakse.cube.video

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** Recordings made on this phone, one file per solve. They never leave it unless shared. */
class VideoFiles(private val context: Context) {
    private val folder = File(context.filesDir, "videos").apply { mkdirs() }
    private val _ids = MutableStateFlow(folder.list().orEmpty().filter { it.endsWith(".mp4") }.map { it.removeSuffix(".mp4") }.toSet())
    /** Solves that have a recording here. */
    val ids: StateFlow<Set<String>> = _ids

    init { File(context.cacheDir, "takes").deleteRecursively() }

    fun file(id: String) = File(folder, "$id.mp4")
    fun take() = File(File(context.cacheDir, "takes").apply { mkdirs() }, "${System.nanoTime()}.mp4")
    fun keep(take: File, id: String) {
        val to = file(id)
        if (!take.renameTo(to)) { take.copyTo(to, true); take.delete() }
        _ids.update { it + id }
    }
    /** Drops the recordings of solves that no longer exist. Runs at start, once no removal can be undone. */
    fun prune(alive: Set<String>) { val gone = _ids.value - alive; gone.forEach { file(it).delete() }; _ids.update { it - gone } }
    fun size(): Long = folder.listFiles().orEmpty().sumOf { it.length() }
    fun share(id: String): Intent = Intent.createChooser(Intent(Intent.ACTION_SEND).setType("video/mp4").putExtra(Intent.EXTRA_STREAM, FileProvider.getUriForFile(context, "${context.packageName}.files", file(id))).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null)
}
