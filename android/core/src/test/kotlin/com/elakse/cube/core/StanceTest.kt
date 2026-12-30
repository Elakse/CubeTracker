package com.elakse.cube.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class StanceTest {
    private fun Stance.text() = "$x $y $z"
    private fun Cube.held() = stances().map { it.text() }

    /** Something to mix each size with. */
    private fun turns(size: Int) = if (size == 3) "R U2 F' L D2 B M E' S2 Rw x y' U' R2 z" else "R U2 F' L D2 Uw B Rw' Fw2 x y' U' R2 z"

    @Test fun `every sticker is where its piece says`() {
        for (size in 2..4) {
            val board = Board.of(size); val c = Cube(size).apply(turns(size)); val stances = c.stances()
            for (now in board.spots) { val home = board.spots[c.at[now.index]]; val s = stances[board.homes.indexOf(home.cubie)]; assertEquals(now.cubie, s.of(home.cubie)); assertEquals(now.face.normal, s.of(home.face.normal)) }
        }
    }

    /** What the drawing relies on: a finished turn leaves each piece exactly where its last frame had it. */
    @Test fun `a turn moves its pieces and nothing else`() {
        for (size in 2..4) for (token in listOf("U", "R'", "F2", "Lw", "x") + if (size == 3) listOf("M", "E'", "S2") else emptyList()) {
            val before = Cube(size).apply(turns(size)); val turn = Turn.of(token, size); val after = before.copy().turn(turn); val homes = Board.of(size).homes
            before.stances().zip(after.stances()).forEachIndexed { i, (a, b) ->
                fun go(v: V3) = if (turn.moves(a.of(homes[i]))) v.turned(turn.axis, -turn.quarters) else v
                assertEquals("$size $token ${homes[i]}", Stance(go(a.x), go(a.y), go(a.z)).text(), b.text())
            }
        }
    }

    @Test fun `centres are followed too`() {
        assertNotEquals(Cube().held(), Cube().apply("U").held()); assertNotEquals(Cube().held(), Cube().apply("U2").held()); assertEquals(Cube().held(), Cube().apply("U U U U").held())
        assertEquals(Cube().apply("R U F").apply("x2").held(), Cube().apply("x2").apply(Alg.held("R U F", "x2").joinToString(" ")).held())
    }
}
