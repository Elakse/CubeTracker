package com.elakse.cube.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The same cases as the web's tests/insights.test.cjs. */
class InsightTest {
    private val dnf = Double.POSITIVE_INFINITY

    @Test fun capBringsTheSlowOnesDown() { assertEquals(12.0, Insight.capped(doubleArrayOf(10.0, 12.0, dnf), 14.0)!!, 1e-9); assertNull(Insight.capped(DoubleArray(0), 10.0)) }

    @Test fun sessionsAreCutByAnHour() {
        val m = 60_000L
        assertEquals(listOf(0..3, 4..5), Insight.sessions(listOf(0L, m, null, 30 * m, 95 * m, 96 * m)))
        assertEquals(emptyList<IntRange>(), Insight.sessions(emptyList()))
    }

    @Test fun formFindsTheFastStretch() {
        val one = List(60) { if (it < 20) 13.0 else if (it < 40) 11.0 else 12.0 }; val all = (one + one + one).toDoubleArray()
        val f = Insight.form(all, listOf(0..59, 60..119, 120..179, 0..4))
        assertEquals(3, f.sessions); assertEquals(6, f.stretches.size); assertTrue(f.best == 2 || f.best == 3); assertTrue(f.stretches[0]!! > 0 && f.stretches[f.best]!! < 0)
        assertEquals(-1, Insight.form(all, listOf(0..9)).best)
    }

    @Test fun weekdaysNeedEnoughSolves() { val days = List(25) { 0 } + List(5) { 3 }; val m = Insight.weekdays(DoubleArray(30) { 10.0 }, days); assertEquals(10.0, m[0]!!, 1e-9); assertNull(m[3]) }

    @Test fun turningCountsPauses() {
        val t = Insight.turning(listOf(2000 to listOf(0, 200, 1000, 2000), 0 to listOf(0, 1)))!!
        assertEquals(1, t.solves); assertEquals(2.0, t.speed, 1e-9); assertEquals(2.0, t.pauses, 1e-9); assertEquals(.9, t.paused, 1e-9); assertNull(Insight.turning(emptyList()))
    }

    @Test fun lowestIsWhereItHappened() { val l = Insight.lowest(doubleArrayOf(Double.NaN, 3.0, 2.0, dnf, 2.0))!!; assertEquals(2.0, l.value, 0.0); assertEquals(2, l.at) }
}
