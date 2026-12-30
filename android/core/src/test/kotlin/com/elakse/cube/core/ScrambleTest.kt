package com.elakse.cube.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrambleTest {
    @Test fun `a blindfolded scramble ends in each of the 24 positions`() {
        val seen = List(2000) { Cube().apply(Solver.orientation()).let { cube -> Alg.tokens(Solver.orientation()).size to cube } }
        assertTrue(seen.all { it.first <= 2 })
        assertEquals(24, List(2000) { Solver.orientation() }.toSet().size)
    }
    @Test fun `a library is blindfolded by its name`() {
        for (name in listOf("3BLD", "bld", "3x3 Blindfolded", "MBLD", "blind")) assertTrue(name, Event.of(Puzzle.Three, name).blind)
        for (name in listOf("3x3", "OH", "Blinding speed", "Doubled")) assertFalse(name, Event.of(Puzzle.Three, name).blind)
    }
    @Test fun `no scramble is a turn away from solved`() {
        val solver = Solver()
        repeat(40) { assertTrue(Alg.tokens(solver.scramble()).size > 1) }
    }

    @Test fun `every size turns as the others do`() {
        val moves = "R U2 F' L D2 B R' U"
        fun corners(size: Int) = Cube(size).apply(moves).colours().chunked(size * size).map { listOf(it[0], it[size - 1], it[size * size - size], it.last()) }
        assertEquals(corners(3), corners(2)); assertEquals(corners(3), corners(4))
        for (size in 2..4) for (t in listOf("U", "R", "F", "D", "L", "B", "Uw", "x", "y", "z")) assertTrue("$size $t", Cube(size).apply("$t $t $t $t").at.withIndex().all { it.index == it.value })
        // A wide turn on the 4x4 carries two layers.
        assertEquals("UUFF", Cube(4).apply("Rw").signature().take(4)); assertEquals("UUUF", Cube(4).apply("R").signature().take(4))
        assertEquals(List(3) { 8 } + 56, listOf(Board.of(2).homes.size, Board.of(4).pieces.count { it.size == 3 }, Board.of(3).pieces.count { it.size == 3 }, Board.of(4).homes.size))
    }
    @Test fun `2x2 scrambles are eleven turns to a state at least four away`() {
        val pocket = Pocket()
        assertEquals(listOf(1, 9, 54, 321, 1847, 9992, 50136, 227536, 870072, 1887748, 623800, 2644), pocket.census())
        val near = HashSet<String>(); var edge = listOf(Cube(2)); near += edge[0].signature()
        repeat(3) { edge = edge.flatMap { c -> listOf("U", "R", "F").flatMap { f -> listOf(f, "${f}2", "$f'").map { c.copy().apply(it) } } }.filter { near.add(it.signature()) } }
        assertEquals(1 + 9 + 54 + 321, near.size)
        repeat(200) { val s = pocket.scramble(); assertEquals(11, Alg.tokens(s).size); assertEquals(s, Alg.collapse(s)); assertFalse(s, Cube(2).apply(s).signature() in near) }
    }
    @Test fun `4x4 scrambles reach the random state they stand for`() {
        val solver = ThreePhase(Solver()); val random = java.util.Random(7)
        val holds = listOf("", "x", "x2", "x'", "z", "z'").flatMap { a -> listOf("", "y", "y2", "y'").map { "$a $it" } }
        repeat(12) {
            val state = solver.state(random); val wanted = state.copy().colours().joinToString(""); val scramble = Alg.collapse(solver.scrambleFor(state))
            assertTrue(scramble, holds.any { Cube(4).apply("$scramble $it").signature() == wanted })
            assertTrue(scramble, Regex("(([UDRLFB]|[URF]w)[2']? ?)+").matches(scramble)); assertTrue(scramble, Alg.tokens(scramble).size <= 52)
        }
    }
    @Test fun `a library's name says its cube`() {
        for ((name, puzzle) in listOf("2x2" to Puzzle.Two, "my 4X4 OH" to Puzzle.Four, "3x3" to Puzzle.Three, "12x2" to Puzzle.Three, "OH" to Puzzle.Three, "2 × 2" to Puzzle.Two)) assertEquals(name, puzzle, Puzzle.named(name))
    }
}
