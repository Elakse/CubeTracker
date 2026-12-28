package com.elakse.cube.reward

import com.elakse.cube.core.Effect
import com.elakse.cube.core.Reward
import com.elakse.cube.core.Titles

/** An example of every effect, for the debug panel and for photographs of the app. */
object Samples {
    fun of(effect: Effect): Reward = when (effect) {
        Effect.Unlock -> Titles.rankUp(5)
        Effect.Oxidation -> Reward(effect, "Sub 15", "Peanut butter lube?", level = 6, rusty = true)
        Effect.Polish -> Reward(effect, "Sub 15", "Shiny again.", level = 6)
        Effect.Shatter -> Reward(effect, "5.98", "−0.22", "6.20", big = true)
        Effect.Settle -> Reward(effect, "9.41", "ao12  −0.25", "9.66", big = true, bars = listOf(9.8, 10.1, 8.9, 9.4, 9.9, 9.1, 8.7, 10.4, 9.2, 9.0, 9.6, 8.8))
        Effect.Prism -> Reward(effect, "×3", big = true, records = listOf("single" to "5.98", "ao5" to "8.71", "ao12" to "9.41"))
        Effect.Breach -> Reward(effect, "Sub 12.5"); Effect.Seal -> Reward(effect, "12.5+", "It also goes out.")
        Effect.Thud -> Reward(effect, line = "The scenic route."); Effect.Accident -> Reward(effect, line = "Your sleeve is fast.")
        else -> Reward(effect)
    }
}
