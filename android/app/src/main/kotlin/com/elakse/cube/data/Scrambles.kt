package com.elakse.cube.data

import android.content.Context
import com.elakse.cube.core.Event
import com.elakse.cube.core.Pocket
import com.elakse.cube.core.Puzzle
import com.elakse.cube.core.Solver
import com.elakse.cube.core.ThreePhase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * Random-state scrambles for each event, a few ready ahead of time so the next one is instant. Those not used yet are
 * kept for the next time the app opens: a 4x4's solver needs some seconds before its first one.
 */
class Scrambles(context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val file = context.getSharedPreferences("scrambles", Context.MODE_PRIVATE)
    /** Its tables take a moment, so the first use should be off the main thread. */
    val solver by lazy { Solver() }
    private val pocket by lazy { Pocket() }
    private val threePhase by lazy { ThreePhase(solver) }

    private inner class Line(private val key: String, make: () -> String) {
        private val ready = Channel<String>(4); val current = MutableStateFlow("")
        private val unused = ArrayList(file.getString(key, "")!!.lines().filter { it.isNotEmpty() })
        init {
            val kept = unused.toList()
            scope.launch { for (s in kept) ready.send(s); while (true) ready.send(make().also { s -> keep { add(s) } }) }
            next()
        }
        private fun keep(change: ArrayList<String>.() -> Unit) = synchronized(unused) { unused.change(); file.edit().putString(key, unused.joinToString("\n")).apply() }
        suspend fun take(): String = ready.receive().also { s -> keep { remove(s) } }
        /** Never leaves a used one on screen: it is empty while there is none ready. */
        fun next() { scope.launch { val now = ready.tryReceive().getOrNull(); if (now != null) keep { remove(now) } else current.value = ""; current.value = now ?: take() } }
    }
    private val lines = ConcurrentHashMap<Event, Line>()
    private fun line(event: Event) = lines.getOrPut(event) { Line(event.puzzle.id + if (event.blind) " blind" else "") { make(event) } }
    private fun make(event: Event): String {
        val scramble = when (event.puzzle) { Puzzle.Two -> pocket.scramble(); Puzzle.Three -> solver.scramble(); Puzzle.Four -> threePhase.scramble() }
        return if (event.blind) "$scramble ${Solver.orientation()}".trim() else scramble
    }

    /** The Timer's scramble; empty for the moment it takes to make the first one. */
    fun current(event: Event): StateFlow<String> = line(event).current
    fun next(event: Event) = line(event).next()
    suspend fun take(puzzle: Puzzle = Puzzle.Three): String = line(Event(puzzle)).take()
}
