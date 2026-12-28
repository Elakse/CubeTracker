package com.elakse.cube.reward

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.util.Log
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.elakse.cube.core.Sheet
import java.lang.ref.WeakReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The rendered pictures in `assets/ranks`, which the build takes from the web app. They are decoded one at a time off the
 * main thread and live in graphics memory. Stills are kept; a sheet (some 30 MB) lives only while a card on screen holds it.
 */
object RankPictures {
    /** How large the pictures are wanted: as rendered, or two thirds of it for cards in a list. */
    enum class Detail(val scale: Float) { Full(1f), List(2 / 3f) }

    private val queue = Dispatchers.IO.limitedParallelism(1)
    private var names: Set<String>? = null
    private val stills = object : LruCache<String, ImageBitmap>(72 shl 20) { override fun sizeOf(key: String, value: ImageBitmap) = value.asAndroidBitmap().allocationByteCount }
    private val sheets = HashMap<String, WeakReference<ImageBitmap>>()

    /** Some sheets are not rendered yet; their pieces hold still until a build brings them. */
    @Synchronized private fun has(assets: AssetManager, name: String) = "$name.webp" in (names ?: assets.list("ranks").orEmpty().toSet().also { names = it })

    fun ready(name: String, detail: Detail): ImageBitmap? = stills["$name ${detail.name}"]
    suspend fun still(assets: AssetManager, name: String, detail: Detail) = withContext(queue) { ready(name, detail) ?: decode(assets, name, 1, 1, detail)?.also { stills.put("$name ${detail.name}", it) } }
    suspend fun sheet(assets: AssetManager, name: String, sheet: Sheet, detail: Detail): ImageBitmap? = withContext(queue) {
        val key = "$name${sheet.suffix} ${detail.name}"
        sheets[key]?.get() ?: decode(assets, name + sheet.suffix, sheet.across, sheet.down, detail)?.also { sheets[key] = WeakReference(it) }
    }

    /** Frames keep a whole number of pixels at any size. */
    private fun decode(assets: AssetManager, name: String, across: Int, down: Int, detail: Detail): ImageBitmap? = if (!has(assets, name)) null else try {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(assets, "ranks/$name.webp")) { decoder, info, _ ->
            if (detail != Detail.Full) decoder.setTargetSize((info.size.width / across * detail.scale).toInt() * across, (info.size.height / down * detail.scale).toInt() * down)
        }.asImageBitmap()
    } catch (e: Exception) { Log.w("CubeTracker", "The picture $name could not be read", e); null }

    /**
     * The clay in the mould: exactly the first [count] of its 500 pellets. `mould-order` is not a picture but a map, each pixel
     * the number of its pellet (red + 256 × green), so it is read as it is: not scaled, not converted.
     */
    suspend fun pellets(assets: AssetManager, count: Int): ImageBitmap? = if (count <= 0) null else withContext(queue) {
        try {
            fun read(name: String) = assets.open("ranks/$name.webp").use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inScaled = false; inPremultiplied = false; inPreferredConfig = Bitmap.Config.ARGB_8888 })!! }
            val order = read("mould-order"); val full = read("mould-full"); val w = full.width; val h = full.height
            val id = IntArray(w * h); val clay = IntArray(w * h); order.getPixels(id, 0, w, 0, 0, w, h); full.getPixels(clay, 0, w, 0, 0, w, h)
            for (i in id.indices) { val pellet = (id[i] shr 16 and 255) + 256 * (id[i] shr 8 and 255); if (pellet !in 1..count) clay[i] = 0 }
            Bitmap.createBitmap(clay, w, h, Bitmap.Config.ARGB_8888).let { it.copy(Bitmap.Config.HARDWARE, false) ?: it }.asImageBitmap()
        } catch (e: Exception) { Log.w("CubeTracker", "The mould could not be filled", e); null }
    }
}

@Composable
fun rankStill(name: String?, detail: RankPictures.Detail): ImageBitmap? {
    val assets = LocalContext.current.assets
    return produceState(name?.let { RankPictures.ready(it, detail) }, name, detail) { value = name?.let { RankPictures.still(assets, it, detail) } }.value
}

/** Null while it loads, when it is not [wanted], and when it has not been rendered. */
@Composable
fun rankSheet(name: String, sheet: Sheet, detail: RankPictures.Detail, wanted: Boolean): ImageBitmap? {
    val assets = LocalContext.current.assets
    return produceState<ImageBitmap?>(null, name, sheet, detail, wanted) { value = if (wanted) RankPictures.sheet(assets, name, sheet, detail) else null }.value
}
