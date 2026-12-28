package com.elakse.cube.core

/**
 * How a virtual solve was turned: the hold it started in, how many whole-cube turns came before the
 * clock, and each move with its time. [text] is "x2|1|y:0 R:0 U':140", small enough to keep by the thousand.
 */
class Replay(val orientation: String, val inspection: Int, val moves: List<String>, val at: List<Int>) {
    val text: String get() = "$orientation|$inspection|" + moves.indices.joinToString(" ") { "${moves[it]}:${at[it]}" }

    /** As the web app stores it. */
    fun map(): Map<String, Any?> = buildMap {
        put("version", 1); if (orientation.isNotEmpty()) put("orientation", orientation); put("inspectionCount", inspection)
        put("moves", moves.indices.map { mapOf("move" to moves[it], "atMs" to at[it]) })
    }

    companion object {
        fun of(text: String): Replay {
            val (orientation, inspection, moves) = text.split('|', limit = 3)
            val events = moves.split(' ').filter { it.isNotEmpty() }
            return Replay(orientation, inspection.toInt(), events.map { it.substringBefore(':') }, events.map { it.substringAfter(':').toInt() })
        }
        /** Null when the web app's record has no usable moves. */
        fun read(j: Json): Replay? = j["moves"].list.takeIf { it.isNotEmpty() }?.let { events -> Replay(j["orientation"].text, j["inspectionCount"].int, events.map { it["move"].text }, events.map { it["atMs"].int }) }
    }
}

/**
 * One solve of the virtual cube. It opens scrambled and held as [orientation] says; the first turn
 * starts the clock and the last one stops it. Follows the web app's rules (docs/virtual-solves.md there).
 */
class VirtualAttempt(val scramble: String, val orientation: String) {
    val cube = Cube().apply(scramble).apply(orientation)
    var startedAt: Long? = null; private set
    /** Set by the turn that solves it. */
    var rawMs: Int? = null; private set
    val running get() = startedAt != null && rawMs == null
    private val moves = ArrayList<String>(); private val at = ArrayList<Int>()

    /** Makes a turn. [began] is when the finger started it, which is when the clock starts for the first one. */
    fun turn(move: String, began: Long, now: Long) {
        if (rawMs != null) return
        cube.turn(Turn.of(move))
        val start = startedAt ?: began.also { startedAt = it }
        val time = if (moves.isEmpty()) 0 else (now - start).toInt().coerceIn(at.last(), Times.MAX_MS)
        moves += move; at += time
        if (cube.solved) rawMs = (now - start).toInt().coerceIn(maxOf(1, time), Times.MAX_MS)
    }

    fun replay() = Replay(orientation, 0, moves.toList(), at.toList())
}

/** A layer being dragged: which one, and which way round counts as forward. */
class Grip(private val axis: V3, private val layer: Int) {
    private val face = Face.at(axis * (if (layer == 0) 1 else layer))
    /** The turn made by dragging forward one quarter. */
    val forward: String = when {
        layer == 0 -> SLICES[face] ?: (SLICES.getValue(Face.at(-axis)).let { if (it.endsWith("'")) it.dropLast(1) else "$it'" })
        layer > 0 -> "$face'"
        else -> "$face"
    }
    /** The notation for [quarters] quarter turns forward, or null when the layer comes back to where it was. */
    fun move(quarters: Int): String? = when (((quarters % 4) + 4) % 4) {
        1 -> forward
        2 -> forward.removeSuffix("'") + "2"
        3 -> if (forward.endsWith("'")) forward.dropLast(1) else "$forward'"
        else -> null
    }

    companion object {
        // Turning forward goes counter-clockwise around the axis; each slice is named after one face.
        private val SLICES = mapOf(Face.L to "M'", Face.D to "E'", Face.F to "S'")
        /** The layer that carries [spot] when its sticker is pushed towards [way], one of the four directions along its face. */
        fun of(spot: Spot, way: V3): Grip { val axis = spot.face.normal cross way; return Grip(axis, spot.cubie dot axis) }
    }
}
