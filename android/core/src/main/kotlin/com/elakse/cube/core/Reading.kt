package com.elakse.cube.core

import kotlin.math.cbrt
import kotlin.math.pow
import kotlin.math.sqrt

/** A colour as the eye measures it, so that distances mean something. */
class Lab(val l: Double, val a: Double, val b: Double) {
    /** The tint as if every side were equally lit: a sticker in the shade keeps its hue but loses strength. */
    private val even = 60 / (l + 8)
    /** Brightness itself counts for little: one side of a cube is always better lit than another. */
    fun far(o: Lab): Double { val dl = (l - o.l) * .3; val da = a * even - o.a * o.even; val db = b * even - o.b * o.even; return sqrt(dl * dl + da * da + db * db) }

    companion object {
        fun of(rgb: Int): Lab {
            fun linear(v: Int): Double { val c = v / 255.0; return if (c <= .04045) c / 12.92 else ((c + .055) / 1.055).pow(2.4) }
            fun f(t: Double) = if (t > .008856) cbrt(t) else 7.787 * t + 16 / 116.0
            val r = linear(rgb shr 16 and 255); val g = linear(rgb shr 8 and 255); val b = linear(rgb and 255)
            val x = f((.4124 * r + .3576 * g + .1805 * b) / .95047); val y = f(.2126 * r + .7152 * g + .0722 * b); val z = f((.0193 * r + .1192 * g + .9505 * b) / 1.08883)
            return Lab(116 * y - 16, 500 * (x - y), 200 * (y - z))
        }
    }
}

/** Turns the photographs of the six sides into a cube, and says in plain words what is wrong when they cannot be one. */
object Reading {
    /** One side to photograph: its middle, and the middle that faces the ceiling meanwhile. */
    class Side(val face: Face, val up: Face)
    /** Four sides around with white always up, then the top and the bottom. Read this way, every photograph is already upright. */
    val SIDES = listOf(Side(Face.F, Face.U), Side(Face.R, Face.U), Side(Face.B, Face.U), Side(Face.L, Face.U), Side(Face.U, Face.B), Side(Face.D, Face.F))

    val NAMES = mapOf(Face.U to "white", Face.R to "red", Face.F to "green", Face.D to "yellow", Face.L to "orange", Face.B to "blue")

    /** Whether a colour could be the middle of [face]. Generous on purpose: lamps tint everything. */
    fun plausible(rgb: Int, face: Face): Boolean {
        val c = Lab.of(rgb); val chroma = sqrt(c.a * c.a + c.b * c.b); val hue = (Math.toDegrees(kotlin.math.atan2(c.b, c.a)) + 360) % 360
        if (c.l < 12) return false
        return when (face) {
            Face.U -> chroma < 32 && c.l > 35
            Face.D -> chroma > 22 && hue in 75.0..125.0
            Face.L -> chroma > 25 && hue in 30.0..82.0
            Face.R -> chroma > 22 && (hue < 52 || hue > 335)
            Face.F -> chroma > 14 && hue in 115.0..205.0
            Face.B -> chroma > 14 && hue in 205.0..315.0
        }
    }

    /** [faces] in the order of [Spot]; [doubt] are the positions whose colour was a close call. */
    class Result(val faces: List<Face>, val doubt: Set<Int>)

    /**
     * Names the colour of every sticker. The six middles were photographed in the same light, so they are the
     * reference, and each colour appears exactly nine times. That is what tells red from orange in a warm room.
     */
    fun sort(photos: Map<Face, IntArray>): Result {
        val lab = Array(54) { Lab.of(photos.getValue(Face.entries[it / 9])[it % 9]) }
        val free = (0 until 54).filter { it % 9 != 4 }
        val far = Array(54) { i -> DoubleArray(6) { lab[i].far(lab[it * 9 + 4]) } }
        val chosen = share(free, far)
        // Every sticker now helps to define its colour, which forgives a middle with a logo or a reflection on it.
        repeat(2) {
            for (i in free) for (f in 0..5) { val group = (0 until 54).filter { it != i && chosen[it] == f }.map { lab[i].far(lab[it]) }.sorted(); far[i][f] = group.take(6).average() }
            share(free, far).copyInto(chosen)
        }
        repair(free, far, chosen)
        val doubt = free.filterTo(HashSet()) { i -> val mine = far[i][chosen[i]]; val next = (0..5).filter { it != chosen[i] }.minOf { far[i][it] }; next < mine * 1.35 + 2 }
        return Result(chosen.map { Face.entries[it] }, doubt)
    }

    /** Eight stickers for each colour besides its middle, as close to it as possible overall. */
    private fun share(free: List<Int>, far: Array<DoubleArray>): IntArray {
        val chosen = IntArray(54) { it / 9 }; val left = IntArray(6) { 8 }; val open = free.toMutableSet()
        for ((i, f) in free.flatMap { i -> (0..5).map { i to it } }.sortedBy { (i, f) -> far[i][f] }) if (i in open && left[f] > 0) { chosen[i] = f; left[f]--; open -= i }
        // Swap pairs for as long as that brings the whole closer.
        var better = true
        while (better) {
            better = false
            for (i in free) for (j in free) if (extra(far, chosen, i, j) < -1e-6) { swap(chosen, i, j); better = true }
        }
        return chosen
    }
    private fun extra(far: Array<DoubleArray>, chosen: IntArray, i: Int, j: Int) = far[i][chosen[j]] + far[j][chosen[i]] - far[i][chosen[i]] - far[j][chosen[j]]
    private fun swap(chosen: IntArray, i: Int, j: Int) { val t = chosen[i]; chosen[i] = chosen[j]; chosen[j] = t }

    /** When the colours make an impossible piece, tries the closest calls the other way round, one pair and then two. */
    private fun repair(free: List<Int>, far: Array<DoubleArray>, chosen: IntArray) {
        fun fits() = fault(chosen.map { Face.entries[it] }) == null
        if (fits()) return
        val pairs = free.flatMap { i -> free.filter { it > i && chosen[it] != chosen[i] }.map { i to it } }.sortedBy { (i, j) -> extra(far, chosen, i, j) }.take(40)
        for ((i, j) in pairs) { swap(chosen, i, j); if (fits()) return; swap(chosen, i, j) }
        for ((i, j) in pairs.take(24)) {
            swap(chosen, i, j)
            for ((k, l) in pairs.take(24)) if (chosen[k] != chosen[l]) { swap(chosen, k, l); if (fits()) return; swap(chosen, k, l) }
            swap(chosen, i, j)
        }
    }

    /** What stops some colours from being a cube. */
    sealed interface Fault {
        /** A colour does not appear nine times. */
        class Count(val face: Face, val count: Int) : Fault
        /** These positions show a piece that no cube has, or has once. */
        class Piece(val spots: Set<Int>) : Fault
        /** Every piece is there but no turning leads here: a piece was put back wrongly by hand. */
        data object Forced : Fault
    }

    fun fault(faces: List<Face>): Fault? {
        for (f in Face.entries) { val n = faces.count { it == f }; if (n != 9) return Fault.Count(f, n) }
        val wrong = HashSet<Int>(); val seen = HashMap<Set<Face>, List<Int>>()
        for ((cubie, spots) in Spot.all.filter { it.cell != 4 }.groupBy { it.cubie }) {
            val at = spots.map { it.index }; val shown = at.map { faces[it] }
            // Three colours of a corner also have to go round the right way.
            val fits = shown.toSet().size == shown.size && if (at.size == 2) shown[0].normal dot shown[1].normal == 0
                else handed(spots.map { it.face.normal }) == handed(shown.map { it.normal }) && handed(shown.map { it.normal }) != 0
            if (!fits) wrong += at else seen.put(shown.toSet(), at)?.let { wrong += it; wrong += at }
            check(cubie != V3(0, 0, 0))
        }
        if (wrong.isNotEmpty()) return Fault.Piece(wrong)
        return if (Solver.reachable(Cube.of(faces))) null else Fault.Forced
    }
    private fun handed(n: List<V3>) = (n[0] cross n[1]) dot n[2]

    /** The same photographs with some sides turned, if that is what makes them a cube: people do tilt the odd one. */
    fun straighten(result: Result): Result {
        if (fault(result.faces) == null) return result
        var best: List<Int>? = null; var least = 99
        for (code in 1 until 4096) {
            val turns = List(6) { code shr (it * 2) and 3 }; val cost = turns.count { it != 0 }
            if (cost >= least) continue
            if (fault(result.faces.indices.map { result.faces[source(it, turns)] }) == null) { best = turns; least = cost }
        }
        val turns = best ?: return result
        return Result(List(54) { result.faces[source(it, turns)] }, (0 until 54).filterTo(HashSet()) { source(it, turns) in result.doubt })
    }
    private fun source(i: Int, turns: List<Int>): Int { var c = i % 9; repeat(turns[i / 9]) { c = 6 - c % 3 * 3 + c / 3 }; return i / 9 * 9 + c }
}

/** Decides when a side is being held still in front of the camera, so that nobody has to press anything. */
class Steady(private val expected: Face) {
    /** [held] goes from 0 to 1 while the picture stays put. [seen] is the side shown instead, or [PLAIN], or null. */
    class State(val held: Float, val seen: String?)
    private var last: List<Lab>? = null
    private var since = 0L

    fun look(colours: IntArray, rough: IntArray, now: Long): State {
        val lab = colours.map(Lab::of); val was = last; last = lab
        // Nine even squares that do not change: a cube, and not the room behind it.
        val still = was != null && lab.indices.all { apart(lab[it], was[it]) < 9 } && rough.count { it < 46 } >= 8
        if (!still) since = now
        val time = now - since; val middle = colours[4]
        if (!Reading.plausible(middle, expected)) {
            since = maxOf(since, now - WRONG_MS)
            val other = Face.entries.firstOrNull { it != expected && Reading.plausible(middle, it) }
            return State(0f, if (time >= WRONG_MS && other != null && !plain(lab)) Reading.NAMES[other] else null)
        }
        // A wall is also nine even squares. A side of one colour is possible, but then the person has to say so.
        if (plain(lab)) { since = maxOf(since, now - WRONG_MS); return State(0f, if (time >= WRONG_MS) PLAIN else null) }
        return State((time / HOLD_MS.toFloat()).coerceIn(0f, 1f), null)
    }
    private fun apart(a: Lab, b: Lab) = sqrt((a.l - b.l).pow(2) + (a.a - b.a).pow(2) + (a.b - b.b).pow(2))
    private fun plain(lab: List<Lab>) = lab.all { apart(it, lab[4]) < 12 }

    companion object { const val PLAIN = "plain"; const val HOLD_MS = 700L; const val WRONG_MS = 700L }
}

/** A move for someone who has never seen notation: which part, and where it goes as seen while holding the cube still. */
object Words {
    /** [part] is what to grab and [way] where it goes. */
    class Step(val part: String, val way: String, val twice: Boolean)
    private val WAYS = mapOf(
        "U" to ("Top" to "left"), "U'" to ("Top" to "right"), "D" to ("Bottom" to "right"), "D'" to ("Bottom" to "left"),
        "R" to ("Right side" to "up"), "R'" to ("Right side" to "down"), "L" to ("Left side" to "down"), "L'" to ("Left side" to "up"),
        "F" to ("Front" to "clockwise"), "F'" to ("Front" to "counterclockwise"), "B" to ("Back" to "rolls left"), "B'" to ("Back" to "rolls right"),   // "clockwise" would be the other way round for someone who looks at the back
    )
    fun of(move: String): Step { val twice = '2' in move; val (part, way) = WAYS.getValue(move.replace("2", "")); return Step(part, way, twice) }
}
