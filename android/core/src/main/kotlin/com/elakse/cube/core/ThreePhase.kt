package com.elakse.cube.core

import java.security.SecureRandom
import java.util.Random

/**
 * Random-state 4x4 scrambles: Tsai's reduction in three phases, then a 3x3 for [solver]. A Kotlin port of Chen Shuang's
 * TPR-4x4x4-Solver (https://github.com/cs0x7f/TPR-4x4x4-Solver), the solver behind the WCA's own scrambles, used under
 * its MIT licence (resources/cube/threephase-LICENSE.txt). The web's is `vendor/threephase.js`, with the same names, so
 * a change to one is easy to follow in the other. Its tables take a second or two to build and about 20 MB.
 */
class ThreePhase(private val solver: Solver) {
    /** A whole cube: what each centre shows, and which wing and corner is in each place. */
    internal class State(
        val ct: IntArray = IntArray(24) { CENTRES[it] shr 4 }, val ep: IntArray = IntArray(24) { it },
        val cp: IntArray = IntArray(8) { it }, val co: IntArray = IntArray(8),
    ) {
        fun copy() = State(ct.copyOf(), ep.copyOf(), cp.copyOf(), co.copyOf())
        fun move(m: Int): State {
            cycle(ct, CENTRE_CYCLES, m); cycle(ep, EDGE_CYCLES, m)
            val face = m / 3 % 6; val places = CORNER_CYCLES[face]; val twist = CORNER_TWISTS[face]
            repeat(m % 3 + 1) {
                val p = IntArray(4) { cp[places[it]] }; val o = IntArray(4) { co[places[it]] }
                for (k in 0..3) { val to = places[(k + 1) % 4]; cp[to] = p[k]; co[to] = (o[k] + twist[k]) % 3 }
            }
            return this
        }
        /** The 96 stickers, in the order of [Cube.colours]. */
        fun colours(): List<Face> {
            val f = IntArray(96)
            CENTRES.forEachIndexed { i, at -> f[at] = ct[i] }
            EDGES.forEachIndexed { i, at -> for (k in 0..1) f[at[k]] = EDGES[ep[i]][k] shr 4 }
            CORNERS.forEachIndexed { i, at -> for (n in 0..2) f[at[(n + co[i]) % 3]] = CORNERS[cp[i]][n] shr 4 }
            return f.map { Face.entries[it] }
        }
        /** Once reduced, the 3x3 that it is. It may have ended up held any way round, so each colour is named after the side its centre is on. */
        fun reduced(): Cube { val big = colours(); val side = Face.entries.associateBy { big[it.ordinal * 16 + 5] }; return Cube.of(List(54) { side.getValue(big[it / 9 * 16 + KEEP[it % 9]]) }) }
    }

    /** Any state, all equally likely. */
    internal fun state(random: Random): State {
        val s = State()
        fun shuffle(a: IntArray) { for (i in 0 until a.lastIndex) { val t = i + random.nextInt(a.size - i); val v = a[i]; a[i] = a[t]; a[t] = v } }
        shuffle(s.ct); shuffle(s.ep); shuffle(s.cp)
        for (i in 0..6) s.co[i] = random.nextInt(3)
        s.co[7] = (15 - s.co.take(7).sum()) % 3
        return s
    }

    fun scramble(random: Random = SecureRandom()): String = Alg.collapse(scrambleFor(state(random)))

    // ---- The 48 ways to look at a cube, mirrors included, one step at a time ----
    private fun look(ct: IntArray, r: Int) {
        when (r) {
            0 -> { centres(ct, UX2); centres(ct, DX2) }
            1 -> { centres(ct, RX1); centres(ct, LX3) }
            2 -> { swap(ct, 0, 3, 1, 2, 1); swap(ct, 8, 11, 9, 10, 1); swap(ct, 4, 7, 5, 6, 1); swap(ct, 12, 15, 13, 14, 1); swap(ct, 16, 19, 21, 22, 1); swap(ct, 17, 18, 20, 23, 1) }
            else -> { centres(ct, UX1); centres(ct, DX3); centres(ct, FX1); centres(ct, BX3) }
        }
    }
    private fun nextLook(ct: IntArray, j: Int) { look(ct, 0); if (j % 2 == 1) look(ct, 1); if (j % 8 == 7) look(ct, 2); if (j % 16 == 15) look(ct, 3) }
    private fun centres(ct: IntArray, m: Int) = cycle(ct, CENTRE_CYCLES, m)

    // ---- Phase 1: one pair of opposite colours to its pair of faces ----
    private val turned1 = IntArray(N1 * 36); private val far1 = ByteArray(N1) { -1 }; private val raw2sym1 = IntArray(RAW1) { -1 }
    private val symmult = Array(48) { IntArray(48) }; private val symmove = Array(48) { IntArray(36) }; private val syminv = IntArray(48); private val finish = IntArray(48)
    private fun choose(ct: IntArray, index: Int) { var idx = index; var r = 8; for (i in 23 downTo 0) { ct[i] = 0; if (idx >= CNK[i][r]) { idx -= CNK[i][r--]; ct[i] = 1 } } }
    private fun chosen(ct: IntArray): Int { var idx = 0; var r = 8; for (i in 23 downTo 0) if (ct[i] == 1) idx += CNK[i][r--]; return idx }

    init {
        val home = IntArray(24) { it }; val c = home.copyOf(); val d = home.copyOf()
        for (i in 0..47) {
            for (j in 0..47) { for (k in 0..47) { if (c.contentEquals(d)) { symmult[i][j] = k; if (k == 0) syminv[i] = j }; nextLook(d, k) }; nextLook(c, j) }
            nextLook(c, i)
        }
        val after = List(36) { m -> home.copyOf().also { centres(it, m) } }
        for (i in 0..47) {
            val held = home.copyOf(); for (j in 0 until syminv[i]) nextLook(held, j)
            for (m in 0..35) { val ct = held.copyOf(); centres(ct, m); for (j in 0 until i) nextLook(ct, j); symmove[i][m] = after.indexOfFirst { it.contentEquals(ct) } }
        }
        val ct = IntArray(24); choose(ct, 0)
        for (i in 0..47) { finish[syminv[i]] = chosen(ct); nextLook(ct, i) }
        val raws = IntArray(N1); var count = 0
        for (i in 0 until RAW1) if (raw2sym1[i] == -1) { choose(ct, i); for (j in 0..47) { raw2sym1[chosen(ct)] = count shl 6 or syminv[j]; nextLook(ct, j) }; raws[count++] = i }
        val moved = IntArray(24)
        for (i in 0 until N1) { choose(ct, raws[i]); for (m in 0..35) { ct.copyInto(moved); centres(moved, m); turned1[i * 36 + m] = raw2sym1[chosen(moved)] } }
        spread(far1, intArrayOf(0), 27) { i, m -> turned1[i * 36 + m] ushr 6 }
    }
    /** Fills in how many of the first [moves] moves each state is from the nearest of [from]. */
    private inline fun spread(far: ByteArray, from: IntArray, moves: Int, turn: (Int, Int) -> Int) {
        for (i in from) far[i] = 0
        var depth = 0; var done = from.size
        while (done < far.size) { for (i in far.indices) if (far[i].toInt() == depth) for (m in 0 until moves) { val to = turn(i, m); if (far[to] < 0) { far[to] = (depth + 1).toByte(); done++ } }; depth++ }
    }

    // ---- Phase 2: the other two pairs to their faces, that first pair halved, and the edges left with the right parity ----
    private val ct2 = IntArray(16); private val rl2 = IntArray(8); private var parity2 = 0
    private val rlTurned = IntArray(70 * 28); private val ctTurned = IntArray(N2 * 28); private val far2 = ByteArray(N2 * 70) { -1 }
    private fun half(a: IntArray): Int { var idx = 0; var r = 4; for (i in 6 downTo 0) if (a[i] != a[7]) idx += CNK[i][r--]; return idx }
    private fun halved(a: IntArray, index: Int) { var idx = index; var r = 4; a[7] = 0; for (i in 6 downTo 0) if (idx >= CNK[i][r]) { idx -= CNK[i][r--]; a[i] = 1 } else a[i] = 0 }
    private fun rl2() = half(rl2) * 2 + parity2
    private fun setRl2(idx: Int) { parity2 = idx and 1; halved(rl2, idx ushr 1) }
    private fun ct2(): Int { var idx = 0; var r = 8; for (i in 14 downTo 0) if (ct2[i] != ct2[15]) idx += CNK[i][r--]; return idx }
    private fun setCt2(index: Int) { var idx = index; var r = 8; ct2[15] = 0; for (i in 14 downTo 0) if (idx >= CNK[i][r]) { idx -= CNK[i][r--]; ct2[i] = 1 } else ct2[i] = 0 }
    private fun move2(m: Int) { if (m == 21 || m == 23 || m == 30 || m == 32) parity2 = parity2 xor 1; for (c in CYCLES2[m / 3]) swap(if (c[0] == 0) ct2 else rl2, c[1], c[2], c[3], c[4], m % 3) }

    init {
        for (i in 0 until 70) for (m in 0 until 28) { setRl2(i); move2(MOVES2[m]); rlTurned[i * 28 + m] = rl2() }
        for (i in 0 until N2) for (m in 0 until 28) { setCt2(i); move2(MOVES2[m]); ctTurned[i * 28 + m] = ct2() }
        spread(far2, intArrayOf(0, 18, 28, 46, 54, 56), 23) { i, m -> ctTurned[i / 70 * 28 + m] * 70 + rlTurned[i % 70 * 28 + m] }
    }

    // ---- Phase 3, centres: every face a single colour ----
    private val ctTurned3 = IntArray(N3 * 20); private val far3 = ByteArray(N3) { -1 }; private val rlIndex = IntArray(70)
    private val ud3 = IntArray(8); private val rl3 = IntArray(8); private val fb3 = IntArray(8); private var parity3 = 0
    private fun ct3(): Int {
        var r = 4; var idx = 0; val check = fb3[7] xor ud3[7]
        for (i in 7 downTo 0) if (rl3[i] != check) idx += CNK[i][r--]
        return parity3 + 2 * ((half(ud3) * 35 + half(fb3)) * 12 + rlIndex[idx])
    }
    private fun setCt3(index: Int) {
        parity3 = index and 1; val idx = index ushr 1; var rl = RL_STATES[idx % 12]; var r = 4
        for (i in 7 downTo 0) { rl3[i] = 0; if (rl >= CNK[i][r]) { rl -= CNK[i][r--]; rl3[i] = 1 } }
        halved(fb3, idx / 12 % 35); halved(ud3, idx / 12 / 35)
    }
    private fun move3(i: Int) {
        if (i >= 14) parity3 = parity3 xor 1
        when {
            i < 3 -> swap(ud3, 0, 1, 2, 3, i)
            i == 3 -> swap(rl3, 0, 1, 2, 3, 1)
            i < 7 -> swap(fb3, 0, 1, 2, 3, (i - 1) % 3)
            i < 10 -> swap(ud3, 4, 5, 6, 7, (i - 1) % 3)
            i == 10 -> swap(rl3, 4, 5, 6, 7, 1)
            i < 14 -> swap(fb3, 4, 5, 6, 7, (i + 1) % 3)
            i == 14 -> { swap(ud3, 0, 1, 2, 3, 1); swap(rl3, 0, 5, 4, 1, 1); swap(fb3, 0, 5, 4, 1, 1) }
            i == 15 -> { swap(rl3, 0, 1, 2, 3, 1); swap(fb3, 1, 4, 7, 2, 1); swap(ud3, 1, 6, 5, 2, 1) }
            i == 16 -> { swap(fb3, 0, 1, 2, 3, 1); swap(ud3, 3, 2, 5, 4, 1); swap(rl3, 0, 3, 6, 5, 1) }
            i == 17 -> { swap(ud3, 4, 5, 6, 7, 1); swap(rl3, 3, 2, 7, 6, 1); swap(fb3, 3, 2, 7, 6, 1) }
            i == 18 -> { swap(rl3, 4, 5, 6, 7, 1); swap(fb3, 0, 3, 6, 5, 1); swap(ud3, 0, 3, 4, 7, 1) }
            else -> { swap(fb3, 4, 5, 6, 7, 1); swap(ud3, 0, 7, 6, 1, 1); swap(rl3, 1, 4, 7, 2, 1) }
        }
    }
    init {
        RL_STATES.forEachIndexed { i, raw -> rlIndex[raw] = i }
        for (i in 0 until N3) for (m in 0 until 20) { setCt3(i); move3(m); ctTurned3[i * 20 + m] = ct3() }
        spread(far3, intArrayOf(0), 17) { i, m -> ctTurned3[i * 20 + m] }
    }
    private fun centres3(ct: IntArray, crossed: Int): Int {
        val a = ct[0] % 3; val b = ct[8] % 3; val c = ct[16] % 3; val parity = if ((a > b) != (b > c) != (a > c)) 0 else 1
        for (i in 0..7) { ud3[i] = ct[i] / 3 xor 1; fb3[i] = ct[i + 8] / 3 xor 1; rl3[i] = ct[i + 16] / 3 xor 1 xor parity }
        parity3 = parity xor crossed
        return ct3()
    }

    // ---- Phase 3, edges: every wing beside its partner. Distances modulo 3, two bits each ----
    private val farE = IntArray(STATES / 16) { -1 }; private val sym2rawE = IntArray(SYMS); private val symStateE = IntArray(SYMS); private val raw2symE = IntArray(11880) { -1 }
    private val turnE = Array(160) { IntArray(12) }; private val turnO = Array(160) { IntArray(12) }
    private fun farAt(i: Int) = farE[i shr 4] shr ((i and 15) shl 1) and 3
    private fun setFar(i: Int, value: Int) { farE[i shr 4] = farE[i shr 4] xor ((3 xor value) shl ((i and 15) shl 1)) }

    private inner class Edges {
        val edge = IntArray(12); val other = IntArray(12); val temp = IntArray(12); var standard = true
        fun copy(e: Edges) { e.edge.copyInto(edge); e.other.copyInto(other); standard = e.standard }
        fun std() {
            for (i in 0..11) temp[other[i]] = i
            for (i in 0..11) { edge[i] = temp[edge[i]]; other[i] = i }
            standard = true
        }
        fun get(end: Int): Int {
            if (!standard) std()
            var idx = 0; var used = 0
            for (i in 0 until end) { val v = edge[i]; idx = idx * (12 - i) + v - Integer.bitCount(used and ((1 shl v) - 1)); used = used or (1 shl v) }
            return idx
        }
        fun set(index: Int) {
            var idx = index; val left = IntArray(12) { it }; var parity = 0
            for (i in 0..10) { val p = FACT[11 - i]; val v = idx / p; idx -= v * p; parity = parity xor v; edge[i] = left[v]; for (k in v until 11 - i) left[k] = left[k + 1] }
            if (parity and 1 == 0) edge[11] = left[0] else { edge[11] = edge[10]; edge[10] = left[0] }
            for (i in 0..11) other[i] = i
            standard = true
        }
        /** Reads the wings of a whole cube: each one is named by the place of its partner. */
        fun read(ep: IntArray): Int {
            var parity = 1
            for (i in 0..11) { temp[i] = i; edge[i] = ep[WINGS[i] + 12] % 12 }
            for (i in 0..11) while (edge[i] != i) { val t = edge[i]; edge[i] = edge[t]; edge[t] = t; val s = temp[i]; temp[i] = temp[t]; temp[t] = s; parity = parity xor 1 }
            for (i in 0..11) edge[i] = temp[ep[WINGS[i]] % 12]
            // The names are read into place already: the partners start square.
            for (i in 0..11) other[i] = i
            standard = true
            return parity
        }
        fun move(m: Int) {
            val (face, key) = KINDS3[m]; val (a, b, c, d) = FACE_CYCLES3[face]
            standard = false
            swap(edge, a, b, c, d, key); swap(other, a, b, c, d, key)
            if (m >= 14) { val (w, x, y, z) = INNER3[face]; var t = edge[w]; edge[w] = edge[x]; edge[x] = t; t = other[y]; other[y] = other[z]; other[z] = t }
        }
        private fun cross(x: Int, y: Int) { val t = edge[x]; edge[x] = other[y]; other[y] = t }
        private fun round(a: Int, b: Int, c: Int, d: Int) { val t = other[d]; other[d] = edge[c]; edge[c] = other[b]; other[b] = edge[a]; edge[a] = t }
        fun look(r: Int) {
            standard = false
            when (r) {
                0 -> { move(14); move(17) }
                1 -> { round(11, 5, 10, 6); round(5, 10, 6, 11); round(1, 2, 3, 0); round(4, 9, 7, 8); round(8, 4, 9, 7); round(0, 1, 2, 3) }
                else -> { cross(4, 5); cross(5, 4); cross(11, 8); cross(8, 11); cross(7, 6); cross(6, 7); cross(9, 10); cross(10, 9); cross(1, 1); cross(0, 0); cross(3, 3); cross(2, 2) }
            }
        }
        fun turn(times: Int) { var r = times; while (r >= 2) { r -= 2; look(1); look(2) }; if (r > 0) look(0) }
        fun state(): Int { val sym = raw2symE[get(4)]; turn(sym and 7); return (sym shr 3) * RAWS + get(10) % RAWS }
        fun setState(i: Int) = set(sym2rawE[i / RAWS] * RAWS + i % RAWS)
    }
    /** The coordinate a state would have after a move and a way of looking at it, without making either. */
    private fun after(edge: IntArray, mr: Int, end: Int): Int {
        val other = turnO[mr]; val from = turnE[mr]; var idx = 0; var used = 0
        for (i in 0 until end) { val v = other[edge[from[i]]]; idx = idx * (12 - i) + v - Integer.bitCount(used and ((1 shl v) - 1)); used = used or (1 shl v) }
        return idx
    }
    private fun neighbour(edge: IntArray, m: Int): Int { val sym = raw2symE[after(edge, m shl 3, 4)]; return (sym shr 3) * RAWS + after(edge, m shl 3 or (sym and 7), 10) % RAWS }

    init {
        val e = Edges(); val f = Edges(); val g = Edges()
        for (m in 0 until 20) for (r in 0..7) { e.set(0); e.move(m); e.turn(r); e.edge.copyInto(turnE[m shl 3 or r]); e.std(); e.temp.copyInto(turnO[m shl 3 or r]) }
        var count = 0
        for (i in 0 until 11880) if (raw2symE[i] == -1) {
            e.set(i * FACT[8])
            for (j in 0..7) { val idx = e.get(4); if (idx == i) symStateE[count] = symStateE[count] or (1 shl j); raw2symE[idx] = count shl 3 or SYMINV_E[j]; e.look(0); if (j % 2 == 1) { e.look(1); e.look(2) } }
            sym2rawE[count++] = i
        }
        setFar(0, 0)
        for (depth in 0 until DEEP - 1) {
            val now = depth % 3; val next = (depth + 1) % 3
            for (block in 0 until STATES step 16) {
                var word = farE[block shr 4]
                if (word == -1) continue
                for (i in block until block + 16) {
                    val here = word and 3; word = word shr 2
                    if (here != now) continue
                    e.setState(i)
                    for (m in 0 until 17) {
                        val sym = raw2symE[after(e.edge, m shl 3, 4)]; val base = (sym shr 3) * RAWS; val to = base + after(e.edge, m shl 3 or (sym and 7), 10) % RAWS
                        if (farAt(to) != 3) continue
                        setFar(to, next)
                        var twins = symStateE[sym shr 3]
                        if (twins == 1) continue
                        f.copy(e); f.move(m); f.turn(sym and 7)
                        var j = 1; twins = twins shr 1
                        while (twins != 0) { if (twins and 1 == 1) { g.copy(f); g.turn(j); val twin = base + g.get(10) % RAWS; if (farAt(twin) == 3) setFar(twin, next) }; twins = twins shr 1; j++ }
                    }
                }
            }
        }
    }
    private fun near(i: Int, last: Int): Int { val d = farAt(i); return if (d == 3) DEEP else (d - last + 16) % 3 + last - 1 }
    private fun distance(state: Int): Int {
        var i = state; var depth = 0; var d = farAt(i); val e = Edges()
        if (d == 3) return DEEP
        while (i != 0) { d = if (d == 0) 2 else d - 1; e.setState(i); for (m in 0 until 17) { val to = neighbour(e.edge, m); if (farAt(to) == d) { depth++; i = to; break } } }
        return depth
    }

    // ---- The search ----
    private class First(val moves: List<Int>, val extra: Boolean, val sym: Int, val length: Int, val ct: Int, val rl: Int, val value: Int)
    private class Second(val first: First, val moves: List<Int>, val cube: State, val ct: Int, val edge: Int, val far: Int, val length: Int, val value: Int)

    /** The moves that solve [start]: after the first phase they are written as seen from another side. */
    private inner class Search(val start: State) {
        private val made1 = IntArray(20); private val made2 = IntArray(20); private val made3 = IntArray(30)
        private val firsts = ArrayList<First>(PHASE1_SOLUTIONS); private val seconds = ArrayList<Second>(PHASE2_SOLUTIONS)
        private var length = 0
        private val startParity = odd(start.ep)
        private lateinit var from: First
        private val e12 = Edges()

        private fun first(ct: Int, sym: Int, left: Int, last: Int, depth: Int): Boolean {
            if (ct == 0 && left < 5) return left == 0 && endFirst(sym)
            for (axis in 0 until 27 step 3) {
                if (axis == last || axis == last - 9 || axis == last - 18) continue
                for (power in 0..2) {
                    val m = axis + power; val to = turned1[ct * 36 + symmove[sym][m]]; val far = far1[to ushr 6]
                    if (far >= left) { if (far > left) break; continue }
                    made1[depth] = m
                    if (first(to ushr 6, symmult[sym][to and 63], left - 1, axis, depth + 1)) return true
                }
            }
            return false
        }
        private fun endFirst(at: Int): Boolean {
            val moves = made1.take(length).toMutableList(); val sym: Int
            when (finish[at]) { 0 -> { moves += FX1; moves += BX3; sym = 19 }; 12869 -> { moves += UX1; moves += DX3; sym = 34 }; else -> sym = 0 }
            val ct = start.ct.copyOf(); var odd = startParity
            for (m in moves) { centres(ct, m); if (m >= 18 && m % 3 != 1) odd = odd xor 1 }
            for (i in 0..15) ct2[i] = ct[i] % 3
            for (i in 0..7) rl2[i] = ct[i + 16]
            parity2 = odd
            val c = ct2(); val rl = rl2()
            firsts += First(moves, sym != 0, sym, length, c, rl, length + far2[c * 70 + rl])
            return firsts.size == PHASE1_SOLUTIONS
        }
        private fun second(ct: Int, rl: Int, left: Int, last: Int, depth: Int): Boolean {
            if (ct == 0 && left == 0 && far2[rl].toInt() == 0) return endSecond()
            var m = -1
            while (++m < 23) {
                if (IDLE2[last][m]) { m = SKIP2[m]; continue }
                val ctx = ctTurned[ct * 28 + m]; val rlx = rlTurned[rl * 28 + m]; val far = far2[ctx * 70 + rlx]
                if (far >= left) { if (far > left) m = SKIP2[m]; continue }
                made2[depth] = MOVES2[m]
                if (second(ctx, rlx, left - 1, m, depth + 1)) return true
            }
            return false
        }
        private fun endSecond(): Boolean {
            val moves = from.moves + made2.take(length); val cube = start.copy(); for (m in moves) cube.move(m)
            if (!paired(cube.ep)) return false
            val ct = centres3(cube.ct, e12.read(cube.ep) xor odd(cube.cp)); val edge = e12.get(10); val far = distance(e12.state()); val made = from.length + length
            seconds += Second(from, moves, cube, ct, edge, far, made, made + maxOf(far, far3[ct].toInt()))
            return seconds.size == PHASE2_SOLUTIONS
        }
        private val steps = List(20) { Edges() }
        private fun third(edge: Int, ct: Int, far: Int, left: Int, last: Int, depth: Int): Boolean {
            if (left == 0) return edge == 0 && ct == 0
            val e = steps[depth].also { it.set(edge) }.edge
            var m = -1
            while (++m < 17) {
                if (IDLE3[last][m]) { m = SKIP3[m]; continue }
                val ctx = ctTurned3[ct * 20 + m]; val farC = far3[ctx]
                if (farC >= left) { if (farC > left && m < 14) m = SKIP3[m]; continue }
                val edgex = after(e, m shl 3, 10); val sym = raw2symE[edgex / RAWS]
                val farX = near((sym shr 3) * RAWS + after(e, m shl 3 or (sym and 7), 10) % RAWS, far)
                if (farX >= left) { if (farX > left && m < 14) m = SKIP3[m]; continue }
                if (third(edgex, ctx, farX, left - 1, m, depth + 1)) { made3[depth] = MOVES3[m]; return true }
            }
            return false
        }

        /** The solution and the cube it leaves. */
        val moves: List<Int>; val end: State; val first: First

        init {
            val views = listOf(2, 0, 1).map { colour -> raw2sym1[chosen(IntArray(24) { if (start.ct[it] % 3 == colour) 1 else 0 })] }
            length = views.minOf { far1[it ushr 6].toInt() }
            while (views.none { far1[it ushr 6] <= length && first(it ushr 6, it and 63, length, -1, 0) }) length++
            val base = firsts.sortedBy { it.value }.take(PHASE2_ATTEMPTS)
            var most = 9
            while (!base.anyWithin(most++) { f, spare -> from = f; length = spare; second(f.ct, f.rl, spare, 28, 0) }) Unit
            seconds.sortBy { it.value }
            var found: Second? = null; most = 13
            while (found == null) {
                all@ for (total in seconds[0].value until 100) for (s in seconds) {
                    if (s.value > total) break
                    length = total - s.length
                    if (length <= most && s.far <= length && third(s.edge, s.ct, s.far, length, 20, 0)) { found = s; break@all }
                }
                most++
            }
            val rest = made3.take(length); val cube = found.cube; for (m in rest) cube.move(m)
            val last = Alg.tokens(solver.solve(cube.reduced())).map(NAMES::indexOf); for (m in last) cube.move(m)
            moves = found.moves + rest + last; end = cube; first = found.first
        }
        private inline fun List<First>.anyWithin(most: Int, search: (First, Int) -> Boolean): Boolean {
            for (total in this[0].value until 100) for (f in this) { if (f.value > total) break; if (total - f.length <= most && search(f, total - f.length)) return true }
            return false
        }
    }

    private fun solvedView(ct: IntArray): Int { val c = ct.copyOf(); for (j in 0..47) { if (CENTRES.indices.all { c[it] == CENTRES[it] shr 4 }) return j; nextLook(c, j) }; error("The centres are not solved") }

    /** A scramble that takes a solved cube to this state, in U R F D L B, Uw Rw Fw only, whichever way it ends up held. */
    internal fun scrambleFor(state: State): String {
        val found = Search(state); val before = found.first; val plain = found.moves.take(before.length).toMutableList(); var sym = before.sym
        // Dw, Lw and Bw are Uw, Rw and Fw with the whole cube turned.
        fun seen(m: Int): Int { val n = symmove[sym][m]; if (n < DX1) return n; sym = symmult[sym][TURNS[n - DX1]]; return n - 9 }
        for (m in found.moves.drop(before.length + if (before.extra) 2 else 0)) plain += seen(m)
        sym = symmult[syminv[sym]][solvedView(found.end.ct)]
        return plain.reversed().joinToString(" ") { NAMES[seen(it / 3 * 3 + 2 - it % 3)] }
    }

    private companion object {
        // Moves: U R F D L B, then the same faces two layers wide; each one as a quarter, a half and three quarters.
        const val UX1 = 18; const val FX1 = 24; const val DX1 = 27; const val BX3 = 35; const val DX3 = 29; const val UX2 = 19; const val DX2 = 28; const val RX1 = 21; const val LX3 = 32
        const val N1 = 15582; const val RAW1 = 735471; const val N2 = 6435; const val N3 = 29400; const val SYMS = 1538; const val RAWS = 20160; const val STATES = SYMS * RAWS; const val DEEP = 10
        const val PHASE1_SOLUTIONS = 10000; const val PHASE2_ATTEMPTS = 500; const val PHASE2_SOLUTIONS = 100
        val NAMES = listOf("", "w").flatMap { wide -> "URFDLB".flatMap { f -> listOf("$f$wide", "$f${wide}2", "$f$wide'") } }
        val MOVES2 = intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 19, 21, 22, 23, 25, 28, 30, 31, 32, 34, 36)
        val MOVES3 = intArrayOf(0, 1, 2, 4, 6, 7, 8, 9, 10, 11, 13, 15, 16, 17, 19, 22, 25, 28, 31, 34, 36)
        /** A move that says nothing new after another: the same face, or opposite faces in the other order. */
        private fun idle(a: Int, b: Int) = a != 36 && (a / 3 == b / 3 || (a / 3 % 3 == b / 3 % 3 && a > b))
        private fun idles(moves: IntArray) = Array(moves.size) { a -> BooleanArray(moves.size - 1) { idle(moves[a], moves[it]) } }
        private fun skips(idle: Array<BooleanArray>): IntArray { val n = idle.size - 1; return IntArray(n) { i -> val j = (i until n).firstOrNull { !idle[i][it] }; if (j == null) n else j - 1 } }
        val IDLE2 = idles(MOVES2); val IDLE3 = idles(MOVES3); val SKIP2 = skips(IDLE2); val SKIP3 = skips(IDLE3)
        val CNK = Array(25) { IntArray(25) }.also { c -> for (i in 0..24) { c[i][i] = 1; c[i][0] = 1; for (j in 1 until i) c[i][j] = c[i - 1][j] + c[i - 1][j - 1] } }
        val FACT = intArrayOf(1, 1, 1, 3, 12, 60, 360, 2520, 20160, 181440, 1814400, 19958400, 239500800)

        fun swap(a: IntArray, w: Int, x: Int, y: Int, z: Int, key: Int) {
            var t: Int
            when (key) {
                0 -> { t = a[z]; a[z] = a[y]; a[y] = a[x]; a[x] = a[w]; a[w] = t }
                1 -> { t = a[w]; a[w] = a[y]; a[y] = t; t = a[x]; a[x] = a[z]; a[z] = t }
                else -> { t = a[w]; a[w] = a[x]; a[x] = a[y]; a[y] = a[z]; a[z] = t }
            }
        }
        fun cycle(a: IntArray, cycles: List<List<IntArray>>, m: Int) { val all = cycles[m / 3]; for (i in all.indices) { val c = all[i]; swap(a, c[0], c[1], c[2], c[3], m % 3) } }
        fun odd(a: IntArray): Int { var p = 0; for (i in a.indices) for (j in i + 1 until a.size) if (a[i] > a[j]) p = p xor 1; return p }
        fun paired(ep: IntArray): Boolean { var seen = 0; var odd = false; for (i in 0..11) { seen = seen or (1 shl ep[i]); odd = odd != (ep[i] >= 12) }; return seen and (seen shr 12) == 0 && !odd }

        /** "0 1 2 3, 8 20 12 16": the places a move cycles, four at a time; one text for each face. */
        private fun cycles(vararg faces: String) = faces.map { face -> face.split(", ").map { c -> c.split(' ').map(String::toInt).toIntArray() } }
        val CENTRE_CYCLES = cycles(
            "0 1 2 3", "16 17 18 19", "8 9 10 11", "4 5 6 7", "20 21 22 23", "12 13 14 15",
            "0 1 2 3, 8 20 12 16, 9 21 13 17", "16 17 18 19, 1 15 5 9, 2 12 6 10", "8 9 10 11, 2 19 4 21, 3 16 5 22",
            "4 5 6 7, 10 18 14 22, 11 19 15 23", "20 21 22 23, 0 8 4 14, 3 11 7 13", "12 13 14 15, 1 20 7 18, 0 23 6 17",
        )
        private val EDGE_FACES = cycles("0 1 2 3, 12 13 14 15", "11 15 10 19, 23 3 22 7", "0 11 6 8, 12 23 18 20", "4 5 6 7, 16 17 18 19", "1 20 5 21, 13 8 17 9", "2 9 4 10, 14 21 16 22")
        val EDGE_CYCLES = EDGE_FACES + EDGE_FACES.zip(cycles("9 22 11 20", "2 16 6 12", "3 19 5 13", "8 23 10 21", "14 0 18 4", "7 15 1 17")) { a, b -> a + b }
        /** First the array: 0 the sixteen centres of the two pairs, 1 the eight of the first. */
        val CYCLES2 = cycles(
            "0 0 1 2 3", "1 0 1 2 3", "0 8 9 10 11", "0 4 5 6 7", "1 4 5 6 7", "0 12 13 14 15",
            "0 0 1 2 3, 1 0 5 4 1, 0 8 9 12 13", "1 0 1 2 3, 0 1 15 5 9, 0 2 12 6 10", "0 8 9 10 11, 1 0 3 6 5, 0 3 2 5 4",
            "0 4 5 6 7, 1 3 2 7 6, 0 11 10 15 14", "1 4 5 6 7, 0 0 8 4 14, 0 3 11 7 13", "0 12 13 14 15, 1 1 4 7 2, 0 1 0 7 6",
        )
        val RL_STATES = intArrayOf(0, 9, 14, 23, 27, 28, 41, 42, 46, 55, 60, 69)
        val SYMINV_E = intArrayOf(0, 1, 6, 3, 4, 5, 2, 7); val WINGS = intArrayOf(0, 2, 4, 6, 1, 3, 7, 5, 8, 9, 10, 11)
        private fun table(text: String) = text.split(", ").map { r -> r.split(' ').map(String::toInt).toIntArray() }
        val FACE_CYCLES3 = table("0 4 1 5, 5 10 6 11, 0 11 3 8, 2 7 3 6, 4 8 7 9, 1 9 2 10"); val INNER3 = table("9 11 8 10, 1 3 0 2, 5 7 4 6, 8 10 9 11, 0 2 1 3, 4 6 5 7")
        val KINDS3 = table("0 0, 0 1, 0 2, 1 1, 2 0, 2 1, 2 2, 3 0, 3 1, 3 2, 4 1, 5 0, 5 1, 5 2, 0 1, 1 1, 2 1, 3 1, 4 1, 5 1")
        val CORNER_CYCLES = table("0 1 2 3, 0 3 7 4, 0 4 5 1, 4 7 6 5, 1 5 6 2, 2 6 7 3"); val CORNER_TWISTS = table("0 0 0 0, 1 2 1 2, 2 1 2 1, 0 0 0 0, 2 1 2 1, 2 1 2 1")
        val TURNS = intArrayOf(35, 1, 34, 2, 4, 6, 22, 5, 19)

        // The stickers of each piece, by the places of [Cube]: a side's letter and its cell from 0 to f.
        private fun places(text: String) = text.split(' ').map { p -> p.chunked(2).map { Face.of(it[0]).ordinal * 16 + it[1].digitToInt(16) }.toIntArray() }
        val CENTRES = "UDFBRL".flatMap { f -> listOf(5, 6, 10, 9).map { Face.of(f).ordinal * 16 + it } }.toIntArray()
        val EDGES = places("udf1 u4l1 u2b1 ubr1 ddbe d4le d2fe dbre lbf8 l4b7 rbb8 r4f7 f2ue l2u8 b2u1 r2u7 bdde ldd8 fdd1 rdd7 f4l7 bbl8 b4r7 fbr8")
        val CORNERS = places("ufr0f3 ucf0l3 u0l0b3 u3b0r3 d3ffrc d0lffc dcbflc dfrfbc")
        val KEEP = intArrayOf(0, 1, 3, 4, 5, 7, 12, 13, 15)
    }
}
