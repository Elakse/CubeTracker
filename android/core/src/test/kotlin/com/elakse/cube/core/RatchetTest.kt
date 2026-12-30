package com.elakse.cube.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RatchetTest {
    /** Drags from 0 to [to] in [ms] and lets go at that speed. Returns the quarters turned and the notches felt. */
    private fun swipe(to: Float, ms: Int): Pair<Int, Int> {
        val r = Ratchet(); var notches = 0; val frames = maxOf(1, ms / 8)
        for (i in 1..frames) if (r.drag(to * i / frames, i * 8L) == Ratchet.Step.Notch) notches++
        return r.settle(to / ms * 1000) to notches
    }

    @Test fun `a flick is one turn however fast and long`() { for (ms in listOf(40, 60, 90, 120)) for (to in listOf(.3f, .8f, 1.5f, 2.2f)) assertEquals("$to in $ms", 1, swipe(to, ms).first) }
    @Test fun `the same backwards`() { for (ms in listOf(40, 90)) assertEquals(-1, swipe(-1.8f, ms).first) }
    @Test fun `keeping on gives the double, with a notch in each quarter`() { assertEquals(2 to 2, swipe(3f, 700)); assertEquals(-2 to 2, swipe(-3f, 700)); assertEquals(2, swipe(2.4f, 700).first) }
    @Test fun `past the first quarter it rests before going on`() { assertEquals(1 to 1, swipe(1.25f, 500)); assertEquals(1, swipe(1.6f, 500).first) }
    @Test fun `a small slow nudge goes back`() { assertEquals(0 to 0, swipe(.25f, 500)) }
    @Test fun `pulling back undoes it`() {
        val r = Ratchet(); r.drag(1f, 10); r.drag(.2f, 300); assertEquals(0, r.settle(-2f)); r.drag(0f, 320); assertEquals(0f, r.at, 0f)
    }
    @Test fun `the layer never jumps back while the finger goes on`() {
        val r = Ratchet(); var last = 0f
        for (i in 0..400) { r.drag(i / 100f, i * 4L); assertTrue(r.at >= last); last = r.at }
        assertEquals(2f, last, 0f)
    }

    @Test fun `a gesture that arrives in one piece stops at the first quarter`() {
        for (way in listOf(1f, -1f)) for (far in listOf(1f, 1.6f, 3f)) {
            val r = Ratchet()
            assertEquals(Ratchet.Step.Notch, r.drag(far * way, 10)); assertEquals(way, r.at, 0f); assertEquals(way.toInt(), r.settle(9f * way))
        }
    }
    @Test fun `the pause on the way to a double is felt but short`() {
        for (speed in listOf(3f, 5f, 8f)) {
            val r = Ratchet(); var paused = 0
            for (ms in 0..1500) { r.drag(speed * ms / 1000, ms.toLong()); if (r.at == 1f) paused++ }
            assertTrue("$paused ms at $speed", paused in 40..80)
        }
    }

    /** Follows a finger through [points] of travel at [speed] quarters a second, an event every 4 ms: every step with where the layer was. */
    private fun follow(r: Ratchet, speed: Float, vararg points: Float): List<Triple<Long, Ratchet.Step, Float>> = buildList {
        var at = 0f; var ms = 0L
        for (p in points) { val way = if (p > at) 1 else -1; while ((p - at) * way > 1e-4f) { at += way * minOf(speed * .004f, (p - at) * way); ms += 4; add(Triple(ms, r.drag(at, ms), r.at)) } }
    }

    @Test fun `a partial turn pulled back lands at home, rests and goes on the other way`() {
        for (speed in listOf(3f, 5f, 8f)) for (way in listOf(1f, -1f)) {
            val r = Ratchet(); val seen = follow(r, speed, .5f * way, -1.6f * way); val notches = seen.filter { it.second == Ratchet.Step.Notch }
            assertEquals("notches at $speed", listOf(0f, -way), notches.map { it.third })
            val home = seen.count { it.first >= notches[0].first && it.third == 0f } * 4
            assertTrue("$home ms at home at $speed", home in 40..84)
            assertEquals(-way.toInt(), r.settle(0f))
        }
    }
    @Test fun `coming back from the second quarter lands in the first, and from there at home`() {
        val r = Ratchet(); val seen = follow(r, 4f, 1.9f, -1.6f)
        assertEquals(listOf(1f, 1f, 0f, -1f), seen.filter { it.second == Ratchet.Step.Notch }.map { it.third })
    }
    @Test fun `after going back home the first way is still open`() {
        val r = Ratchet(); val seen = follow(r, 4f, .5f, -.1f, 1.3f)
        assertEquals(listOf(0f, 1f), seen.filter { it.second == Ratchet.Step.Notch }.map { it.third }); assertEquals(1, r.settle(0f))
    }
    @Test fun `a tremble at the start is not felt`() { val r = Ratchet(); assertTrue(follow(r, 3f, .05f, -.05f, .05f, -.3f).none { it.second == Ratchet.Step.Notch }) }
    @Test fun `letting go at home makes no move`() { val r = Ratchet(); follow(r, 4f, .5f, -.02f); assertEquals(0f, r.at, 0f); assertEquals(0, r.settle(-9f)) }
    @Test fun `the layer never leaps`() {
        val r = Ratchet(); var last = 0f
        for (s in follow(r, 4f, .6f, -.7f, 2.4f, -2.6f, 3f)) { assertTrue("from $last to ${s.third}", kotlin.math.abs(s.third - last) < .16f); last = s.third }
    }
}
