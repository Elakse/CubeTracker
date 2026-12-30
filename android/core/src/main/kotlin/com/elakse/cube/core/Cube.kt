package com.elakse.cube.core

import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

/** An integer direction or position in cubie units. */
data class V3(val x: Int, val y: Int, val z: Int) {
    infix fun dot(o: V3) = x * o.x + y * o.y + z * o.z
    operator fun plus(o: V3) = V3(x + o.x, y + o.y, z + o.z)
    operator fun times(k: Int) = V3(x * k, y * k, z * k)
    operator fun unaryMinus() = V3(-x, -y, -z)
    infix fun cross(o: V3) = V3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)

    /** Rotated [quarters] quarter turns counter-clockwise around a unit [axis]. */
    fun turned(axis: V3, quarters: Int): V3 {
        var v = this
        repeat(((quarters % 4) + 4) % 4) { v = (axis cross v) + axis * (axis dot v) }
        return v
    }
}

/** The six faces. [right] and [down] are how each one is read as a grid, as on the flat net. */
enum class Face(val normal: V3, val right: V3, val down: V3) {
    U(V3(0, 1, 0), V3(1, 0, 0), V3(0, 0, 1)),
    R(V3(1, 0, 0), V3(0, 0, -1), V3(0, -1, 0)),
    F(V3(0, 0, 1), V3(1, 0, 0), V3(0, -1, 0)),
    D(V3(0, -1, 0), V3(1, 0, 0), V3(0, 0, -1)),
    L(V3(-1, 0, 0), V3(0, 0, 1), V3(0, -1, 0)),
    B(V3(0, 0, -1), V3(-1, 0, 0), V3(0, -1, 0));

    companion object {
        fun of(letter: Char) = valueOf(letter.uppercase())
        fun at(normal: V3) = entries.first { it.normal == normal }
    }
}

/**
 * The places of a cube [size] pieces wide. A place is given from the middle of the cube, in whole numbers: one apart on
 * the 3x3, and odd ones, two apart, on the even cubes, which have no middle layer (±1 on the 2x2, ±1 and ±3 on the 4x4).
 */
class Board private constructor(val size: Int) {
    /** How far the outer layer is, and how far apart two layers are. */
    val edge = if (size % 2 == 0) size - 1 else size / 2; val unit = if (size % 2 == 0) 2 else 1
    /** The stickers of one side. */
    val cells = size * size
    val layers = -edge..edge step unit
    val spots = List(6 * cells) { Spot(it, this) }
    private val byPlace = spots.associateBy { it.cubie to it.face }
    fun at(cubie: V3, normal: V3) = byPlace.getValue(cubie to Face.at(normal))
    /** The places of a solved cube that hold a piece, and the stickers of each one. */
    val homes: List<V3> = buildList { for (x in layers) for (y in layers) for (z in layers) if (maxOf(abs(x), abs(y), abs(z)) == edge) add(V3(x, y, z)) }
    val pieces: List<List<Spot>> = spots.groupBy { it.cubie }.let { by -> homes.map(by::getValue) }

    companion object {
        private val boards = ConcurrentHashMap<Int, Board>()
        fun of(size: Int): Board = boards.getOrPut(size) { Board(size) }
    }
}

/** One of the fixed sticker positions (54 on a 3x3): [cubie] is the place of the piece it sits on. Named like "U0". */
class Spot(val index: Int, val board: Board) {
    val face = Face.entries[index / board.cells]
    val cell = index % board.cells
    val cubie = face.normal * board.edge + face.right * (cell % board.size * board.unit - board.edge) + face.down * (cell / board.size * board.unit - board.edge)
    val name = "$face$cell"

    companion object {
        /** Those of a 3x3. */
        val all = Board.of(3).spots
        fun at(cubie: V3, normal: V3) = Board.of(3).at(cubie, normal)
        fun index(name: String) = Face.valueOf(name.take(1)).ordinal * 9 + name.drop(1).toInt()
    }
}

/** A turn of a cube [size] wide: outer face, wide (two layers), slice or whole cube. [quarters] is clockwise seen from [axis]. */
class Turn private constructor(val token: String, size: Int) {
    val key = token.filterNot { it == '2' || it == '\'' }
    val quarters = if ('2' in token) 2 else if ('\'' in token) -1 else 1
    val axis: V3
    private val board = Board.of(size)
    private val layers: IntRange

    init {
        val wide = key.endsWith("w") || (key[0].isLowerCase() && key[0] in "urfdlb"); val edge = board.edge
        when {
            wide -> { axis = Face.of(key[0]).normal; layers = edge - board.unit..edge }
            key in SLICES -> { axis = Face.of(SLICES.getValue(key)).normal; layers = 0..0 }
            key in ROTATIONS -> { axis = Face.of(ROTATIONS.getValue(key)).normal; layers = -edge..edge }
            else -> { axis = Face.of(key[0]).normal; layers = edge..edge }
        }
    }

    fun moves(cubie: V3) = carries(cubie dot axis)
    /** Whether it carries the layer that is [layer] along its axis. */
    fun carries(layer: Int) = layer in layers

    /** source[i] is the position whose sticker ends up at i. */
    val source: IntArray by lazy {
        IntArray(board.spots.size) { it }.also { map ->
            for (spot in board.spots) if (moves(spot.cubie)) {
                val to = board.at(spot.cubie.turned(axis, -quarters), spot.face.normal.turned(axis, -quarters))
                map[to.index] = spot.index
            }
        }
    }
    /** Which places it carries, and which side each side's direction becomes. */
    internal val carried: BooleanArray by lazy { BooleanArray(board.spots.size) { moves(board.spots[it].cubie) } }
    internal val sides: IntArray by lazy { IntArray(6) { Face.at(Face.entries[it].normal.turned(axis, -quarters)).ordinal } }

    companion object {
        val SLICES = mapOf("M" to 'L', "E" to 'D', "S" to 'F')
        val ROTATIONS = mapOf("x" to 'R', "y" to 'U', "z" to 'F')
        private val cache = List(5) { ConcurrentHashMap<String, Turn>() }
        fun of(token: String, size: Int = 3): Turn = cache[size].getOrPut(token) { Turn(token, size) }
    }
}

/** How a piece is held: what each axis of its solved place has become. */
class Stance(val x: V3, val y: V3, val z: V3) {
    /** Where a place or direction of the solved piece is now. */
    fun of(v: V3) = x * v.x + y * v.y + z * v.z
}

/**
 * A cube [size] wide as what each sticker position shows. Values are home positions, so a sticker can be followed.
 * [downs] says which way round each sticker is: the side its solved "down" points to now. Only centres need it.
 */
class Cube private constructor(val size: Int, val at: IntArray, private val downs: IntArray) {
    private val board = Board.of(size)
    constructor(size: Int = 3) : this(size, IntArray(6 * size * size) { it }, IntArray(6 * size * size) { DOWN[it / (size * size)] })

    fun turn(turn: Turn): Cube {
        val before = at.copyOf(); val was = downs.copyOf()
        for (i in at.indices) if (turn.carried[i]) { val from = turn.source[i]; at[i] = before[from]; downs[i] = turn.sides[was[from]] }
        return this
    }

    /** How each piece is held now, in the order of [Board.homes]. A piece keeps its own shape and tiny flaws wherever it goes, so it is drawn from here. */
    fun stances(): List<Stance> {
        val place = IntArray(at.size); for (i in at.indices) place[at[i]] = i
        return board.pieces.map { spots ->
            val a = spots[0].face.normal; val now = place[spots[0].index]
            val b = if (spots.size > 1) spots[1].face.normal else spots[0].face.down
            val na = board.spots[now].face.normal; val nb = if (spots.size > 1) board.spots[place[spots[1].index]].face.normal else Face.entries[downs[now]].normal
            val c = a cross b; val nc = na cross nb
            fun of(v: V3) = na * (v dot a) + nb * (v dot b) + nc * (v dot c)
            Stance(of(V3(1, 0, 0)), of(V3(0, 1, 0)), of(V3(0, 0, 1)))
        }
    }

    fun apply(alg: String): Cube { for (t in Alg.tokens(alg)) turn(Turn.of(t, size)); return this }
    fun copy() = Cube(size, at.copyOf(), downs.copyOf())
    fun colour(position: Int): Face = Face.entries[at[position] / board.cells]
    fun colours(): List<Face> = List(at.size) { colour(it) }

    /** Every face a single colour, wherever each one points. */
    val solved: Boolean get() = at.indices.all { at[it] / board.cells == at[it - it % board.cells] / board.cells }
    /** What the middles of a 3x3 show, which tells how it is held. */
    fun centres() = Face.entries.joinToString("") { colour(it.ordinal * 9 + 4).name }
    fun signature() = colours().joinToString("")

    companion object {
        private val DOWN = IntArray(6) { Face.at(Face.entries[it].down).ordinal }

        /** A 3x3 from the colours it shows. Every piece has to be a real one (see [Reading.fault]). */
        fun of(faces: List<Face>): Cube {
            val pieces = Board.of(3).pieces; val homes = pieces.associateBy { spots -> spots.mapTo(HashSet()) { it.face } }
            val cube = Cube()
            for (spots in pieces) {
                val home = homes.getValue(spots.mapTo(HashSet()) { faces[it.index] })
                for (s in spots) cube.at[s.index] = home.first { it.face == faces[s.index] }.index
            }
            return cube
        }
    }
}
