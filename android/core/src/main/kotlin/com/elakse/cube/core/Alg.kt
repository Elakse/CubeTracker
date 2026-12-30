package com.elakse.cube.core

import kotlin.random.Random

/** Notation: reading it, inverting it, and turning any algorithm into a scramble a person can follow. */
object Alg {
    private val TOKEN = Regex("([URFDLB]w?|[urfdlbMESxyz])(2'?|')?")

    fun tokens(alg: String?): List<String> {
        if (alg.isNullOrBlank() || alg.trim() == "N/A") return emptyList()
        return alg.trim().replace('’', '\'').replace('′', '\'').split(Regex("\\s+")).map {
            require(TOKEN.matches(it)) { "Unsupported move: $it" }
            it.replace("2'", "2")
        }
    }

    fun valid(alg: String) = runCatching { tokens(alg) }.isSuccess
    private fun join(vararg parts: String) = parts.filter { it.isNotEmpty() }.joinToString(" ")
    private fun modifier(token: String) = if ('2' in token) "2" else if ('\'' in token) "'" else ""
    private fun flipped(m: String) = when (m) { "2" -> "2"; "'" -> ""; else -> "'" }

    fun inverse(alg: String) = tokens(alg).reversed().joinToString(" ") {
        if ('2' in it) it else if (it.endsWith("'")) it.dropLast(1) else "$it'"
    }

    /** The turns that make [scramble] on a cube already held as [hold] says, as they are seen from there. */
    fun held(scramble: String, hold: String): List<String> = runCatching { tokens(if (hold.isEmpty()) scramble else normalize(inverse(hold) + " " + scramble)) }.getOrElse { emptyList() }

    // Which slice a rotated slice axis becomes, and whether its direction flips.
    private val SLICE_AS = mapOf(
        Face.L to ("M" to false), Face.R to ("M" to true), Face.D to ("E" to false),
        Face.U to ("E" to true), Face.F to ("S" to false), Face.B to ("S" to true),
    )

    /** The same sequence with whole-cube rotations folded into the moves that follow them. */
    fun normalize(alg: String): String {
        var basis = listOf(V3(1, 0, 0), V3(0, 1, 0), V3(0, 0, 1))
        fun unrotate(v: V3) = V3(basis[0] dot v, basis[1] dot v, basis[2] dot v)
        val out = mutableListOf<String>()
        for (token in tokens(alg)) {
            val turn = Turn.of(token)
            val mod = modifier(token)
            when (turn.key) {
                in Turn.ROTATIONS -> basis = basis.map { it.turned(turn.axis, -turn.quarters) }
                in Turn.SLICES -> {
                    val (name, flip) = SLICE_AS.getValue(Face.at(unrotate(turn.axis)))
                    out += name + if (flip) flipped(mod) else mod
                }
                else -> {
                    val face = Face.at(unrotate(turn.axis)).name
                    val wide = turn.key[0].isLowerCase() || turn.key.endsWith("w")
                    out += (if (wide) face.lowercase() else face) + mod
                }
            }
        }
        return out.joinToString(" ")
    }

    // Each wide or slice turn as outer turns plus the rotation it leaves behind.
    private val PLAIN = mapOf(
        "M" to "R L' x'", "E" to "U D' y'", "S" to "F' B z",
        "R" to "L x", "L" to "R x'", "U" to "D y", "D" to "U y'", "F" to "B z", "B" to "F z'",
    )

    private fun expand(token: String): String {
        val key = Turn.of(token).key
        val wide = key.endsWith("w") || key[0] in "udfblr"
        if (!wide && key !in Turn.SLICES) return token
        val base = PLAIN.getValue(if (wide) key.take(1).uppercase() else key)
        val all = if ('2' in token) "$base $base" else base
        return if ('\'' in token) inverse(all) else all
    }

    /** Outer face turns only; drops a net whole-cube turn at the end. */
    fun plain(alg: String) = normalize(tokens(alg).joinToString(" ") { expand(it) })

    /** Merges neighbouring turns of the same face. */
    fun collapse(alg: String): String {
        val out = mutableListOf<String>()
        fun quarters(t: String) = if ('2' in t) 2 else if ('\'' in t) 3 else 1
        for (token in tokens(alg)) {
            val face = Turn.of(token).key
            val last = out.lastOrNull()
            if (last != null && Turn.of(last).key == face) {
                out.removeAt(out.lastIndex)
                when ((quarters(last) + quarters(token)) % 4) { 1 -> out += face; 2 -> out += "${face}2"; 3 -> out += "$face'" }
            } else out += token
        }
        return out.joinToString(" ")
    }

    /** The 24 ways to hold a cube, by what its centres show. */
    private val HOLDS: Map<String, String> = buildMap {
        for (tilt in listOf("", "x", "x2", "x'", "z", "z'")) for (spin in listOf("", "y", "y2", "y'")) {
            val seq = join(tilt, spin)
            putIfAbsent(Cube().apply(seq).centres(), seq)
        }
    }

    private fun orientation(alg: String) = HOLDS[Cube().apply(normalize(alg)).centres()].orEmpty()

    /** The scramble that produces the case [alg] solves, white up and green front. */
    fun setup(alg: String) = collapse(plain(join(inverse(normalize(alg)), orientation(alg))))

    /** Whole-cube turn needed before [alg] so it solves its own [setup]. Usually empty. */
    fun hold(alg: String) = inverse(orientation(alg))

    private val AUF = listOf("", "U", "U2", "U'")
    private val VIEWS = listOf("", "y", "y2", "y'")

    /** What to do before [alg] so it solves [setup], or null when it cannot solve that case. */
    fun solvesCase(alg: String, setup: String): String? {
        val moves = join(hold(alg), normalize(alg))
        for (view in VIEWS) for (before in AUF) {
            val start = Cube().apply(join(setup, view, before, moves))
            for (after in AUF) if (start.copy().apply(after).solved) return join(view, before)
        }
        return null
    }

    /** A fresh scramble for the same case: random adjustments, seen from a random side. */
    fun training(alg: String, random: Random = Random): String {
        val base = join(AUF.random(random), setup(alg), AUF.random(random))
        val view = VIEWS.random(random)
        return collapse(plain(if (view.isEmpty()) base else join(view, base, inverse(view))))
    }
}
