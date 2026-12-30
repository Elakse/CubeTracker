package com.elakse.cube.video

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** Encodes a recording again with [Watermark] in its picture, so there is no clean copy underneath. The only way a recording leaves the app. */
@OptIn(UnstableApi::class)
internal suspend fun burn(context: Context, from: File, to: File, time: String) {
    val mark = withContext(Dispatchers.Default) { Watermark.corner(context, upright(from), time) }
    val overlay: TextureOverlay = BitmapOverlay.createStaticBitmapOverlay(mark, StaticOverlaySettings.Builder().setBackgroundFrameAnchor(-1f, -1f).setOverlayFrameAnchor(-1f, -1f).build())
    val item = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(from))).setRemoveAudio(true).setEffects(Effects(emptyList(), listOf(OverlayEffect(listOf(overlay))))).build()
    withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { done ->
            val transformer = Transformer.Builder(context).setVideoMimeType(MimeTypes.VIDEO_H264).addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, result: ExportResult) { done.resume(Unit) }
                override fun onError(composition: Composition, result: ExportResult, exception: ExportException) { done.resumeWithException(exception) }
            }).build()
            done.invokeOnCancellation { android.os.Handler(context.mainLooper).post { transformer.cancel() } }
            transformer.start(item, to.path)
        }
    }
}

/** How wide the recording is as it is watched, once turned the way it was filmed. */
private fun upright(file: File): Int = MediaMetadataRetriever().use { it.setDataSource(file.path)
    fun number(key: Int) = it.extractMetadata(key)?.toIntOrNull() ?: 0
    val turned = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION) % 180 != 0
    number(if (turned) MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT else MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH).coerceAtLeast(320)
}
