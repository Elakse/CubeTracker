package com.elakse.cube.core

import java.util.UUID

fun newId(): String = UUID.randomUUID().toString()

/** Only what the phone needs of a recording made anywhere. */
data class Video(val mimeType: String, val size: Long, val width: Int, val height: Int, val fps: Int)

data class Solve(
    val rawMs: Int,
    val penalty: Penalty,
    val scramble: String,
    val date: Long?,
    val note: String = "",
    val id: String = newId(),
    val video: Video? = null,
    /** How a virtual solve was turned, in the compact form of [Replay]. */
    val replay: String? = null,
) {
    /** Seconds with the penalty counted; infinite for a DNF. */
    val value: Double get() = if (penalty == Penalty.Dnf) Double.POSITIVE_INFINITY else (rawMs + if (penalty == Penalty.Plus2) 2000 else 0) / 1000.0
}

/** The kinds of cube a library can hold. To add one: its entry here and its scrambles in `data/Scrambles.kt`. */
enum class Puzzle(val id: String, val label: String) {
    Three("3x3", "3x3");
    companion object { fun of(id: String?) = entries.firstOrNull { it.id == id } ?: Three }
}

/** What a scramble is for: a blindfolded one also turns the whole cube. A library is blindfolded by its name. */
data class Event(val puzzle: Puzzle, val blind: Boolean = false) {
    companion object {
        private val BLIND = Regex("(^|[^a-z])((m|3)?bld|blind(fold(ed)?)?)([^a-z]|$)", RegexOption.IGNORE_CASE)
        fun of(puzzle: Puzzle, name: String) = Event(puzzle, BLIND.containsMatchIn(name))
    }
}

/** Where a library's solves are made. Virtual solves from the phone and from the computer are never mixed. */
enum class Kind(val id: String) {
    Physical("physical"), Phone("phone"), Computer("computer");
    val virtual get() = this != Physical
    companion object { fun of(id: String?) = entries.firstOrNull { it.id == id } ?: Physical }
}

data class Category(val id: String, val name: String, val solves: List<Solve>, val kind: Kind = Kind.Physical, val puzzle: Puzzle = Puzzle.Three) {
    companion object {
        /** The library of the phone's own virtual cube: always there, one for each puzzle. */
        fun virtualId(puzzle: Puzzle) = "phone-virtual-${puzzle.id}"
    }
}

data class CaseAlg(val id: String, val moves: String)
data class CaseStats(val attempts: Int = 0, val best: Double? = null, val total: Double = 0.0, val last: Double? = null, val lastDate: String? = null) {
    val mean: Double? get() = if (attempts > 0) total / attempts else null
    fun plus(seconds: Double, date: String) = CaseStats(attempts + 1, minOf(best ?: seconds, seconds), total + seconds, seconds, date)
}
data class AlgCase(val id: String, val name: String, val groupId: String?, val favoriteId: String?, val algs: List<CaseAlg>, val stats: CaseStats = CaseStats()) {
    val favorite: CaseAlg get() = algs.firstOrNull { it.id == favoriteId } ?: algs.first()
}
data class AlgGroup(val id: String, val name: String)
data class AlgSet(val id: String, val name: String, val groups: List<AlgGroup>, val cases: List<AlgCase>, val builtin: String? = null)

data class Library(val categories: List<Category>, val algSets: List<AlgSet>, val schemes: List<Scheme>, val revision: Long = 0)
