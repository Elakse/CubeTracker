package com.elakse.cube.core

/**
 * The library as the cloud moves it: one record for each category, solve and document, described in
 * `CT/docs/library-schema.md`. The web app writes and reads the same ones.
 */
object Records {
    /** [updated] is when it last changed, in ms: the latest wins. [data] is null when it was removed. */
    class Record(val type: String, val id: String, val category: String, val updated: Long, val data: Json?) {
        fun map(): Map<String, Any?> = buildMap {
            put("type", type); put("id", id); if (category.isNotEmpty()) put("category", category); put("updated", updated)
            if (data == null) put("removed", true) else put("data", data.raw)
        }
    }
    const val CATEGORY = "category"; const val SOLVE = "solve"; const val DOC = "doc"

    fun read(j: Json) = Record(j["type"].text, j["id"].text, j["category"].text, j["updated"].number.toLong(), if (j["removed"].bool) null else j["data"])

    fun category(id: String, name: String, pos: Int, kind: Kind, puzzle: Puzzle, updated: Long) = Record(CATEGORY, id, "", updated, Json(buildMap {
        put("name", name); put("pos", pos); put("kind", if (kind.virtual) "virtual" else "physical"); put("puzzle", puzzle.id); if (kind == Kind.Phone) put("device", "phone")
    }))
    fun kind(data: Json) = if (data["kind"].text != "virtual") Kind.Physical else if (data["device"].text == "phone") Kind.Phone else Kind.Computer

    /** [place] orders the solves of a category on every device; [extra] is what this phone does not understand but keeps. */
    fun solve(solve: Solve, category: String, kind: Kind, place: Double, extra: String?, updated: Long) = Record(SOLVE, solve.id, category, updated, Json(buildMap {
        if (extra != null) for ((key, value) in Json.parse(extra).entries) put(key, value.raw)
        putAll(LibraryFile.map(solve, kind, replay = true) - "id"); put("seq", place)
        solve.video?.let { put("video", LibraryFile.map(it)) }
    }))
    fun solve(record: Record): Solve = LibraryFile.solve(Json(record.data!!.entries.mapValues { it.value.raw } + ("id" to record.id)))
    fun extra(data: Json): String? = data.entries.filterKeys { it !in KNOWN }.mapValues { it.value.raw }.takeIf { it.isNotEmpty() }?.let(Json::string)
    private val KNOWN = setOf("rawMs", "penalty", "scramble", "date", "note", "source", "reconstruction", "video", "seq")

    /** Where a solve goes after [last]: its own date when that is later, or right behind. */
    fun place(date: Long?, last: Double?): Double = if (last == null) date?.toDouble() ?: 0.0 else if (date != null && date > last) date.toDouble() else last + STEP
    private const val STEP = 1.0 / 1024
}
