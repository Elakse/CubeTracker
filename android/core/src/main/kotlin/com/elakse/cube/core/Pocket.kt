package com.elakse.cube.core

import java.security.SecureRandom
import java.util.Random

/**
 * 2x2 scrambles by the WCA's rules: every state equally likely, none solvable in fewer than four turns. The corner at
 * the back, bottom and left never moves, so U, R and F reach all 3,674,160 states. How far each one is from solved is
 * worked out once, and scrambles always have eleven turns, so their length never tells an easy state from a hard one.
 * The web's is `scramble-2x2.js`.
 */
class Pocket {
    /** For each quarter turn, which corner arrives at each place and how much it twists. */
    private class Quarter(val from: IntArray, val twist: IntArray)
    private val quarters = listOf(
        Quarter(intArrayOf(3, 0, 1, 2, 4, 5, 6), intArrayOf(0, 0, 0, 0, 0, 0, 0)),
        Quarter(intArrayOf(4, 1, 2, 0, 6, 5, 3), intArrayOf(2, 0, 0, 1, 1, 0, 2)),
        Quarter(intArrayOf(1, 5, 2, 3, 0, 4, 6), intArrayOf(1, 2, 0, 0, 2, 1, 0)),
    )
    private val order = quarters.map { q -> IntArray(PERMUTATIONS) { r -> val p = unrank(r); rank(IntArray(7) { p[q.from[it]] }) } }
    private val twist = quarters.map { q -> IntArray(TWISTS) { r -> val t = untwist(r); packed(IntArray(7) { (t[q.from[it]] + q.twist[it]) % 3 }) } }
    private val far = ByteArray(PERMUTATIONS * TWISTS) { -1 }

    init {
        far[0] = 0
        var depth = 0; var found = 1
        while (found > 0) {
            found = 0
            for (state in far.indices) if (far[state].toInt() == depth) for (face in 0..2) {
                var next = state
                repeat(3) { next = turn(next, face); if (far[next] < 0) { far[next] = (depth + 1).toByte(); found++ } }
            }
            depth++
        }
    }

    private fun rank(p: IntArray): Int { var r = 0; for (i in 0..6) { var smaller = 0; for (j in i + 1..6) if (p[j] < p[i]) smaller++; r = r * (7 - i) + smaller }; return r }
    private fun unrank(rank: Int): IntArray {
        var r = rank; val digits = IntArray(7); val left = (0..6).toMutableList()
        for (i in 1..7) { digits[7 - i] = r % i; r /= i }
        return IntArray(7) { left.removeAt(digits[it]) }
    }
    /** The seventh twist follows from the other six. */
    private fun packed(t: IntArray): Int { var r = 0; for (i in 0..5) r = r * 3 + t[i]; return r }
    private fun untwist(rank: Int): IntArray { var r = rank; val t = IntArray(7); for (i in 5 downTo 0) { t[i] = r % 3; r /= 3 }; t[6] = (18 - t.sum()) % 3; return t }
    private fun turn(state: Int, face: Int) = order[face][state / TWISTS] * TWISTS + twist[face][state % TWISTS]

    /** Looks for exactly [left] turns from this state to solved, never two in a row of one face. They are written from the last one back, each undone: the scramble. */
    private fun way(state: Int, left: Int, last: Int, random: Random, out: MutableList<String>): Boolean {
        if (left == 0) return state == 0
        val first = random.nextInt(9)
        for (k in 0..8) {
            val move = (first + k * 4) % 9; val face = move / 3
            if (face == last) continue
            var next = state; repeat(move % 3 + 1) { next = turn(next, face) }
            if (far[next] > left - 1 || !way(next, left - 1, face, random, out)) continue
            out += "URF"[face] + UNDONE[move % 3]
            return true
        }
        return false
    }

    fun scramble(random: Random = SecureRandom()): String {
        var state: Int
        do state = random.nextInt(far.size) while (far[state] < MIN_TURNS)
        var length = LENGTH
        while (true) { val out = ArrayList<String>(); if (way(state, length++, -1, random, out)) return out.joinToString(" ") }
    }

    /** How many states there are at each distance from solved. */
    internal fun census(): List<Int> = IntArray(12).also { for (d in far) it[d.toInt()]++ }.toList()

    private companion object { const val PERMUTATIONS = 5040; const val TWISTS = 729; const val MIN_TURNS = 4; const val LENGTH = 11; val UNDONE = listOf("'", "2", "") }
}
