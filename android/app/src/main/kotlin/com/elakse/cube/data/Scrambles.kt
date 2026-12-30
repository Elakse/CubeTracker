package com.elakse.cube.data

import com.elakse.cube.core.Event
import com.elakse.cube.core.Puzzle
import com.elakse.cube.core.Solver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/** Random-state scrambles for each event, a few ready ahead of time so the next one is instant. */
class Scrambles {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    /** Its tables take a moment, so the first use should be off the main thread. */
    val solver by lazy { Solver() }

    private inner class Line(make: () -> String) {
        val ready = Channel<String>(4); val current = MutableStateFlow("")
        init { scope.launch { while (true) ready.send(make()) }; next() }
        fun next() { scope.launch { current.value = ready.receive() } }
    }
    private val lines = ConcurrentHashMap<Event, Line>()
    private fun line(event: Event) = lines.getOrPut(event) { Line { make(event) } }
    private fun make(event: Event): String {
        val scramble = when (event.puzzle) { Puzzle.Three -> solver.scramble() }
        return if (event.blind) "$scramble ${Solver.orientation()}".trim() else scramble
    }

    /** The Timer's scramble; empty for the moment it takes to make the first one. */
    fun current(event: Event): StateFlow<String> = line(event).current
    fun next(event: Event) = line(event).next()
    suspend fun take(puzzle: Puzzle = Puzzle.Three): String = line(Event(puzzle)).ready.receive()
}
