package com.elakse.cube.core

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingTest {
    private val solver = Solver()
    private val paint = mapOf(Face.U to 0xE8E8E2, Face.R to 0xB01E28, Face.F to 0x1C9A50, Face.D to 0xE2D030, Face.L to 0xE86A1C, Face.B to 0x1E50B4)

    /** What a camera would see: each side in its own light, a tint over everything, and some noise. */
    private fun photos(cube: Cube, random: Random, tint: DoubleArray, noise: Int) = Face.entries.associateWith { side ->
        val light = .72 + random.nextDouble() * .38
        IntArray(9) { c -> val rgb = paint.getValue(cube.colour(side.ordinal * 9 + c)); listOf(16, 8, 0).fold(0) { a, s -> a or ((((rgb shr s and 255) * light * tint[2 - s / 8]).toInt() + random.nextInt(-noise, noise + 1)).coerceIn(0, 255) shl s) } }
    }

    @Test fun `every side is read upright and the solution solves it`() {
        val random = Random(4)
        for (tint in listOf(doubleArrayOf(1.0, 1.0, 1.0), doubleArrayOf(1.08, .95, .74), doubleArrayOf(.88, .97, 1.1))) repeat(60) {
            val cube = Cube().apply(solver.scramble())
            val read = Reading.straighten(Reading.sort(photos(cube, random, tint, 7)))
            assertEquals(cube.colours(), read.faces); assertNull(Reading.fault(read.faces))
            assertTrue(Cube.of(read.faces).apply(solver.solve(Cube.of(read.faces))).solved)
        }
    }

    @Test fun `a side photographed sideways is put right`() {
        repeat(6) { n ->
            val cube = Cube().apply(solver.scramble()); val faces = cube.colours().toMutableList(); val f = n * 9
            val was = faces.subList(f, f + 9).toList(); for (c in 0..8) faces[f + c] = was[6 - c % 3 * 3 + c / 3]
            assertNull(Reading.fault(Reading.straighten(Reading.Result(faces, emptySet())).faces))
        }
    }

    @Test fun `what cannot be a cube is explained`() {
        val good = Cube().apply("R U F2 L' D").colours()
        assertNull(Reading.fault(good))
        assertTrue(Reading.fault(good.toMutableList().also { it[0] = if (it[0] == Face.U) Face.R else Face.U }) is Reading.Fault.Count)
        // One corner twisted in its place.
        val spots = Spot.all.filter { it.cubie == V3(1, 1, 1) }.map { it.index }; val solved = Cube().colours()
        val order = listOf(Spot.index("U8"), Spot.index("R0"), Spot.index("F2")); assertEquals(spots.toSet(), order.toSet())
        assertEquals(Reading.Fault.Forced, Reading.fault(solved.toMutableList().also { for (i in 0..2) it[order[i]] = solved[order[(i + 1) % 3]] }))
        // Two stickers of a corner swapped: a mirrored piece that no cube has.
        assertTrue(Reading.fault(solved.toMutableList().also { it[order[0]] = solved[order[1]]; it[order[1]] = solved[order[0]] }) is Reading.Fault.Piece)
    }

    @Test fun `a side takes its own photograph only when it is the right one and still`() {
        val even = IntArray(9) { 10 }; val side = intArrayOf(0xB01E28, 0x1C9A50, 0xE2D030, 0x1E50B4, 0x1C9A50, 0xE8E8E2, 0x1C9A50, 0xE86A1C, 0xB01E28)
        fun after(face: Face, colours: IntArray, rough: IntArray = even, ms: Int = 1200): Steady.State { val s = Steady(face); var r = s.look(colours, rough, 0); for (t in 33..ms step 33) r = s.look(colours, rough, t.toLong()); return r }
        assertEquals(1f, after(Face.F, side).held); assertTrue(after(Face.F, side, ms = 300).held < 1f)
        assertEquals("green", after(Face.B, side).seen); assertEquals(0f, after(Face.B, side).held)
        assertEquals(0f, after(Face.F, side, IntArray(9) { 90 }).held)
        assertEquals(Steady.PLAIN, after(Face.U, IntArray(9) { 0xE8E8E2 }).seen)
    }

    /** The words must match what the turn does to a sticker the person can see. */
    @Test fun `plain words match the turns`() {
        fun goes(move: String, from: V3) = from.turned(Turn.of(move).axis, -Turn.of(move).quarters)
        val front = V3(0, 0, 1); val top = V3(0, 1, 0)
        val left = V3(-1, 0, 0); val right = V3(1, 0, 0); val up = V3(0, 1, 0); val down = V3(0, -1, 0)
        for (m in listOf("U", "U'", "D", "D'", "R", "R'", "L", "L'")) assertEquals(m, mapOf("left" to left, "right" to right, "up" to up, "down" to down).getValue(Words.of(m).way), goes(m, front))
        for (m in listOf("F", "F'", "B", "B'")) assertEquals(m, mapOf("clockwise" to right, "counterclockwise" to left, "rolls right" to right, "rolls left" to left).getValue(Words.of(m).way), goes(m, top))
        assertTrue(Words.of("B2").twice)
    }
}
