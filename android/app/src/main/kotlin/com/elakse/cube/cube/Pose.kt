package com.elakse.cube.cube

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.elakse.cube.core.Board
import com.elakse.cube.core.Cube
import com.elakse.cube.core.Face
import com.elakse.cube.core.Stance
import com.elakse.cube.core.Turn

/**
 * One picture of a cube: what each position shows and, mid-turn, which layer is moving and how far. [pieces] says how each
 * piece is held, by [Board.homes]; without it (colours that may not be a real cube) every place is drawn as if its piece had never moved.
 */
@Immutable
class Pose(val faces: List<Face>, val turn: Turn? = null, val progress: Float = 0f, val pieces: List<Stance>? = null) {
    /** How many pieces wide it is. */
    val size = (2..4).first { it * it * 6 == faces.size }
    val board get() = Board.of(size)
    /** Radians, counter-clockwise around the turn's axis. */
    val angle get() = turn?.let { (-Math.PI / 2 * it.quarters * progress).toFloat() } ?: 0f
    /** The same cube with a layer on its way. */
    fun turning(turn: Turn?, progress: Float) = Pose(faces, turn, progress, pieces)
    companion object { fun of(cube: Cube) = Pose(cube.colours(), pieces = cube.stances()) }
}

/** Sticker colours. */
object Stickers {
    private val vivid = mapOf(Face.U to 0xFFFAFCFF, Face.R to 0xFFEB3046, Face.F to 0xFF16BD6B, Face.D to 0xFFFFDB19, Face.L to 0xFFFF821C, Face.B to 0xFF2474EF).mapValues { Color(it.value) }
    private val washed = mapOf(Face.U to 0xFFF4F2E9, Face.R to 0xFFE55D56, Face.F to 0xFF59AA83, Face.D to 0xFFEFCA57, Face.L to 0xFFEE9852, Face.B to 0xFF649BD6).mapValues { Color(it.value) }
    fun of(vivid: Boolean) = if (vivid) this.vivid else washed
}

/** Whole-cube turns that put a cross colour at the bottom. */
object Cross {
    val turns = linkedMapOf("U" to "x2", "D" to "", "F" to "x'", "B" to "x", "L" to "z'", "R" to "z")
    val names = mapOf("U" to "White", "D" to "Yellow", "F" to "Green", "B" to "Blue", "L" to "Orange", "R" to "Red")
}
