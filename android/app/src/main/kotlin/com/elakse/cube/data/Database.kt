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
import com.elakse.cube.core.Solve
import com.elakse.cube.core.Video

/**
 * The library on disk. `seq` keeps the order inside a category. `dirty` marks what the
 * computer has not seen yet and `synced` what it already has, which is all a sync needs.
 */
class Database(context: Context) : SQLiteOpenHelper(context, "library.db", null, 2) {
    override fun onConfigure(db: SQLiteDatabase) { db.enableWriteAheadLogging() }
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE categories(id TEXT PRIMARY KEY, name TEXT NOT NULL, pos INTEGER NOT NULL, dirty INTEGER NOT NULL DEFAULT 1, synced INTEGER NOT NULL DEFAULT 0, kind TEXT NOT NULL DEFAULT 'physical', puzzle TEXT NOT NULL DEFAULT '3x3')")
        db.execSQL("CREATE TABLE solves(id TEXT PRIMARY KEY, category TEXT NOT NULL, seq INTEGER NOT NULL, rawMs INTEGER NOT NULL, penalty TEXT NOT NULL, scramble TEXT NOT NULL, date INTEGER, note TEXT NOT NULL, video TEXT, dirty INTEGER NOT NULL DEFAULT 1, synced INTEGER NOT NULL DEFAULT 0, replay TEXT)")
        db.execSQL("CREATE INDEX solves_order ON solves(category, seq)")
        db.execSQL("CREATE TABLE removed(id TEXT PRIMARY KEY, category TEXT NOT NULL)")
        db.execSQL("CREATE TABLE docs(key TEXT PRIMARY KEY, json TEXT NOT NULL, dirty INTEGER NOT NULL DEFAULT 0)")
    }
    override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) {
        if (old < 2) {   // libraries gained a cube type and a kind, and virtual solves their moves
            db.execSQL("ALTER TABLE categories ADD COLUMN kind TEXT NOT NULL DEFAULT 'physical'")
            db.execSQL("ALTER TABLE categories ADD COLUMN puzzle TEXT NOT NULL DEFAULT '3x3'")
            db.execSQL("ALTER TABLE solves ADD COLUMN replay TEXT")
        }
    }

    class Row(val solve: Solve, val seq: Long, val dirty: Boolean, val synced: Boolean)
    class CategoryRow(val id: String, val name: String, val dirty: Boolean, val synced: Boolean, val kind: Kind, val puzzle: Puzzle)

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
        // Keep `synced` when only the solve itself changes.
        if (writableDatabase.update("solves", values, "id = ?", arrayOf(solve.id)) == 0) writableDatabase.insertOrThrow("solves", null, values)
        writableDatabase.delete("removed", "id = ?", arrayOf(solve.id))
    }

    /** Forgets a solve, remembering it only if the computer still has to be told. */
    fun remove(id: String, category: String) {
        val synced = readableDatabase.rawQuery("SELECT synced FROM solves WHERE id = ?", arrayOf(id)).use { it.moveToFirst() && it.getInt(0) == 1 }
        writableDatabase.delete("solves", "id = ?", arrayOf(id))
        if (synced) writableDatabase.insertWithOnConflict("removed", null, ContentValues().apply { put("id", id); put("category", category) }, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun putCategory(id: String, name: String, pos: Int, dirty: Boolean, synced: Boolean, kind: Kind, puzzle: Puzzle) {
        writableDatabase.insertWithOnConflict("categories", null, ContentValues().apply { put("id", id); put("name", name); put("pos", pos); put("dirty", if (dirty) 1 else 0); put("synced", if (synced) 1 else 0); put("kind", kind.id); put("puzzle", puzzle.id) }, SQLiteDatabase.CONFLICT_REPLACE)
    }
    fun removeCategory(id: String) = transaction {
        writableDatabase.delete("solves", "category = ?", arrayOf(id))
        writableDatabase.delete("categories", "id = ?", arrayOf(id))
        writableDatabase.delete("removed", "category = ?", arrayOf(id))
    }

    fun doc(key: String): String? = readableDatabase.rawQuery("SELECT json FROM docs WHERE key = ?", arrayOf(key)).use { if (it.moveToFirst()) it.getString(0) else null }
    fun docDirty(key: String): Boolean = readableDatabase.rawQuery("SELECT dirty FROM docs WHERE key = ?", arrayOf(key)).use { it.moveToFirst() && it.getInt(0) == 1 }
    fun putDoc(key: String, json: String, dirty: Boolean) {
        writableDatabase.insertWithOnConflict("docs", null, ContentValues().apply { put("key", key); put("json", json); put("dirty", if (dirty) 1 else 0) }, SQLiteDatabase.CONFLICT_REPLACE)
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

    inline fun <T> transaction(block: () -> T): T {
        writableDatabase.beginTransaction()
        try { return block().also { writableDatabase.setTransactionSuccessful() } } finally { writableDatabase.endTransaction() }
    }
    private companion object { val DOCS = listOf(Store.SETS, Store.SCHEMES) }
}
