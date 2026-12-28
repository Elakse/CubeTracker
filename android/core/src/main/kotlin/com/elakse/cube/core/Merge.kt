package com.elakse.cube.core

/**
 * How the phone takes in the computer's library. The computer's order and contents win, except for
 * what was changed here and has not been sent yet.
 */
object Merge {
    /** A solve on the phone; [dirty] until the computer has it. */
    data class Row(val solve: Solve, val dirty: Boolean)

    /** [removed] are solves deleted here that the computer still has to be told about. */
    fun solves(remote: List<Solve>, local: List<Row>, removed: Set<String>): List<Row> {
        val here = local.associateBy { it.solve.id }
        val there = HashSet<String>(remote.size * 2)
        val out = ArrayList<Row>(remote.size + 8)
        for (r in remote) {
            there += r.id
            if (r.id in removed) continue
            val mine = here[r.id]
            out += if (mine != null && mine.dirty && !same(mine.solve, r)) Row(mine.solve.copy(video = r.video, replay = r.replay), true) else Row(r, false)
        }
        // Not on the computer: new here if unsent, otherwise it was deleted there.
        for (l in local) if (l.dirty && l.solve.id !in there) out += l
        return out
    }

    /** Equal in everything the two devices share. */
    fun same(a: Solve, b: Solve) = a.rawMs == b.rawMs && a.penalty == b.penalty && a.scramble == b.scramble && a.note == b.note && a.date == b.date
}
