package com.elakse.cube.cube

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import android.graphics.BitmapFactory.Options
import android.graphics.Matrix
import android.graphics.Bitmap
import android.opengl.GLES30.*
import android.opengl.GLUtils
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal class Program(assets: AssetManager, vertex: String, fragment: String) {
    private val id = glCreateProgram()
    private val places = HashMap<String, Int>()

    init {
        for ((kind, file) in listOf(GL_VERTEX_SHADER to vertex, GL_FRAGMENT_SHADER to fragment)) {
            val shader = glCreateShader(kind)
            glShaderSource(shader, assets.open("shaders/$file").bufferedReader().readText()); glCompileShader(shader)
            val ok = IntArray(1); glGetShaderiv(shader, GL_COMPILE_STATUS, ok, 0)
            check(ok[0] != 0) { "$file: ${glGetShaderInfoLog(shader)}" }
            glAttachShader(id, shader)
        }
        glLinkProgram(id)
        val ok = IntArray(1); glGetProgramiv(id, GL_LINK_STATUS, ok, 0)
        check(ok[0] != 0) { glGetProgramInfoLog(id) }
    }
    fun use() = glUseProgram(id)
    operator fun get(name: String) = places.getOrPut(name) { glGetUniformLocation(id, name) }
    fun set(name: String, a: Float) = glUniform1f(this[name], a)
    fun set(name: String, a: Float, b: Float, c: Float) = glUniform3f(this[name], a, b, c)
    fun set(name: String, a: Float, b: Float, c: Float, d: Float) = glUniform4f(this[name], a, b, c, d)
    fun set(name: String, m: FloatArray) = if (m.size == 16) glUniformMatrix4fv(this[name], 1, false, m, 0) else glUniform3fv(this[name], 1, m, 0)
    fun unit(name: String, unit: Int) = glUniform1i(this[name], unit)
}

/** A cube's shapes in one buffer: 54 caps, 9 sticker holders, 26 bodies and the core on a 3x3; on the even ones a cap for each sticker, a body for each piece and the core. */
internal class Shape(assets: AssetManager, file: String) {
    class Part(val first: Int, val count: Int)
    val parts: List<Part>
    private val array = IntArray(1)
    private val buffers = IntArray(2)

    init {
        val data = ByteBuffer.wrap(assets.open("cube/$file.bin").readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        val count = data.int; val vertices = data.int; val indices = data.int
        parts = List(count) { Part(data.int, data.int) }
        fun slice(bytes: Int): ByteBuffer = ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder()).also { direct ->
            val part = data.slice(); part.limit(bytes); direct.put(part); direct.flip(); data.position(data.position() + bytes)
        }
        glGenVertexArrays(1, array, 0); glBindVertexArray(array[0]); glGenBuffers(2, buffers, 0)
        glBindBuffer(GL_ARRAY_BUFFER, buffers[0]); glBufferData(GL_ARRAY_BUFFER, vertices * 32, slice(vertices * 32), GL_STATIC_DRAW)
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, buffers[1]); glBufferData(GL_ELEMENT_ARRAY_BUFFER, indices * 4, slice(indices * 4), GL_STATIC_DRAW)
        fun attribute(place: Int, size: Int, type: Int, normalized: Boolean, at: Int) { glEnableVertexAttribArray(place); glVertexAttribPointer(place, size, type, normalized, 32, at) }
        attribute(0, 3, GL_FLOAT, false, 0); attribute(1, 3, GL_BYTE, true, 12); attribute(2, 3, GL_UNSIGNED_BYTE, true, 16)
        attribute(3, 2, GL_HALF_FLOAT, false, 20); attribute(4, 2, GL_HALF_FLOAT, false, 24); attribute(5, 2, GL_HALF_FLOAT, false, 28)
        glBindVertexArray(0)
    }
    fun bind() = glBindVertexArray(array[0])
    fun draw(part: Part) = glDrawElements(GL_TRIANGLES, part.count, GL_UNSIGNED_INT, part.first * 4)
    fun free() { glDeleteVertexArrays(1, array, 0); glDeleteBuffers(2, buffers, 0) }
}

internal object Textures {
    /** A photograph already blurred for six levels of roughness. */
    fun environment(assets: AssetManager, name: String): Int {
        // Stored as packed 11-11-10 floats; widened to half floats, which every ES 3 driver filters correctly.
        val packed = ByteBuffer.wrap(assets.open("cube/env-$name.bin").readBytes()).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer()
        val wide = ShortArray(packed.capacity() * 4)
        for (i in 0 until packed.capacity()) { val v = packed[i]; wide[i * 4] = (v and 0x7FF shl 4).toShort(); wide[i * 4 + 1] = (v ushr 11 and 0x7FF shl 4).toShort(); wide[i * 4 + 2] = (v ushr 22 shl 5).toShort(); wide[i * 4 + 3] = 0x3C00 }
        val data = ByteBuffer.allocateDirect(wide.size * 2).order(ByteOrder.nativeOrder()).apply { asShortBuffer().put(wide) }
        val id = IntArray(1); glGenTextures(1, id, 0); glActiveTexture(GL_TEXTURE0); glBindTexture(GL_TEXTURE_CUBE_MAP, id[0])
        var at = 0
        for (level in 0..5) { val side = 128 shr level; for (face in 0..5) { data.position(at); glTexImage2D(GL_TEXTURE_CUBE_MAP_POSITIVE_X + face, level, GL_RGBA16F, side, side, 0, GL_RGBA, GL_HALF_FLOAT, data.slice()); at += side * side * 8 } }
        glTexParameteri(GL_TEXTURE_CUBE_MAP, GL_TEXTURE_BASE_LEVEL, 0); glTexParameteri(GL_TEXTURE_CUBE_MAP, GL_TEXTURE_MAX_LEVEL, 5)
        glTexParameteri(GL_TEXTURE_CUBE_MAP, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR); glTexParameteri(GL_TEXTURE_CUBE_MAP, GL_TEXTURE_MAG_FILTER, GL_LINEAR)
        for (wrap in listOf(GL_TEXTURE_WRAP_S, GL_TEXTURE_WRAP_T, GL_TEXTURE_WRAP_R)) glTexParameteri(GL_TEXTURE_CUBE_MAP, wrap, GL_CLAMP_TO_EDGE)
        return id[0]
    }
    /** A surface map, or a flat one when [name] is null. */
    fun map(assets: AssetManager, name: String?): Int {
        val id = IntArray(1); glGenTextures(1, id, 0); glActiveTexture(GL_TEXTURE9); glBindTexture(GL_TEXTURE_2D, id[0])
        if (name == null) {
            glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, 1, 1, 0, GL_RGBA, GL_UNSIGNED_BYTE, ByteBuffer.allocateDirect(4).put(byteArrayOf(-128, -128, -1, -1)).apply { flip() })
        } else {
            val read = assets.open("cube/$name.webp").use { BitmapFactory.decodeStream(it, null, Options().apply { inScaled = false }) }!!
            val flipped = Bitmap.createBitmap(read, 0, 0, read.width, read.height, Matrix().apply { postScale(1f, -1f) }, false)
            GLUtils.texImage2D(GL_TEXTURE_2D, 0, flipped, 0); glGenerateMipmap(GL_TEXTURE_2D)
            if (flipped != read) flipped.recycle(); read.recycle()
        }
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, if (name == null) GL_LINEAR else GL_LINEAR_MIPMAP_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR)
        return id[0]
    }
}
