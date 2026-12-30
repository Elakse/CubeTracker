package com.elakse.cube.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordsTest {
    private fun travel(record: Records.Record) = Records.read(Json.parse(Json.string(record.map())))

    @Test fun `a solve arrives as it left, with its video and what the phone does not know`() {
        val solve = Solve(9410, Penalty.Dnf, "R U", 1_790_000_000_123, "pop", "s1", Video("video/mp4", 5, 1280, 720, 30), null)
        val there = travel(Records.solve(solve, "c", Kind.Physical, 1_790_000_000_123.5, """{"invalidScramble":true}""", 7))
        assertEquals(solve, Records.solve(there)); assertEquals("""{"invalidScramble":true}""", Records.extra(there.data!!))
        assertEquals(1_790_000_000_123.5, there.data["seq"].number, 0.0); assertEquals("c", there.category)
    }
    @Test fun `the phone's own virtual library is told from the computer's`() {
        for (kind in Kind.entries) assertEquals(kind, Records.kind(travel(Records.category("c", "x", 0, kind, Puzzle.Three, 1)).data!!))
    }
    @Test fun `a removal carries nothing else`() { assertNull(travel(Records.Record(Records.SOLVE, "a", "c", 3, null)).data) }
    @Test fun `places only grow, and follow the dates`() {
        assertEquals(500.0, Records.place(500, 400.0), 0.0); assertTrue(Records.place(100, 1.79e12) > 1.79e12); assertTrue(Records.place(null, 1.79e12) > 1.79e12); assertEquals(0.0, Records.place(null, null), 0.0)
    }
}
