package com.elakse.cube.core

/** Which stickers each method shoots from, and the swap its parity algorithm makes. */
enum class Method(val key: String, val label: String, val edge: String, val corner: String, val parityEdges: Pair<String, String>, val parityCorners: Pair<String, String>) {
    OldPochmann("op", "Old Pochmann", "U5", "U0", "U3" to "U1", "U8" to "U2"),
    M2("m2op", "M2 / OP", "D1", "U0", "U1" to "U3", "U0" to "U2"),
    ThreeStyle("3style", "3-style", "U7", "U8", "U7" to "U5", "U8" to "U2");
    companion object { fun of(key: String?) = entries.firstOrNull { it.key == key } ?: OldPochmann }
}

/** A lettering scheme: one letter per edge and corner sticker, keyed by position name. */
data class Scheme(val id: String, val name: String, val method: Method, val letters: Map<String, String>, val builtin: String? = null) {
    /** Distinct letters in use, in alphabet order: the Blind keyboard. */
    val alphabet: List<String> by lazy { letters.values.filter { it.isNotBlank() }.distinct().sortedWith(java.text.Collator.getInstance(java.util.Locale("es"))) }
}

object Blind {
    const val PARITY = '-'
    enum class Kind { Edge, Corner }
    private val FACES = listOf(Face.U, Face.L, Face.F, Face.R, Face.B, Face.D)

    /** The order schemes are filled in: clockwise from the top left of each face. */
    val corners = FACES.flatMap { f -> listOf(0, 2, 8, 6).map { "$f$it" } }
    val edges = FACES.flatMap { f -> listOf(1, 5, 7, 3).map { "$f$it" } }
    val lettered = corners + edges
    fun order(kind: Kind) = if (kind == Kind.Edge) edges else corners

    private fun spot(id: String) = Spot.all[Spot.index(id)]
    private val pieces: Map<V3, List<String>> = lettered.groupBy { spot(it).cubie }

    /** The stickers of a piece, clockwise from [id]. */
    fun stickers(id: String): List<String> {
        val all = pieces.getValue(spot(id).cubie)
        if (all.size == 2) return listOf(id, all.first { it != id })
        val next = all.first { it != id && ((spot(id).face.normal cross spot(it).face.normal) dot spot(id).cubie) < 0 }
        return listOf(id, next, all.first { it != id && it != next })
    }

    fun speffz() = Scheme("speffz", "Speffz", Method.OldPochmann, (corners.zip("ABCDEFGHIJKLMNOPQRSTUVWX".map(Char::toString)) + edges.zip("ABCDEFGHIJKLMNOPQRSTUVWX".map(Char::toString))).toMap(), "speffz")

    /** Stickers that keep a scheme from being used: empty, or a letter repeated among pieces of its kind. */
    fun problems(letters: Map<String, String>): Set<String> = Kind.entries.flatMap { kind ->
        order(kind).groupBy { letters[it].orEmpty() }.flatMap { (letter, at) -> if (letter.isBlank() || letter == "$PARITY" || at.size > 1) at else emptyList() }
    }.toSet()

    private val rotations: Map<Pair<Face, Face>, String> = buildMap {
        for (tilt in listOf("", "x", "x2", "x'", "z", "z'")) for (spin in listOf("", "y", "y2", "y'")) {
            val seq = "$tilt $spin".trim()
            val cube = Cube().apply(seq)
            putIfAbsent(cube.colour(4) to cube.colour(Face.F.ordinal * 9 + 4), seq)
        }
    }
    /** Whole-cube turn from white up, green front to this hold. */
    fun rotation(top: Face, front: Face) = rotations[top to front].orEmpty()
    fun fronts(top: Face) = Face.entries.filter { (top to it) in rotations }

    /** Colours by position, as [Face] of the colour. */
    class State(val at: Array<Face>) {
        operator fun get(id: String) = at[Spot.index(id)]
        fun home(id: String) = at[spot(id).face.ordinal * 9 + 4]
        fun pieceSolved(id: String) = stickers(id).all { this[it] == home(it) }
        val solved get() = lettered.all { this[it] == home(it) }
        fun swap(a: String, b: String) { stickers(a).zip(stickers(b)).forEach { (x, y) -> val i = Spot.index(x); val j = Spot.index(y); val t = at[i]; at[i] = at[j]; at[j] = t } }
        fun copy() = State(at.copyOf())
    }

    fun scrambled(scramble: String, top: Face = Face.U, front: Face = Face.F) =
        State(Cube().apply("$scramble ${rotation(top, front)}").colours().toTypedArray())

    data class Check(val solved: Boolean, val state: State, val edgesOff: Int, val cornersOff: Int, val parityNeeded: Boolean, val parityWritten: Boolean, val unknown: List<Char>)

    /** Runs the memo on the scramble, so every valid memo counts, not just one. */
    fun check(scramble: String, top: Face, front: Face, scheme: Scheme, edgeMemo: String, cornerMemo: String): Check {
        val state = scrambled(scramble, top, front)
        val unknown = mutableListOf<Char>()
        var marks = 0
        fun run(memo: String, kind: Kind): Int {
            val buffer = if (kind == Kind.Edge) scheme.method.edge else scheme.method.corner
            var targets = 0
            for (letter in memo) {
                if (letter == PARITY) { marks++; continue }
                val id = order(kind).firstOrNull { scheme.letters[it] == "$letter" }
                if (id == null || spot(id).cubie == spot(buffer).cubie) { unknown += letter; continue }
                state.swap(buffer, id); targets++
            }
            return targets
        }
        val needed = run(edgeMemo, Kind.Edge) % 2 == 1
        run(cornerMemo, Kind.Corner)
        val written = marks % 2 == 1
        if (needed != written) { state.swap(scheme.method.parityEdges.first, scheme.method.parityEdges.second); state.swap(scheme.method.parityCorners.first, scheme.method.parityCorners.second) }
        fun off(kind: Kind) = order(kind).distinctBy { spot(it).cubie }.count { !state.pieceSolved(it) }
        return Check(state.solved && unknown.isEmpty(), state, off(Kind.Edge), off(Kind.Corner), needed, written, unknown)
    }

    private fun trace(state: State, kind: Kind, buffer: String): List<String> {
        val out = mutableListOf<String>()
        repeat(40) {
            val held = stickers(buffer).map { state[it] }
            val home = order(kind).firstOrNull { id -> stickers(id).map { state.home(it) } == held }
            val target = if (home == null || spot(home).cubie == spot(buffer).cubie)
                order(kind).firstOrNull { spot(it).cubie != spot(buffer).cubie && !state.pieceSolved(it) } ?: return out
            else home
            out += target
            state.swap(buffer, target)
        }
        return out
    }

    /** One correct memo as (edges, corners). */
    fun solution(scramble: String, top: Face, front: Face, scheme: Scheme): Pair<String, String> {
        val state = scrambled(scramble, top, front)
        val e = trace(state, Kind.Edge, scheme.method.edge).joinToString("") { scheme.letters[it].orEmpty() }
        val c = trace(state, Kind.Corner, scheme.method.corner).joinToString("") { scheme.letters[it].orEmpty() }
        return (if (e.length % 2 == 1) "$e$PARITY" else e) to c
    }

    /** Letters in pairs, parity marks on their own. */
    fun pairs(memo: String): List<String> {
        val out = mutableListOf<String>(); var open = false
        for (ch in memo) if (ch == PARITY) { out += "$PARITY"; open = false } else if (open) { out[out.lastIndex] += ch; open = false } else { out += "$ch"; open = true }
        return out
    }
}
