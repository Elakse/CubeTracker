package com.elakse.cube.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class StanceTest {
    private fun Stance.text() = "$x $y $z"
    private fun Cube.held() = stances().map { it.text() }

    @Test fun `every sticker is where its piece says`() {
        val c = Cube().apply("R U2 F' L D2 B M E' S2 Rw x y' U' R2 z")
        val stances = c.stances()
        for (now in Spot.all) { val home = Spot.all[c.at[now.index]]; val s = stances[Cube.HOMES.indexOf(home.cubie)]; assertEquals(now.cubie, s.of(home.cubie)); assertEquals(now.face.normal, s.of(home.face.normal)) }
    }

    /** What the drawing relies on: a finished turn leaves each piece exactly where its last frame had it. */
    @Test fun `a turn moves its pieces and nothing else`() {
        for (token in listOf("U", "R'", "F2", "M", "E'", "S2", "Lw", "x")) {
            val before = Cube().apply("D L' B2 U R F' M"); val turn = Turn.of(token); val after = before.copy().turn(turn)
            before.stances().zip(after.stances()).forEachIndexed { i, (a, b) ->
                fun go(v: V3) = if (turn.moves(a.of(Cube.HOMES[i]))) v.turned(turn.axis, -turn.quarters) else v
                assertEquals("$token ${Cube.HOMES[i]}", Stance(go(a.x), go(a.y), go(a.z)).text(), b.text())
            }
        }
    }

    @Test fun `centres are followed too`() {
        assertNotEquals(Cube().held(), Cube().apply("U").held()); assertNotEquals(Cube().held(), Cube().apply("U2").held()); assertEquals(Cube().held(), Cube().apply("U U U U").held())
        assertEquals(Cube().apply("R U F").apply("x2").held(), Cube().apply("x2").apply(Alg.held("R U F", "x2").joinToString(" ")).held())
    }
}
