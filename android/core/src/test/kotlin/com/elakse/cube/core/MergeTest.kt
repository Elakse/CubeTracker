package com.elakse.cube.core

import org.junit.Assert.assertEquals
import org.junit.Test

class MergeTest {
    private fun solve(id: String, ms: Int = 10_000, note: String = "") = Solve(ms, Penalty.None, "R U", 0, note, id)
    private fun ids(rows: List<Merge.Row>) = rows.joinToString(" ") { it.solve.id + if (it.dirty) "*" else "" }

    @Test fun `the computer decides the order and what exists`() =
        assertEquals("a b c", ids(Merge.solves(listOf(solve("a"), solve("b"), solve("c")), listOf(Merge.Row(solve("c"), false), Merge.Row(solve("gone"), false)), emptySet())))

    @Test fun `unsent solves stay, after the rest`() =
        assertEquals("a b new*", ids(Merge.solves(listOf(solve("a"), solve("b")), listOf(Merge.Row(solve("a"), false), Merge.Row(solve("new"), true)), emptySet())))

    @Test fun `an unsent change survives a change on the computer`() {
        val rows = Merge.solves(listOf(solve("a", note = "there")), listOf(Merge.Row(solve("a", note = "here"), true)), emptySet())
        assertEquals("here", rows.single().solve.note); assertEquals(true, rows.single().dirty)
    }

    @Test fun `equal on both sides needs no sending`() = assertEquals("a", ids(Merge.solves(listOf(solve("a")), listOf(Merge.Row(solve("a"), true)), emptySet())))
    @Test fun `removed here stays removed until sent`() = assertEquals("b", ids(Merge.solves(listOf(solve("a"), solve("b")), listOf(Merge.Row(solve("b"), false)), setOf("a"))))
}
