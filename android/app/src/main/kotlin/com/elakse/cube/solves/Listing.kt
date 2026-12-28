package com.elakse.cube.solves

import com.elakse.cube.core.Penalty
import com.elakse.cube.core.Times
import com.elakse.cube.data.History
import com.elakse.cube.design.Fmt
import java.time.LocalDate

enum class Filter { All, Under, Plus2, Dnf }
data class Query(val filter: Filter = Filter.All, val goal: Double = 0.0, val fastest: Boolean = false, val text: String = "", val from: LocalDate? = null, val to: LocalDate? = null)

/** The solves a [Query] finds, as positions in the history, with a heading wherever the day changes. */
class Listing(val history: History, query: Query) {
    sealed interface Entry { val key: Any }
    class Day(val day: LocalDate?, var count: Int, private val at: Int) : Entry { override val key get() = "$day@$at" }
    class Item(val at: Int, val id: String) : Entry { override val key get() = id }

    val entries: List<Entry>
    /** What the list draws. The first day is not in it: the header shows it, and an item with no height at the top would leave the list believing there is more above. */
    val rows: List<Entry> get() = if (entries.firstOrNull() is Day) entries.subList(1, entries.size) else entries
    val total: Int
    /** The longest bar: a slow solve, but not the slowest, so one bad day does not flatten the rest. */
    val scale: Double

    init {
        val values = history.values; val words = query.text.trim().lowercase()
        val start = query.from?.toEpochDay(); val end = (query.to ?: query.from)?.toEpochDay()
        fun fits(i: Int): Boolean {
            val s = history.solves[i]
            when (query.filter) { Filter.All -> Unit; Filter.Under -> if (values[i] >= query.goal) return false; Filter.Plus2 -> if (s.penalty != Penalty.Plus2) return false; Filter.Dnf -> if (s.penalty != Penalty.Dnf) return false }
            if (start != null) { val d = s.date?.let { Fmt.day(it).toEpochDay() } ?: return false; if (d < start || d > end!!) return false }
            return words.isEmpty() || Times.format(s.value).startsWith(words) || s.note.lowercase().contains(words) || s.scramble.lowercase().contains(words)
        }
        val found = (values.size - 1 downTo 0).filter(::fits)
        total = found.size
        entries = if (query.fastest) found.sortedBy { values[it] }.map { Item(it, history.solves[it].id) } else buildList {
            var day: Day? = null
            for (i in found) {
                val d = history.solves[i].date?.let(Fmt::day)
                if (day == null || day.day != d) { day = Day(d, 0, size); add(day) }
                day.count++; add(Item(i, history.solves[i].id))
            }
        }
        val ok = values.filter { it.isFinite() }.sorted(); scale = if (ok.isEmpty()) 1.0 else ok[((ok.size - 1) * .97).toInt()]
    }
}
