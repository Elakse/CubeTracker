package com.elakse.cube.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VirtualTest {
    @Test fun `the clock runs from the first turn to the one that solves it`() {
        val a = VirtualAttempt("R U", "x2")
        val back = Alg.tokens(Alg.normalize(Alg.inverse("x2") + " " + Alg.inverse("R U")))
        a.turn(back[0], 1000, 1100); assertTrue(a.running)
        a.turn(back[1], 1500, 1600); assertEquals(600, a.rawMs)
        val r = a.replay(); assertEquals(listOf(0, 600), r.at)
        assertTrue(Cube().apply("R U").apply(r.orientation).apply(r.moves.joinToString(" ")).solved)
        assertEquals(r.text, Replay.of(r.text).text); assertEquals(r.text, Replay.read(Json.parse(Json.string(r.map())))!!.text)
    }

    /** Pushing a sticker must send it where the finger goes, for every sticker and direction. */
    @Test fun `a dragged layer follows the finger`() {
        for (spot in Spot.all) for (way in listOf(spot.face.right, spot.face.down, -spot.face.right, -spot.face.down)) {
            val grip = Grip.of(spot, way); val turn = Turn.of(grip.move(1)!!)
            assertTrue("${spot.name} ${turn.token}", turn.moves(spot.cubie))
            // A quarter turn takes the pushed face onto the side the finger points at.
            assertEquals("${spot.name} ${turn.token}", way, spot.face.normal.turned(turn.axis, -turn.quarters))
            for (q in -5..5) { val c = Cube(); repeat(((q % 4) + 4) % 4) { c.turn(turn) }; val m = grip.move(q); assertEquals(c.signature(), (if (m == null) Cube() else Cube().apply(m)).signature()) }
        }
    }

    @Test fun `a held cube is scrambled turn by turn into the one that is solved`() {
        for (hold in listOf("", "x2", "x", "x'", "z", "z'")) assertEquals(VirtualAttempt("F2 U2 F2 D' R2 U' L", hold).cube.signature(), Alg.held("F2 U2 F2 D' R2 U' L", hold).fold(Cube().apply(hold)) { c, m -> c.turn(Turn.of(m)) }.signature())
    }

    @Test fun `phone and computer virtual libraries stay apart in a file`() {
        val solve = Solve(900, Penalty.None, "R", 1_700_000_000_000, id = "s", replay = "|0|R':0")
        val library = Library(listOf(Category("a", "3x3", emptyList()), Category("p", "Virtual", listOf(solve), Kind.Phone), Category("c", "3x3 Virtual", listOf(solve), Kind.Computer)), emptyList(), emptyList())
        val text = StringBuilder().also { LibraryFile.write(library, it) }.toString()
        assertEquals(library, LibraryFile.read(text.reader()))
        assertEquals("virtual", LibraryFile.map(solve, Kind.Computer)["source"]); assertNull(LibraryFile.map(solve, Kind.Computer)["reconstruction"])
    }

    @Test fun `standing goes from best to worst`() {
        val sorted = doubleArrayOf(8.0, 9.0, 10.0, 10.0, 12.0)
        assertEquals(0.0, Stats.standing(sorted, 8.0)!!, 1e-9); assertEquals(1.0, Stats.standing(sorted, 12.0)!!, 1e-9); assertEquals(.625, Stats.standing(sorted, 10.0)!!, 1e-9)
        assertNull(Stats.standing(sorted, Double.POSITIVE_INFINITY)); assertNull(Stats.standing(doubleArrayOf(8.0), 8.0))
    }
}
