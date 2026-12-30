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
}
