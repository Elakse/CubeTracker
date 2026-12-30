package com.elakse.cube.core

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

/** The six faces. [right] and [down] are how each one is read as a 3x3 grid, as on the flat net. */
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

/** One of the 54 fixed sticker positions: [cubie] is the piece it sits on. Named like "U0". */
class Spot(val index: Int) {
    val face = Face.entries[index / 9]
    val cell = index % 9
    val cubie = face.normal + face.right * (cell % 3 - 1) + face.down * (cell / 3 - 1)
    val name = "$face$cell"

    companion object {
        val all = List(54) { Spot(it) }
        private val byPlace = all.associateBy { it.cubie to it.face }
        fun at(cubie: V3, normal: V3) = byPlace.getValue(cubie to Face.at(normal))
        fun index(name: String) = Face.valueOf(name.take(1)).ordinal * 9 + name.drop(1).toInt()
    }
}

/** A turn: outer face, wide, slice or whole cube. [quarters] is clockwise seen from [axis]. */
class Turn private constructor(val token: String) {
    val key = token.filterNot { it == '2' || it == '\'' }
    val quarters = if ('2' in token) 2 else if ('\'' in token) -1 else 1
    val axis: V3
    private val layers: IntRange

    init {
        val wide = key.endsWith("w") || (key[0].isLowerCase() && key[0] in "urfdlb")
        when {
            wide -> { axis = Face.of(key[0]).normal; layers = 0..1 }
            key in SLICES -> { axis = Face.of(SLICES.getValue(key)).normal; layers = 0..0 }
            key in ROTATIONS -> { axis = Face.of(ROTATIONS.getValue(key)).normal; layers = -1..1 }
            else -> { axis = Face.of(key[0]).normal; layers = 1..1 }
        }
    }

    fun moves(cubie: V3) = (cubie dot axis) in layers

    /** source[i] is the position whose sticker ends up at i. */
    val source: IntArray by lazy {
        IntArray(54) { it }.also { map ->
            for (spot in Spot.all) if (moves(spot.cubie)) {
                val to = Spot.at(spot.cubie.turned(axis, -quarters), spot.face.normal.turned(axis, -quarters))
                map[to.index] = spot.index
            }
        }
    }

    companion object {
        val SLICES = mapOf("M" to 'L', "E" to 'D', "S" to 'F')
        val ROTATIONS = mapOf("x" to 'R', "y" to 'U', "z" to 'F')
        private val cache = java.util.concurrent.ConcurrentHashMap<String, Turn>()
        fun of(token: String): Turn = cache.getOrPut(token) { Turn(token) }
    }
}

/** How a piece is held: what each axis of its solved place has become. */
class Stance(val x: V3, val y: V3, val z: V3) {
    /** Where a place or direction of the solved piece is now. */
    fun of(v: V3) = x * v.x + y * v.y + z * v.z
}

/**
 * A 3x3 as what each sticker position shows. Values are home positions, so a sticker can be followed.
 * [marks] says which way round each centre is, by side: the direction its solved "down" points in now.
 */
class Cube(val at: IntArray = IntArray(54) { it }, private val marks: Array<V3> = Array(6) { Face.entries[it].down }) {
    fun turn(turn: Turn): Cube {
        val before = at.copyOf()
        for (i in 0 until 54) at[i] = before[turn.source[i]]
        val was = marks.copyOf()
        for (f in Face.entries) if (turn.moves(f.normal)) marks[Face.at(f.normal.turned(turn.axis, -turn.quarters)).ordinal] = was[f.ordinal].turned(turn.axis, -turn.quarters)
        return this
    }

    /** How each of [HOMES] is held now. A piece keeps its own shape and tiny flaws wherever it goes, so it is drawn from here. */
    fun stances(): List<Stance> {
        val place = IntArray(54); for (i in 0 until 54) place[at[i]] = i
        return PIECES.map { spots ->
            val a = spots[0].face.normal; val now = Spot.all[place[spots[0].index]].face
            val b = if (spots.size > 1) spots[1].face.normal else spots[0].face.down
            val na = now.normal; val nb = if (spots.size > 1) Spot.all[place[spots[1].index]].face.normal else marks[now.ordinal]
            val c = a cross b; val nc = na cross nb
            fun of(v: V3) = na * (v dot a) + nb * (v dot b) + nc * (v dot c)
            Stance(of(V3(1, 0, 0)), of(V3(0, 1, 0)), of(V3(0, 0, 1)))
        }
    }

    fun apply(alg: String): Cube { for (t in Alg.tokens(alg)) turn(Turn.of(t)); return this }
    fun copy() = Cube(at.copyOf(), marks.copyOf())
    fun colour(position: Int): Face = Face.entries[at[position] / 9]
    fun colours(): List<Face> = List(54) { colour(it) }

    /** Every face a single colour, wherever each one points. */
    val solved: Boolean get() = (0 until 54).all { at[it] / 9 == at[it / 9 * 9 + 4] / 9 }
    fun centres() = Face.entries.joinToString("") { colour(it.ordinal * 9 + 4).name }
    fun signature() = colours().joinToString("")

    companion object {
        /** The 26 places of a solved cube that hold a piece. */
        val HOMES: List<V3> = buildList { for (x in -1..1) for (y in -1..1) for (z in -1..1) if (x != 0 || y != 0 || z != 0) add(V3(x, y, z)) }
        private val PIECES = HOMES.map { home -> Spot.all.filter { it.cubie == home } }

        /** A cube from the colours it shows. Every piece has to be a real one (see [Reading.fault]). */
        fun of(faces: List<Face>): Cube {
            val homes = Spot.all.groupBy { it.cubie }.values.associateBy { spots -> spots.mapTo(HashSet()) { it.face } }
            val at = IntArray(54)
            for (spots in Spot.all.groupBy { it.cubie }.values) {
                val home = homes.getValue(spots.mapTo(HashSet()) { faces[it.index] })
                for (s in spots) at[s.index] = home.first { it.face == faces[s.index] }.index
            }
            return Cube(at)
        }
    }
}
