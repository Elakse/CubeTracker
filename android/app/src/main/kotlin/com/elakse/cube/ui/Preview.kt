package com.elakse.cube.ui

import android.content.Intent
import com.elakse.cube.App
import com.elakse.cube.core.Category
import com.elakse.cube.core.Effect
import com.elakse.cube.core.Penalty
import com.elakse.cube.core.Puzzle
import com.elakse.cube.core.Solve
import com.elakse.cube.core.Titles
import com.elakse.cube.data.Mode
import com.elakse.cube.reward.Samples
import com.elakse.cube.reward.Tilt
import com.elakse.cube.stats.Topic
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** Debug builds only: opens any screen directly, so it can be photographed from a script. See docs/build.md. */
object Preview {
    fun apply(app: App, intent: Intent): AppState? {
        val route = intent.getStringExtra("route") ?: return null
        when (intent.getStringExtra("theme")) { "light" -> app.prefs.update { it.copy(mode = Mode.Light) }; "dark" -> app.prefs.update { it.copy(mode = Mode.Dark) } }
        val seed = File(app.filesDir, "seed.json")
        val space = runBlocking {
            if (seed.exists()) { app.store.state.first { it.ready }; seed.reader().use { app.store.importLibrary(it) }; seed.delete() }
            app.store.state.first { it.ready }
        }
        app.greeted = true; Tilt.posed = intent.getStringExtra("tilt")?.toFloatOrNull()
        val (page, detail) = route.substringBefore('-') to route.substringAfter('-', "")
        val state = AppState(when (page) { "stats", "ranks", "insight" -> Tab.Stats; "solves", "solve" -> Tab.Solves; "train", "case", "round", "blind", "letters", "solver", "check" -> Tab.Train; else -> Tab.Timer })
        val set = space.sets.firstOrNull()
        if (route.startsWith("reward-")) state.demo = detail.substringAfter('-', "").toIntOrNull()?.let(Titles::rankUp) ?: Samples.of(Effect.entries.first { it.name.equals(detail, true) })
        // "intro" plays it; "intro-1500" stops it after that many milliseconds.
        if (page == "intro") { state.intro = true; state.introAt = detail.toFloatOrNull()?.div(1000) }
        // "stats-6", "ranks-6": a made-up library at that level; "stats-6-rusty" has been neglected and "stats-0" is on its way. "stats-6-4x4" is of another cube.
        if (page == "stats" || page == "ranks") detail.substringBefore('-').toIntOrNull()?.let { example(app, it, detail.endsWith("rusty"), Puzzle.named(detail.substringAfter('-', ""))) }
        when (route) {
            "settings" -> state.open(Page.Settings)
            "appearance" -> state.open(Page.Appearance)
            "debug" -> state.open(Page.Debug)
            "haptics" -> state.open(Page.Haptics)
            "solver" -> state.open(Page.Solver())
            "check" -> state.open(Page.Solver("R U2 F' L D2 B R2 U' F L2 D B2"))
            "virtual" -> app.store.select(Category.virtualId(Puzzle.Three))
            "timer" -> space.histories.first().let { app.store.select(it.id) }
            "video" -> state.open(Page.VideoSetup)
            "blind" -> state.open(Page.Blind)
            "letters" -> space.schemes.firstOrNull()?.let { state.open(Page.Letters(it.id)) }
            "categories" -> state.categories = true
            "solve" -> space.active?.let { h -> h.solves.lastOrNull()?.let { state.open(Page.SolveDetail(h.id, it.id)) } }
            "case" -> set?.let { state.open(Page.Case(it.id, it.cases.first().id)) }
            "round" -> set?.let { s -> state.open(Page.Round(s.id, s.cases.take(4).map { it.id })) }
        }
        if (page == "ranks") state.open(Page.Ranks)
        // "insight-progress": a screen of Insights over the open library.
        if (page == "insight") Topic.entries.firstOrNull { it.name.equals(detail, true) }?.let { state.open(Page.Insight(it)) }
        return state
    }

    private val SCRAMBLES = mapOf(Puzzle.Two to "R2 U F' R U2 F R' U R2 F2 U'", Puzzle.Three to "R U", Puzzle.Four to "B2 Rw2 U' F Uw2 L2 D Fw R' U2 Rw F2 Uw B' R2 Fw2 D' L U Rw' F D2 Uw' L B2 Rw U2 Fw' R D")
    private fun example(app: App, level: Int, rusty: Boolean, puzzle: Puzzle) {
        fun solves(count: Int, seconds: Double) = List(count) { Solve(((seconds + (it % 7 - 3) * .1) * 1000).toInt(), Penalty.None, SCRAMBLES.getValue(puzzle), System.currentTimeMillis() - (count - it) * 60_000L) }
        val name = "Level $level${if (rusty) " rusty" else ""}${if (puzzle == Puzzle.Three) "" else " ${puzzle.label}"}"; val edge = if (level == 0) puzzle.ladder[0] * 1.15 else puzzle.ladder[level - 1]
        val known = app.store.state.value.histories.firstOrNull { it.name == name }
        if (known != null) app.store.select(known.id) else app.store.createCategory(name, puzzle, if (level == 0) solves(137, edge) else solves(Titles.WINDOW, edge - .45) + if (rusty) solves(Titles.WINDOW, edge * 1.3) else emptyList())
    }
}
