package com.elakse.cube.video

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/** Recordings made on this phone, one file per solve. What leaves it is always a copy with the time and the logo in the picture ([burn]). */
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
    /** A copy ready to leave the app, called [name]. Only the last one is kept. */
    private suspend fun marked(id: String, name: String, time: String): File {
        val share = File(context.cacheDir, "share").apply { mkdirs() }; val to = File(share, "$name.mp4"); val work = File(share, "work.mp4")
        if (to.exists() && to.lastModified() >= file(id).lastModified()) return to
        withContext(Dispatchers.IO) { share.listFiles()?.forEach { it.delete() } }
        burn(context, file(id), work, time)
        check(work.renameTo(to)); return to
    }
    /** Puts it in the phone's gallery, in an album of its own. False when it could not. */
    suspend fun export(id: String, name: String, time: String): Boolean = withContext(Dispatchers.IO) {
        val ready = runCatching { marked(id, name, time) }.getOrElse { Log.w("CubeTracker", "The video could not be exported", it); return@withContext false }
        val shelf = context.contentResolver
        val entry = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "$name.mp4"); put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/QBo"); put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val at = runCatching { shelf.insert(MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), entry) }.getOrNull() ?: return@withContext false
        try {
            checkNotNull(shelf.openOutputStream(at)).use { out -> ready.inputStream().use { it.copyTo(out) } }
            shelf.update(at, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null) > 0
        } catch (e: Exception) { Log.w("CubeTracker", "The video could not be exported", e); shelf.delete(at, null, null); false }
    }
    /** How to send it to another app; null when it could not be made. */
    suspend fun share(id: String, name: String, time: String): Intent? = runCatching { marked(id, name, time) }.onFailure { Log.w("CubeTracker", "The video could not be shared", it) }.getOrNull()?.let { ready -> Intent.createChooser(Intent(Intent.ACTION_SEND).setType("video/mp4").putExtra(Intent.EXTRA_STREAM, FileProvider.getUriForFile(context, "${context.packageName}.files", ready)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null) }
}
