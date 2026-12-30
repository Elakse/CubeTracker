package com.elakse.cube.data

import android.content.Context
import com.elakse.cube.core.AlgSet
import com.elakse.cube.core.Blind
import com.elakse.cube.core.Csv
import com.elakse.cube.core.Category
import com.elakse.cube.core.Json
import com.elakse.cube.core.Kind
import com.elakse.cube.core.Library
import com.elakse.cube.core.LibraryFile
import com.elakse.cube.core.Puzzle
import com.elakse.cube.core.Scheme
import com.elakse.cube.core.Solve
import com.elakse.cube.core.Trainer
import com.elakse.cube.core.newId
import java.io.Reader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The single owner of the library. Screens read [state]; every change goes through here,
 * shows up at once and is written in order by one background thread.
 */
class Store(context: Context, private val prefs: Prefs) {
    val database = Database(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val disk = Dispatchers.IO.limitedParallelism(1)
    private val _state = MutableStateFlow(Workspace())
    val state: StateFlow<Workspace> = _state

    /** Called whenever something changed that other devices have not seen. */
    val listeners = java.util.concurrent.CopyOnWriteArrayList<() -> Unit>()

    init { scope.launch { reload() } }

    /** Changes made so far; tells [reload] whether what it read is already old. */
    private var edits = 0
    private inline fun edit(block: (Workspace) -> Workspace) = synchronized(this) { edits++; _state.value = block(_state.value) }

    /** Reads everything from disk again, without losing what is changed while it reads. */
    suspend fun reload() {
        while (true) {
            val before = synchronized(this) { edits }
            val fresh = withContext(disk) { load() }
            if (synchronized(this) { (edits == before).also { if (it) _state.value = fresh } }) return
        }
    }
    private fun load(): Workspace {
        if (database.categories().isEmpty() && database.doc(SETS) == null) firstRun()
        builtIn()
        val histories = database.categories().map { c ->
            val rows = database.rows(c.id)
            History(c.id, c.name, rows.map { it.solve }, LongArray(rows.size) { rows[it].seq }, c.kind, c.puzzle)
        }
        val sets = database.doc(SETS)?.let { Json.parse(it).list.map(LibraryFile::algSet) }.orEmpty()
        val schemes = database.doc(SCHEMES)?.let { Json.parse(it).list.map(LibraryFile::scheme) }.orEmpty().ifEmpty { listOf(Blind.speffz()) }
        val workspace = Workspace(true, histories, prefs.value.category, sets, schemes)
        workspace.active?.profile   // ready before the first solve needs it
        return workspace
    }

    private fun firstRun() {
        database.putCategory(newId(), "3x3", 0, dirty = true, synced = false, Kind.Physical, Puzzle.Three)
        database.putDoc(SETS, Json.string(Trainer.builtin().map(LibraryFile::map)), false)
        database.putDoc(SCHEMES, Json.string(listOf(LibraryFile.map(Blind.speffz()))), false)
    }

    /** The phone's virtual cube always has its library, after all the others. */
    private fun builtIn() {
        val here = database.categories().mapTo(HashSet()) { it.id }
        for (puzzle in Puzzle.entries.filter { it.virtual }) Category.virtualId(puzzle).let { if (it !in here) database.putCategory(it, "Virtual ${puzzle.label}", LAST + puzzle.ordinal, dirty = false, synced = false, Kind.Phone, puzzle) }
    }

    private fun write(block: Database.() -> Unit) { scope.launch(disk) { database.block(); listeners.forEach { it() } } }
    private fun change(id: String, block: (History) -> History) = edit { w -> w.copy(histories = w.histories.map { if (it.id == id) block(it) else it }) }
    fun history(id: String) = _state.value.histories.firstOrNull { it.id == id }

    // ---- Solves ----
    fun add(category: String, solve: Solve): History? {
        val next = (history(category) ?: return null).plus(solve)
        change(category) { next }
        write { put(category, solve, next.seqs.last()) }
        return next
    }
    fun replace(category: String, solve: Solve) {
        val history = history(category) ?: return
        val at = history.indexOf(solve.id).takeIf { it >= 0 } ?: return
        change(category) { it.replaced(solve) }
        write { put(category, solve, history.seqs[at]) }
    }
    /** Removes a solve and returns how to bring it back. */
    fun remove(category: String, solve: Solve): () -> Unit = remove(category, listOf(solve))
    /** Removes several at once. */
    fun remove(category: String, solves: List<Solve>): () -> Unit {
        val history = history(category) ?: return {}
        val gone = solves.mapNotNull { solve -> history.indexOf(solve.id).takeIf { it >= 0 }?.let { solve to history.seqs[it] } }
        if (gone.isEmpty()) return {}
        change(category) { it.minus(solves) }
        write { transaction { for ((solve, _) in gone) remove(solve.id, category) } }
        return {
            change(category) { gone.fold(it) { now, (solve, seq) -> now.restored(solve, seq) } }
            write { transaction { for ((solve, seq) in gone) put(category, solve, seq) } }
        }
    }

    // ---- Categories ----
    fun select(id: String) { prefs.update { it.copy(category = id) }; edit { it.copy(activeId = id) } }
    fun createCategory(name: String, puzzle: Puzzle, solves: List<Solve> = emptyList()): String {
        val history = History(newId(), name.trim(), solves, LongArray(solves.size) { it + 1L }, puzzle = puzzle)
        val pos = _state.value.histories.size
        edit { it.copy(histories = (it.histories + history).sortedBy { h -> h.kind == Kind.Phone }) }
        select(history.id)
        write { transaction { putCategory(history.id, history.name, pos, dirty = true, synced = false, history.kind, puzzle); solves.forEachIndexed { i, s -> put(history.id, s, i + 1L) } } }
        return history.id
    }
    fun renameCategory(id: String, name: String) {
        change(id) { it.renamed(name.trim()) }
        val pos = _state.value.histories.indexOfFirst { it.id == id }
        write { val was = categories().first { it.id == id }; putCategory(id, name.trim(), pos, dirty = true, synced = was.synced, was.kind, was.puzzle) }
    }
    /** Removes the category from the phone only; the computer keeps its copy. The virtual cube's own is always there. */
    fun removeCategory(id: String): () -> Unit {
        val history = history(id)?.takeIf { it.kind != Kind.Phone } ?: return {}
        val pos = _state.value.histories.indexOf(history)
        edit { w -> w.copy(histories = w.histories - history, activeId = w.histories.firstOrNull { it.id != id }?.id) }
        prefs.update { it.copy(hidden = it.hidden + id) }
        write { removeCategory(id) }
        return {
            prefs.update { it.copy(hidden = it.hidden - id) }
            edit { w -> w.copy(histories = w.histories.toMutableList().also { it.add(pos.coerceAtMost(it.size), history) }, activeId = id) }
            write { transaction { putCategory(id, history.name, pos, dirty = true, synced = false, history.kind, history.puzzle); history.solves.forEachIndexed { i, s -> put(id, s, history.seqs[i]) } } }
        }
    }

    // ---- Trainer and Blind ----
    fun saveSets(sets: List<AlgSet>) { edit { it.copy(sets = sets) }; write { putDoc(SETS, Json.string(sets.map(LibraryFile::map)), true) } }
    fun saveSchemes(schemes: List<Scheme>) { edit { it.copy(schemes = schemes) }; write { putDoc(SCHEMES, Json.string(schemes.map(LibraryFile::map)), true) } }
    fun updateSet(id: String, block: (AlgSet) -> AlgSet) = saveSets(_state.value.sets.map { if (it.id == id) block(it) else it })

    // ---- Files ----
    /** Adds a library file (the web app's or a backup). Solves already here are kept as they are. */
    suspend fun importLibrary(input: Reader): Int = withContext(disk) {
        val file = LibraryFile.read(input)
        var added = 0
        database.transaction {
            val here = database.categories()
            for (category in file.categories) {
                val known = here.firstOrNull { it.id == category.id } ?: here.firstOrNull { it.kind == category.kind && it.puzzle == category.puzzle && it.name.equals(category.name, true) }
                val id = known?.id ?: category.id
                if (known == null) database.putCategory(category.id, category.name, here.size + file.categories.indexOf(category), dirty = false, synced = false, category.kind, category.puzzle)
                prefs.update { it.copy(hidden = it.hidden - category.id) }
                val rows = database.rows(id)
                val ids = rows.mapTo(HashSet()) { it.solve.id }
                var seq = rows.lastOrNull()?.seq ?: 0L
                for (solve in category.solves) if (ids.add(solve.id)) { database.put(id, solve, ++seq); added++ }
            }
            // The empty category made on first run has no reason to stay beside a real library.
            if (file.categories.any { it.solves.isNotEmpty() }) for (c in here) if (c.kind == Kind.Physical && !c.synced && file.categories.none { it.id == c.id } && database.rows(c.id).isEmpty()) database.removeCategory(c.id)
            if (file.algSets.isNotEmpty()) database.putDoc(SETS, Json.string(file.algSets.map(LibraryFile::map)), false)
            if (file.schemes.isNotEmpty()) database.putDoc(SCHEMES, Json.string(file.schemes.map(LibraryFile::map)), false)
        }
        reload()
        added
    }
    suspend fun importCsv(text: String, name: String, puzzle: Puzzle = Puzzle.named(name)): Int {
        val solves = withContext(Dispatchers.Default) { Csv.read(text).solves }
        createCategory(name, puzzle, solves)
        return solves.size
    }
    fun export(out: java.io.OutputStream) { val w = _state.value; LibraryFile.pack(Library(w.histories.map { Category(it.id, it.name, it.solves, it.kind, it.puzzle) }, w.sets, w.schemes), out) }

    companion object { const val SETS = "algSets"; const val SCHEMES = "blindSchemes"; private const val LAST = 1_000_000 }
}
