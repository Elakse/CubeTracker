package com.elakse.cube.core

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RankTest {
    @Test fun `the ladder and its materials are the web's`() {
        assertEquals(listOf(60.0, 45.0, 30.0, 25.0, 20.0, 15.0, 12.0, 10.0, 8.0, 7.0, 6.0, 5.0), Titles.LADDER)
        assertEquals(listOf("clay", "stone", "bronze", "steel", "gold", "ember", "obsidian", "sapphire", "prism", "aurora", "nebula", "eclipse"), (1..12).map(Titles::material))
    }

    @Test fun `a title is earned by 500 solves and celebrated once`() {
        val before = Titles.profile(DoubleArray(499) { 14.0 }); val values = DoubleArray(500) { 14.0 }; val after = Titles.append(before, values)
        assertEquals(0, before.status.level); assertEquals(6, after.status.level)
        val reward = Titles.reward(Titles.moment(before, values, after))
        assertEquals(Effect.Unlock, reward.effect); assertEquals(6, reward.level); assertEquals("Sub 15", reward.hero)
        val next = values + 14.0
        assertEquals(Effect.Ripple, Titles.reward(Titles.moment(after, next, Titles.append(after, next))).effect)
    }

    @Test fun `a full turn starts and ends square to you and never jumps`() {
        for (yaw in listOf(0f, 360f)) Turntable.around(yaw).let { assertTrue("$it", (if (it.mix < .5f) it.a else it.b).still) }
        assertEquals(Shot(Sheet.Sway, 0), Turntable.sway(0f).a); assertEquals(Shot(Sheet.Sway, 34), Turntable.sway(1f).b)
        // In order: the front's second half, all of the back, the front's first half.
        val seen = (0..3600).map { Turntable.around(it / 10f).let { b -> if (b.mix < .5f) b.a else b.b } }.distinct()
        assertEquals((17..34).map { Shot(Sheet.Sway, it) } + (0..29).map { Shot(Sheet.Turn, it) } + (0..16).map { Shot(Sheet.Sway, it) }, seen)
        assertEquals(360f, Unlocking.yaw(Unlocking.TURN), .001f)
    }

    private fun turnedY(angle: Float) = floatArrayOf(cos(angle / 2), 0f, sin(angle / 2), 0f)
    @Test fun `leaning is measured from how the phone is held, whatever that is`() {
        val lean = Lean()
        assertEquals(0f, lean.read(turnedY(.3f), .02f), 0f)
        assertEquals(.5f, lean.read(turnedY(.3f + Lean.SPAN / 2), .001f), .01f)
        assertEquals(-.5f, lean.read(turnedY(.3f - Lean.SPAN / 2), .001f), .01f)
        // Far past the end and a little back: felt at once.
        assertEquals(1f, lean.read(turnedY(1.5f), .001f), .001f)
        assertTrue(lean.read(turnedY(1.4f), .001f) < .8f)
        // Held there, it becomes the new straight.
        var last = 1f; repeat(3000) { last = lean.read(turnedY(1.4f), .02f) }
        assertEquals(0f, last, 0f)
    }

    @Test fun `a rusty piece sticks and then slips`() {
        val good = Swing(false); val old = Swing(true)
        repeat(60) { good.step(.6f, .016f); old.step(.6f, .016f) }
        assertEquals(.6f, good.at, .01f); assertEquals(.5f, old.at, 0f); assertTrue(old.settled(.6f))
        repeat(60) { old.step(.9f, .016f) }
        assertEquals(.9f, old.at, .01f); assertTrue(old.settled(.8f))
        repeat(60) { old.step(.5f, .016f) }; assertTrue(abs(old.at - .5f) < .01f)
    }
}
