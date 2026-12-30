package com.elakse.cube.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The .txt files hold answers from the web app's own engine, so both always agree. */
class EngineTest {
    private fun lines(name: String) = javaClass.getResource("/cube/$name")!!.readText().lines().map { it.split("|") }

    @Test fun `turns and rewriting match the web engine`() {
        for ((alg, signature, normal, plain, setup, hold) in lines("moves.txt").map { it }) {
            assertEquals(alg, signature.length, 54)
            assertEquals(alg, webSignature(Cube().apply(alg)), signature)
            assertEquals(alg, normal, Alg.normalize(alg))
            assertEquals(alg, plain, Alg.plain(alg))
            assertEquals(alg, setup, Alg.setup(alg))
            assertEquals(alg, hold, Alg.hold(alg))
        }
    }

    @Test fun `PLL and OLL algorithms match the web engine`() {
        val golden = lines("cases.txt")
        val shipped = Trainer.builtin(setOf("pll", "oll")).flatMap { set -> set.cases.flatMap { c -> c.algs.map { c to it.moves } } }
        assertEquals(golden.size, shipped.size)
        golden.zip(shipped).forEach { (g, s) ->
            assertEquals(g[0], s.second)
            assertEquals(g[1], Alg.setup(s.second))
            assertEquals(g[2], Alg.solvesCase(s.second, Alg.setup(s.first.favorite.moves)))
            repeat(3) { val scramble = Alg.training(s.second); assertNotNull(scramble, Alg.solvesCase(s.second, scramble)) }
        }
        assertNull(Alg.solvesCase("R U R' U'", Alg.setup("M2 U M2 U2 M2 U M2")))
    }

    @Test fun `ZBLL can be restored and each algorithm solves its case`() {
        val missing = Trainer.builtinKeys - setOf("pll", "oll")
        val zbll = Trainer.builtin(missing).single()
        assertEquals("zbll", zbll.builtin)
        assertEquals(493, zbll.cases.size)
        assertEquals(1373, zbll.cases.sumOf { it.algs.size })
        for (case in zbll.cases) {
            val favorite = case.favorite.moves
            val setup = Alg.setup(favorite)
            for (alg in case.algs) {
                assertTrue(alg.moves, Alg.valid(alg.moves))
                assertNotNull(case.name + ": " + alg.moves, Alg.solvesCase(alg.moves, setup))
            }
            assertNotNull(case.name, Alg.solvesCase(favorite, Alg.training(favorite)))
        }
    }

    @Test fun `memos match the web engine`() {
        for (row in lines("blind.txt")) {
            val scheme = Blind.speffz().copy(method = Method.of(row[1]))
            val top = Face.valueOf(row[2]); val front = Face.valueOf(row[3])
            assertEquals(row[4] to row[5], Blind.solution(row[0], top, front, scheme))
            assertEquals(row[6] == "true", Blind.check(row[0], top, front, scheme, row[4], row[5]).solved)
            val wrong = Blind.check(row[0], top, front, scheme, row[4].drop(1), row[5])
            assertEquals(row[0], row[7].toInt() to row[8].toInt(), wrong.edgesOff to wrong.cornersOff)
        }
    }

    @Test fun `random scrambles are solvable and short`() {
        val solver = Solver()
        repeat(60) {
            val scramble = solver.scramble()
            assertTrue(scramble, Alg.tokens(scramble).size in 1..22)
            val cube = Cube().apply(scramble)
            assertTrue(cube.copy().apply(solver.solve(cube)).solved)
        }
    }

    @Test fun `times read and print as written`() {
        assertEquals(Times.Parsed(12_340, Penalty.None), Times.parse("12.34"))
        assertEquals(Times.Parsed(12_340, Penalty.Plus2), Times.parse("14.34+"))
        assertEquals(Times.Parsed(9_000, Penalty.Dnf), Times.parse("DNF(9)"))
        assertEquals(62.34, Times.typed("10234"), 1e-9)
        assertEquals(0.05, Times.typed("5"), 1e-9)
        assertEquals("1:02.34", Times.format(62.34)); assertEquals("DNF", Times.format(Double.POSITIVE_INFINITY)); assertEquals("1:00.00", Times.format(59.999))
    }

    @Test fun `files survive a round trip`() {
        val solves = listOf(Solve(12_340, Penalty.None, "R U", 1_700_000_000_000, "a \"note\"\n2"), Solve(9_000, Penalty.Plus2, "F'", 1_700_000_100_000), Solve(0, Penalty.Dnf, "", 1_700_000_200_000))
        val library = Library(listOf(Category("a", "3x3", solves)), Trainer.builtin(), listOf(Blind.speffz()), 4)
        val text = StringBuilder().also { LibraryFile.write(library, it) }.toString()
        assertEquals(library, LibraryFile.read(text.reader()))
        val csv = Csv.read(Csv.write(solves)).solves
        assertEquals(solves.map { Triple(it.value, it.scramble, it.date) }, csv.map { Triple(it.value, it.scramble, it.date) })
    }

    /** The web lists faces as U R F D L B, like here. */
    private fun webSignature(cube: Cube) = cube.signature()
    private operator fun <T> List<T>.component6() = this[5]
}
