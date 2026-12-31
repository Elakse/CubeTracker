package com.elakse.cube.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.elakse.cube.core.Json
import com.elakse.cube.core.Kind
import com.elakse.cube.core.Penalty
import com.elakse.cube.core.Puzzle
import com.elakse.cube.core.Records
import com.elakse.cube.core.Solve
import com.elakse.cube.core.Video

/** The name of the empty library a new installation starts with. */
const val FIRST = "3x3"

/**
 * The library on disk. `seq` keeps the order inside a category. `dirty` marks what the
 * computer has not seen yet and `synced` what it already has, which is all a sync over WiFi needs.
 * For the cloud every row has `updated` (when it changed; the latest wins) and `unsent`, a solve also its
 * `place` (the same on every device; see [Records]) and `extra` (fields only others know), and `gone` what was removed.
 */
class Database(context: Context) : SQLiteOpenHelper(context, "library.db", null, 3) {
    override fun onConfigure(db: SQLiteDatabase) { db.enableWriteAheadLogging() }
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE categories(id TEXT PRIMARY KEY, name TEXT NOT NULL, pos INTEGER NOT NULL, dirty INTEGER NOT NULL DEFAULT 1, synced INTEGER NOT NULL DEFAULT 0, kind TEXT NOT NULL DEFAULT 'physical', puzzle TEXT NOT NULL DEFAULT '3x3')")
        db.execSQL("CREATE TABLE solves(id TEXT PRIMARY KEY, category TEXT NOT NULL, seq INTEGER NOT NULL, rawMs INTEGER NOT NULL, penalty TEXT NOT NULL, scramble TEXT NOT NULL, date INTEGER, note TEXT NOT NULL, video TEXT, dirty INTEGER NOT NULL DEFAULT 1, synced INTEGER NOT NULL DEFAULT 0, replay TEXT)")
        db.execSQL("CREATE INDEX solves_order ON solves(category, seq)")
        db.execSQL("CREATE TABLE removed(id TEXT PRIMARY KEY, category TEXT NOT NULL)")
        db.execSQL("CREATE TABLE docs(key TEXT PRIMARY KEY, json TEXT NOT NULL, dirty INTEGER NOT NULL DEFAULT 0)")
        forCloud(db)
    }
    private fun forCloud(db: SQLiteDatabase) {
        for (table in listOf("categories", "solves", "docs")) { db.execSQL("ALTER TABLE $table ADD COLUMN updated INTEGER NOT NULL DEFAULT 1"); db.execSQL("ALTER TABLE $table ADD COLUMN unsent INTEGER NOT NULL DEFAULT 1") }
        db.execSQL("ALTER TABLE solves ADD COLUMN place REAL"); db.execSQL("ALTER TABLE solves ADD COLUMN extra TEXT")
        db.execSQL("CREATE TABLE gone(type TEXT NOT NULL, category TEXT NOT NULL DEFAULT '', id TEXT NOT NULL, updated INTEGER NOT NULL, unsent INTEGER NOT NULL, PRIMARY KEY(type, category, id))")
        db.execSQL("CREATE INDEX solves_unsent ON solves(unsent)")
    }
    override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) {
        if (old < 2) {   // libraries gained a cube type and a kind, and virtual solves their moves
            db.execSQL("ALTER TABLE categories ADD COLUMN kind TEXT NOT NULL DEFAULT 'physical'")
            db.execSQL("ALTER TABLE categories ADD COLUMN puzzle TEXT NOT NULL DEFAULT '3x3'")
            db.execSQL("ALTER TABLE solves ADD COLUMN replay TEXT")
        }
        if (old < 3) forCloud(db)
    }

    class Row(val solve: Solve, val seq: Long, val dirty: Boolean, val synced: Boolean)
    class CategoryRow(val id: String, val name: String, val dirty: Boolean, val synced: Boolean, val kind: Kind, val puzzle: Puzzle) {
        /** Whether it can be the one a new installation starts with, which gives way to a real library while it is empty. Any other empty one was made on purpose. */
        val first get() = kind == Kind.Physical && !synced && puzzle == Puzzle.Three && name == FIRST
    }

    fun categories(): List<CategoryRow> = readableDatabase.rawQuery("SELECT id, name, dirty, synced, kind, puzzle FROM categories ORDER BY pos", null)
        .use { c -> buildList { while (c.moveToNext()) add(CategoryRow(c.getString(0), c.getString(1), c.getInt(2) == 1, c.getInt(3) == 1, Kind.of(c.getString(4)), Puzzle.of(c.getString(5)))) } }

    fun rows(category: String): List<Row> = readableDatabase
        .rawQuery("SELECT id, seq, rawMs, penalty, scramble, date, note, video, dirty, synced, replay FROM solves WHERE category = ? ORDER BY seq", arrayOf(category))
        .use { c -> ArrayList<Row>(c.count).apply { while (c.moveToNext()) add(row(c)) } }

    private fun row(c: Cursor) = Row(
        Solve(c.getInt(2), Penalty.of(c.getString(3)), c.getString(4), if (c.isNull(5)) null else c.getLong(5), c.getString(6), c.getString(0), c.getString(7)?.let(::video), c.getString(10)),
        c.getLong(1), c.getInt(8) == 1, c.getInt(9) == 1,
    )
    private fun video(text: String) = Json.parse(text).let { Video(it["mimeType"].text, it["size"].number.toLong(), it["width"].int, it["height"].int, it["fps"].int) }

    fun put(category: String, solve: Solve, seq: Long, dirty: Boolean = true, synced: Boolean? = null) {
        val values = ContentValues().apply {
            put("id", solve.id); put("category", category); put("seq", seq); put("rawMs", solve.rawMs); put("penalty", solve.penalty.code)
            put("scramble", solve.scramble); put("date", solve.date); put("note", solve.note); put("dirty", if (dirty) 1 else 0); put("replay", solve.replay)
            put("video", solve.video?.let { Json.string(mapOf("mimeType" to it.mimeType, "size" to it.size, "width" to it.width, "height" to it.height, "fps" to it.fps)) })
        }
        if (synced != null) values.put("synced", if (synced) 1 else 0)
        values.put("updated", now(SOLVE, category, solve.id)); values.put("unsent", 1)
        // Keep `synced` when only the solve itself changes.
        if (writableDatabase.update("solves", values, "id = ?", arrayOf(solve.id)) == 0) writableDatabase.insertOrThrow("solves", null, values)
        writableDatabase.delete("removed", "id = ?", arrayOf(solve.id))
        writableDatabase.delete("gone", "type = ? AND id = ?", arrayOf(SOLVE, solve.id))
    }
    /** The time to stamp a change with: always later than the version it replaces, whatever this phone's clock says. */
    private fun now(type: String, category: String, id: String): Long {
        val table = when (type) { SOLVE -> "solves WHERE id"; CATEGORY -> "categories WHERE id"; else -> "docs WHERE key" }
        val before = readableDatabase.rawQuery("SELECT max(coalesce((SELECT updated FROM $table = ?1), 0), coalesce((SELECT updated FROM gone WHERE type = ?2 AND category = ?3 AND id = ?1), 0))", arrayOf(id, type, category)).use { it.moveToFirst(); it.getLong(0) }
        return maxOf(System.currentTimeMillis(), before + 1)
    }

    /** Forgets a solve, remembering it only if the computer still has to be told. */
    fun remove(id: String, category: String) {
        val synced = readableDatabase.rawQuery("SELECT synced FROM solves WHERE id = ?", arrayOf(id)).use { it.moveToFirst() && it.getInt(0) == 1 }
        val time = now(SOLVE, category, id)
        writableDatabase.delete("solves", "id = ?", arrayOf(id))
        writableDatabase.insertWithOnConflict("gone", null, ContentValues().apply { put("type", SOLVE); put("category", category); put("id", id); put("updated", time); put("unsent", 1) }, SQLiteDatabase.CONFLICT_REPLACE)
        if (synced) writableDatabase.insertWithOnConflict("removed", null, ContentValues().apply { put("id", id); put("category", category) }, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun putCategory(id: String, name: String, pos: Int, dirty: Boolean, synced: Boolean, kind: Kind, puzzle: Puzzle) {
        val time = now(CATEGORY, "", id)
        writableDatabase.insertWithOnConflict("categories", null, ContentValues().apply { put("updated", time); put("unsent", 1); put("id", id); put("name", name); put("pos", pos); put("dirty", if (dirty) 1 else 0); put("synced", if (synced) 1 else 0); put("kind", kind.id); put("puzzle", puzzle.id) }, SQLiteDatabase.CONFLICT_REPLACE)
    }
    fun removeCategory(id: String) = transaction {
        writableDatabase.delete("solves", "category = ?", arrayOf(id))
        writableDatabase.delete("categories", "id = ?", arrayOf(id))
        writableDatabase.delete("removed", "category = ?", arrayOf(id))
    }

    fun doc(key: String): String? = readableDatabase.rawQuery("SELECT json FROM docs WHERE key = ?", arrayOf(key)).use { if (it.moveToFirst()) it.getString(0) else null }
    fun docDirty(key: String): Boolean = readableDatabase.rawQuery("SELECT dirty FROM docs WHERE key = ?", arrayOf(key)).use { it.moveToFirst() && it.getInt(0) == 1 }
    fun putDoc(key: String, json: String, dirty: Boolean) {
        val time = now(DOC, "", key)
        writableDatabase.insertWithOnConflict("docs", null, ContentValues().apply { put("updated", time); put("unsent", 1); put("key", key); put("json", json); put("dirty", if (dirty) 1 else 0) }, SQLiteDatabase.CONFLICT_REPLACE)
    }
    fun removed(): List<Pair<String, String>> = readableDatabase.rawQuery("SELECT id, category FROM removed", null).use { c -> buildList { while (c.moveToNext()) add(c.getString(0) to c.getString(1)) } }
    /** Takes a solve away without telling anyone: the computer already did. */
    fun erase(id: String) { writableDatabase.delete("solves", "id = ?", arrayOf(id)) }

    /** Moves every solve of a category into another and drops the empty one. */
    fun adopt(from: String, to: String) { writableDatabase.execSQL("UPDATE solves SET category = ?, dirty = 1 WHERE category = ?", arrayOf(to, from)); removeCategory(from) }

    class Unsent(val categories: List<CategoryRow>, val solves: List<Pair<String, Solve>>, val removed: List<Pair<String, String>>, val docs: Map<String, String>) {
        val empty get() = categories.isEmpty() && solves.isEmpty() && removed.isEmpty() && docs.isEmpty()
    }
    /** Everything the computer has not seen, at most a few thousand solves at a time. The phone's own virtual solves stay here: the computer has no place for them. */
    fun unsent(): Unsent = Unsent(
        categories().filter { it.dirty && it.kind != Kind.Phone },
        readableDatabase.rawQuery("SELECT id, seq, rawMs, penalty, scramble, date, note, video, dirty, synced, replay, category FROM solves WHERE dirty = 1 AND category NOT IN (SELECT id FROM categories WHERE kind = 'phone') ORDER BY category, seq LIMIT 4000", null)
            .use { c -> buildList { while (c.moveToNext()) add(c.getString(11) to row(c).solve) } },
        removed(), DOCS.filter(::docDirty).associateWith { doc(it)!! },
    )
    /** Marks what was sent, unless it changed again while travelling. */
    fun sent(out: Unsent) = transaction {
        for (c in out.categories) writableDatabase.execSQL("UPDATE categories SET dirty = 0, synced = 1 WHERE id = ? AND name = ?", arrayOf(c.id, c.name))
        for ((_, s) in out.solves) writableDatabase.execSQL("UPDATE solves SET synced = 1, dirty = CASE WHEN penalty = ? AND note = ? AND rawMs = ? THEN 0 ELSE 1 END WHERE id = ?", arrayOf<Any>(s.penalty.code, s.note, s.rawMs, s.id))
        for ((id, _) in out.removed) writableDatabase.delete("removed", "id = ?", arrayOf(id))
        for ((key, json) in out.docs) writableDatabase.execSQL("UPDATE docs SET dirty = 0 WHERE key = ? AND json = ?", arrayOf(key, json))
    }

    // ---- The cloud ----
    /** What it has not seen, as records, categories first. Solves get their place here the first time they travel. */
    fun records(limit: Int): List<Records.Record> = transaction {
        val out = ArrayList<Records.Record>(); val kinds = HashMap<String, Kind>()
        readableDatabase.rawQuery("SELECT id, name, pos, kind, puzzle, updated, unsent FROM categories ORDER BY pos", null).use { c -> while (c.moveToNext()) { val kind = Kind.of(c.getString(3)); kinds[c.getString(0)] = kind; if (c.getInt(6) == 1) out += Records.category(c.getString(0), c.getString(1), c.getInt(2), kind, Puzzle.of(c.getString(4)), c.getLong(5)) } }
        for (id in kinds.keys) settle(id)
        readableDatabase.rawQuery("SELECT id, seq, rawMs, penalty, scramble, date, note, video, dirty, synced, replay, category, place, extra, updated FROM solves WHERE unsent = 1 LIMIT ?", arrayOf((limit - out.size).coerceAtLeast(0).toString()))
            .use { c -> while (c.moveToNext()) { val category = c.getString(11); out += Records.solve(row(c).solve, category, kinds[category] ?: continue, c.getDouble(12), c.getString(13), c.getLong(14)) } }
        readableDatabase.rawQuery("SELECT key, json, updated FROM docs WHERE unsent = 1", null).use { c -> while (c.moveToNext()) out += Records.Record(DOC, c.getString(0), "", c.getLong(2), Json.parse(c.getString(1))) }
        readableDatabase.rawQuery("SELECT type, category, id, updated FROM gone WHERE unsent = 1 LIMIT ?", arrayOf(limit.toString())).use { c -> while (c.moveToNext()) out += Records.Record(c.getString(0), c.getString(2), c.getString(1), c.getLong(3), null) }
        out.take(limit)
    }
    /** Marks what was sent, unless it changed again while travelling. */
    fun delivered(records: List<Records.Record>) = transaction {
        for (r in records) if (r.data == null) writableDatabase.execSQL("UPDATE gone SET unsent = 0 WHERE type = ? AND category = ? AND id = ? AND updated = ?", arrayOf<Any>(r.type, r.category, r.id, r.updated))
            else writableDatabase.execSQL("UPDATE ${TABLES.getValue(r.type)} = ? AND updated = ?", arrayOf<Any>(r.id, r.updated))
    }
    /** Which of these solves were removed here. */
    fun removedAmong(ids: Set<String>): List<String> = readableDatabase.rawQuery("SELECT id FROM gone WHERE type = ?", arrayOf(SOLVE)).use { c -> buildList { while (c.moveToNext()) c.getString(0).let { if (it in ids) add(it) } } }
    /** For another account: everything here counts as new again. */
    fun resend() = transaction { for (table in listOf("categories", "solves", "docs")) writableDatabase.execSQL("UPDATE $table SET unsent = 1"); writableDatabase.execSQL("DELETE FROM gone") }

    /** Gives a place to the solves of a category that have none, in the order they are in. */
    private fun settle(category: String) {
        val waiting = readableDatabase.rawQuery("SELECT 1 FROM solves WHERE category = ? AND place IS NULL LIMIT 1", arrayOf(category)).use { it.moveToFirst() }
        if (!waiting) return
        var last: Double? = null; val set = writableDatabase.compileStatement("UPDATE solves SET place = ? WHERE id = ?")
        readableDatabase.rawQuery("SELECT id, date, place FROM solves WHERE category = ? ORDER BY seq", arrayOf(category)).use { c ->
            while (c.moveToNext()) {
                if (!c.isNull(2) && (last == null || c.getDouble(2) > last!!)) { last = c.getDouble(2); continue }
                val place = Records.place(if (c.isNull(1)) null else c.getLong(1), last); last = place
                set.bindDouble(1, place); set.bindString(2, c.getString(0)); set.executeUpdateDelete()
            }
        }
    }

    /** Takes in what other devices did; the later of two versions stays. [hidden] categories were taken off this phone. True when something changed. */
    fun merge(records: List<Records.Record>, hidden: Set<String>): Boolean = transaction {
        val touched = HashSet<String>(); val here = categories().mapTo(HashSet()) { it.id }; var any = false
        for (r in records.sortedBy { ORDER.indexOf(it.type) }) {
            if (r.type !in ORDER || r.id in hidden || r.category in hidden) continue
            val mine = readableDatabase.rawQuery("SELECT max(coalesce((SELECT updated FROM ${LOOK.getValue(r.type)} = ?1), 0), coalesce((SELECT updated FROM gone WHERE type = ?2 AND category = ?3 AND id = ?1), 0))", arrayOf(r.id, r.type, r.category)).use { it.moveToFirst(); it.getLong(0) }
            if (r.updated <= mine) continue
            val data = r.data
            if (data == null) {
                if (r.type == CATEGORY) { removeCategory(r.id); here -= r.id } else if (r.type == SOLVE) { writableDatabase.delete("solves", "id = ?", arrayOf(r.id)); touched += r.category }
                writableDatabase.insertWithOnConflict("gone", null, ContentValues().apply { put("type", r.type); put("category", r.category); put("id", r.id); put("updated", r.updated); put("unsent", 0) }, SQLiteDatabase.CONFLICT_REPLACE)
            } else when (r.type) {
                CATEGORY -> {
                    val kind = Records.kind(data); val puzzle = Puzzle.of(data["puzzle"].textOrNull)
                    // The empty one a new installation starts with gives way to the real one.
                    if (mine == 0L && kind == Kind.Physical) for (c in categories()) if (c.kind == kind && c.puzzle == puzzle && !c.synced && c.name.equals(data["name"].text, true) && rows(c.id).isEmpty()) removeCategory(c.id)
                    val was = categories().firstOrNull { it.id == r.id }
                    putCategory(r.id, data["name"].text, data["pos"].int.coerceAtMost(FURTHEST) + if (kind == Kind.Phone) LAST else 0, dirty = false, synced = was?.synced ?: false, kind, puzzle)
                    stamp(r); here += r.id
                }
                SOLVE -> {
                    if (r.category !in here) continue
                    val solve = Records.solve(r)
                    put(r.category, solve, FURTHEST.toLong(), dirty = false)
                    writableDatabase.execSQL("UPDATE solves SET place = ?, extra = ? WHERE id = ?", arrayOf<Any?>(data["seq"].number, Records.extra(data), r.id))
                    stamp(r); touched += r.category
                }
                else -> { putDoc(r.id, Json.string(data.raw), false); stamp(r) }
            }
            any = true
        }
        for (category in touched) arrange(category)
        any
    }
    private fun stamp(r: Records.Record) = writableDatabase.execSQL("UPDATE ${TABLES.getValue(r.type).replace("unsent = 0", "unsent = 0, updated = ${r.updated}")} = ?", arrayOf(r.id))
    /** Puts a category in the order of its places. */
    private fun arrange(category: String) {
        settle(category)
        val set = writableDatabase.compileStatement("UPDATE solves SET seq = ? WHERE id = ?"); var at = 0L
        readableDatabase.rawQuery("SELECT id, seq FROM solves WHERE category = ? ORDER BY place, id", arrayOf(category)).use { c -> while (c.moveToNext()) { at++; if (c.getLong(1) != at) { set.bindLong(1, at); set.bindString(2, c.getString(0)); set.executeUpdateDelete() } } }
    }

    inline fun <T> transaction(block: () -> T): T {
        writableDatabase.beginTransaction()
        try { return block().also { writableDatabase.setTransactionSuccessful() } } finally { writableDatabase.endTransaction() }
    }
    private companion object {
        val DOCS = listOf(Store.SETS, Store.SCHEMES)
        const val CATEGORY = Records.CATEGORY; const val SOLVE = Records.SOLVE; const val DOC = Records.DOC
        val ORDER = listOf(CATEGORY, DOC, SOLVE)
        val TABLES = mapOf(CATEGORY to "categories SET unsent = 0 WHERE id", SOLVE to "solves SET unsent = 0 WHERE id", DOC to "docs SET unsent = 0 WHERE key")
        val LOOK = mapOf(CATEGORY to "categories WHERE id", SOLVE to "solves WHERE id", DOC to "docs WHERE key")
        /** After every category of the computer; and further than any solve is counted. */
        const val LAST = 1_000_000; const val FURTHEST = 999_999
    }
}
