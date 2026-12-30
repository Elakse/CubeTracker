package com.elakse.cube.core

import java.security.SecureRandom

/**
 * Random-state scrambles: a uniformly random cube is solved with Kociemba's two-phase
 * algorithm and the solution is inverted. Tables take a moment, so build it off the main thread.
 */
class Solver {
    /** Corner and edge pieces: which piece is in each slot and how it is twisted. */
    class Pieces(
        val cp: IntArray = IntArray(8) { it }, val co: IntArray = IntArray(8),
        val ep: IntArray = IntArray(12) { it }, val eo: IntArray = IntArray(12),
    ) {
        fun times(b: Pieces) = Pieces(
            IntArray(8) { cp[b.cp[it]] }, IntArray(8) { (co[b.cp[it]] + b.co[it]) % 3 },
            IntArray(12) { ep[b.ep[it]] }, IntArray(12) { (eo[b.ep[it]] + b.eo[it]) % 2 },
        )
    }

    companion object {
        // Corners URF UFL ULB UBR DFR DLF DBL DRB, edges UR UF UL UB DR DF DL DB FR FL BL BR.
        private val CORNERS = listOf("U8 R0 F2", "U6 F0 L2", "U0 L0 B2", "U2 B0 R2", "D2 F8 R6", "D0 L8 F6", "D6 B8 L6", "D8 R8 B6")
            .map { c -> c.split(" ").map(Spot::index) }
        private val EDGES = listOf("U5 R1", "U7 F1", "U3 L1", "U1 B1", "D5 R7", "D1 F7", "D3 L7", "D7 B7", "F5 R3", "F3 L5", "B5 L3", "B3 R5")
            .map { e -> e.split(" ").map(Spot::index) }
        private const val FACES = "URFDLB"
        private val TILT = listOf("", "Rw", "Rw2", "Rw'", "Fw", "Fw'")
        private val SPIN = listOf("", "Uw", "Uw2", "Uw'")
        /** What a blindfolded scramble ends with (WCA 4b3a): the whole cube in one of its 24 positions, as the wide turns the official program writes. */
        fun orientation(random: SecureRandom = SecureRandom()) = listOf(TILT[random.nextInt(TILT.size)], SPIN[random.nextInt(SPIN.size)]).filter { it.isNotEmpty() }.joinToString(" ")
        private val NAMES = Array(18) { "${FACES[it / 3]}${arrayOf("", "2", "'")[it % 3]}" }

        fun read(cube: Cube): Pieces {
            val p = Pieces()
            for (slot in 0 until 8) {
                val shown = CORNERS[slot].map { cube.colour(it) }
                val twist = shown.indexOfFirst { it == Face.U || it == Face.D }
                val piece = CORNERS.indexOfFirst { home -> (0..2).all { Spot.all[home[it]].face == shown[(it + twist) % 3] } }
                p.cp[slot] = piece; p.co[slot] = twist
            }
            for (slot in 0 until 12) {
                val shown = EDGES[slot].map { cube.colour(it) }
                for (piece in 0 until 12) for (flip in 0..1)
                    if ((0..1).all { Spot.all[EDGES[piece][it]].face == shown[(it + flip) % 2] }) { p.ep[slot] = piece; p.eo[slot] = flip }
            }
            return p
        }

        /** Whether turning alone can solve it. A cube taken apart, or with one corner twisted by hand, may not be. */
        fun reachable(cube: Cube) = read(cube).let { it.co.sum() % 3 == 0 && it.eo.sum() % 2 == 0 && odd(it.cp) == odd(it.ep) }

        private fun choose(n: Int, k: Int): Int {
            if (k < 0 || k > n) return 0
            var r = 1
            for (i in 1..k) r = r * (n - k + i) / i
            return r
        }
        private fun rank(p: IntArray, from: Int, count: Int): Int {
            var r = 0
            for (i in 0 until count) {
                r *= count - i
                for (j in i + 1 until count) if (p[from + j] < p[from + i]) r++
            }
            return r
        }
        private fun unrank(rank: Int, count: Int): IntArray {
            var r = rank
            val digits = IntArray(count)
            for (i in count - 1 downTo 0) { digits[i] = r % (count - i); r /= count - i }
            val left = (0 until count).toMutableList()
            return IntArray(count) { left.removeAt(digits[it]) }
        }
        private fun odd(p: IntArray): Boolean {
            var swaps = 0
            for (i in p.indices) for (j in i + 1 until p.size) if (p[j] < p[i]) swaps++
            return swaps % 2 == 1
        }
        private fun twist(p: Pieces) = (0..6).fold(0) { a, i -> a * 3 + p.co[i] }
        private fun flip(p: Pieces) = (0..10).fold(0) { a, i -> a * 2 + p.eo[i] }
        /** Where the four middle-slice edges are, 0 when all are home. */
        private fun slice(p: Pieces): Int {
            var r = 0; var seen = 0
            for (slot in 11 downTo 0) if (p.ep[slot] >= 8) { seen++; r += choose(11 - slot, seen) }
            return r
        }
        private fun sliceCube(coordinate: Int): Pieces {
            val ep = IntArray(12) { -1 }
            var left = coordinate; var k = 4; var piece = 8
            for (slot in 0 until 12) {
                val c = choose(11 - slot, k)
                if (k > 0 && left >= c) { ep[slot] = piece++; left -= c; k-- }
            }
            var other = 0
            for (slot in 0 until 12) if (ep[slot] < 0) ep[slot] = other++
            return Pieces(ep = ep)
        }
    }

    private val moves: Array<Pieces> = Array(18) { read(Cube().apply(NAMES[it])) }
    private val phase2 = intArrayOf(0, 1, 2, 4, 7, 9, 10, 11, 13, 16)

    private fun table(size: Int, allowed: IntArray, make: (Int) -> Pieces, read: (Pieces) -> Int) =
        Array(size) { from -> val cube = make(from); IntArray(allowed.size) { read(cube.times(moves[allowed[it]])) } }

    private val every = IntArray(18) { it }
    private val twists = table(2187, every, { c ->
        var r = c; val co = IntArray(8)
        for (i in 6 downTo 0) { co[i] = r % 3; r /= 3 }
        co[7] = (3 - co.sum() % 3) % 3
        Pieces(co = co)
    }, ::twist)
    private val flips = table(2048, every, { c ->
        var r = c; val eo = IntArray(12)
        for (i in 10 downTo 0) { eo[i] = r % 2; r /= 2 }
        eo[11] = eo.sum() % 2
        Pieces(eo = eo)
    }, ::flip)
    private val slices = table(495, every, ::sliceCube, ::slice)
    private val corners = table(40320, phase2, { Pieces(cp = unrank(it, 8)) }, { rank(it.cp, 0, 8) })
    private val edges = table(40320, phase2, { Pieces(ep = unrank(it, 8) + intArrayOf(8, 9, 10, 11)) }, { rank(it.ep, 0, 8) })
    private val middles = table(24, phase2, { c -> Pieces(ep = IntArray(8) { it } + unrank(c, 4).map { it + 8 }.toIntArray()) }, { rank(it.ep, 8, 4) })

    /** Moves still needed for a pair of coordinates, ignoring everything else. */
    private fun distances(a: Array<IntArray>, b: Array<IntArray>): ByteArray {
        val far = ByteArray(a.size * b.size) { -1 }
        far[0] = 0
        var frontier = intArrayOf(0)
        var depth = 0
        while (frontier.isNotEmpty()) {
            depth++
            var next = IntArray(1024); var n = 0
            for (state in frontier) {
                val ra = a[state / b.size]; val rb = b[state % b.size]
                for (m in ra.indices) {
                    val to = ra[m] * b.size + rb[m]
                    if (far[to] < 0) { far[to] = depth.toByte(); if (n == next.size) next = next.copyOf(n * 2); next[n++] = to }
                }
            }
            frontier = next.copyOf(n)
        }
        return far
    }
    private val farTwist = distances(twists, slices)
    private val farFlip = distances(flips, slices)
    private val farCorner = distances(corners, middles)
    private val farEdge = distances(edges, middles)

    private inner class Search(val start: Pieces, val limit: Int) {
        val path = IntArray(40)
        var found: IntArray? = null
        private fun repeats(depth: Int, move: Int): Boolean {
            if (depth == 0) return false
            val last = path[depth - 1] / 3; val face = move / 3
            return face == last || face + 3 == last   // opposite faces only in one order
        }
        fun first(depth: Int, left: Int, t: Int, f: Int, s: Int): Boolean {
            if (left == 0) return t == 0 && f == 0 && s == 0 && second(depth)
            if (farTwist[t * 495 + s] > left || farFlip[f * 495 + s] > left) return false
            for (m in 0 until 18) {
                if (repeats(depth, m)) continue
                path[depth] = m
                if (first(depth + 1, left - 1, twists[t][m], flips[f][m], slices[s][m])) return true
            }
            return false
        }
        private fun second(depth: Int): Boolean {
            var cube = start
            for (i in 0 until depth) cube = cube.times(moves[path[i]])
            val c = rank(cube.cp, 0, 8); val e = rank(cube.ep, 0, 8); val m = rank(cube.ep, 8, 4)
            for (left in 0..minOf(10, limit - depth)) if (finish(depth, left, c, e, m)) return true
            return false
        }
        private fun finish(depth: Int, left: Int, c: Int, e: Int, s: Int): Boolean {
            if (left == 0) { if (c == 0 && e == 0 && s == 0) { found = path.copyOf(depth); return true }; return false }
            if (farCorner[c * 24 + s] > left || farEdge[e * 24 + s] > left) return false
            for (i in phase2.indices) {
                if (repeats(depth, phase2[i])) continue
                path[depth] = phase2[i]
                if (finish(depth + 1, left - 1, corners[c][i], edges[e][i], middles[s][i])) return true
            }
            return false
        }
    }

    private fun solve(cube: Pieces, limit: Int = 22): String {
        val search = Search(cube, limit)
        for (depth in 0..20) if (search.first(0, depth, twist(cube), flip(cube), slice(cube))) break
        return checkNotNull(search.found) { "No solution within $limit moves" }.joinToString(" ") { NAMES[it] }
    }

    fun solve(cube: Cube) = solve(read(cube))

    /** A scramble for a uniformly random cube, leaving out the solved one and those a single turn away from it (WCA 4b3b). */
    fun scramble(random: SecureRandom = SecureRandom()): String {
        while (true) solve(state(random)).let { solution -> if (Alg.tokens(solution).size > 1) return Alg.inverse(solution) }
    }

    /** Any reachable cube, all equally likely. */
    private fun state(random: SecureRandom): Pieces {
        val cp = (0 until 8).shuffled(random).toIntArray()
        val ep = (0 until 12).shuffled(random).toIntArray()
        if (odd(cp) != odd(ep)) { val t = ep[0]; ep[0] = ep[1]; ep[1] = t }
        val co = IntArray(8) { random.nextInt(3) }.also { it[7] = (3 - it.take(7).sum() % 3) % 3 }
        val eo = IntArray(12) { random.nextInt(2) }.also { it[11] = it.take(11).sum() % 2 }
        return Pieces(cp, co, ep, eo)
    }
}
