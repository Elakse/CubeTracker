package com.elakse.cube.data

import com.elakse.cube.core.AlgSet
import com.elakse.cube.core.Event
import com.elakse.cube.core.Kind
import com.elakse.cube.core.Penalty
import com.elakse.cube.core.Profile
import com.elakse.cube.core.Puzzle
import com.elakse.cube.core.Scheme
import com.elakse.cube.core.Solve
import com.elakse.cube.core.Stats
import com.elakse.cube.core.Titles

/** One category in memory: its solves, oldest first, and what is derived from them. Never modified, only replaced. */
class History(val id: String, val name: String, val solves: List<Solve>, val seqs: LongArray, val kind: Kind = Kind.Physical, val puzzle: Puzzle = Puzzle.Three, known: Profile? = null) {
    val values: DoubleArray = DoubleArray(solves.size) { solves[it].value }
    val profile: Profile by lazy { known ?: Titles.profile(values, puzzle) }
    val size get() = solves.size
    val event = Event.of(puzzle, name)
    private val sorted: DoubleArray by lazy { values.filter { it.isFinite() }.toDoubleArray().also { it.sort() } }

    /** Where a time stands among all of these: 0 the best, 1 the worst, null when it has nothing to be compared with. */
    fun standing(value: Double) = Stats.standing(sorted, value)
    fun indexOf(id: String) = solves.indexOfLast { it.id == id }
    private fun with(solves: List<Solve> = this.solves, seqs: LongArray = this.seqs, name: String = this.name, known: Profile? = null) = History(id, name, solves, seqs, kind, puzzle, known)
    fun renamed(name: String) = with(name = name)
    fun plus(solve: Solve): History {
        val next = with(solves + solve, seqs + ((seqs.lastOrNull() ?: 0L) + 1))
        return with(next.solves, next.seqs, known = Titles.append(profile, next.values))
    }
    fun replaced(solve: Solve): History {
        val at = indexOf(solve.id)
        return if (at < 0) this else with(solves.toMutableList().also { it[at] = solve })
    }
    fun minus(gone: List<Solve>): History {
        val ids = gone.mapTo(HashSet()) { it.id }; val left = solves.indices.filter { solves[it].id !in ids }
        return with(left.map { solves[it] }, LongArray(left.size) { seqs[left[it]] })
    }
    /** Puts a removed solve back where it was. */
    fun restored(solve: Solve, seq: Long): History {
        val at = seqs.indexOfFirst { it > seq }.let { if (it < 0) size else it }
        return with(solves.toMutableList().also { it.add(at, solve) }, seqs.toMutableList().also { it.add(at, seq) }.toLongArray())
    }
}

/** Everything the screens show. */
data class Workspace(
    val ready: Boolean = false,
    val histories: List<History> = emptyList(),
    val activeId: String? = null,
    val sets: List<AlgSet> = emptyList(),
    val schemes: List<Scheme> = emptyList(),
) {
    val active: History? = histories.firstOrNull { it.id == activeId } ?: histories.firstOrNull()
}

fun Solve.with(penalty: Penalty) = copy(penalty = penalty)
