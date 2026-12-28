package com.elakse.cube.core

import java.io.Reader
import java.time.Instant

/** The web app's `.cubetracker.json`: read to bring a history over, written as the phone's backup. */
object LibraryFile {
    fun date(ms: Long): String = Instant.ofEpochMilli(ms).toString().let { if ('.' in it) it else it.replace("Z", ".000Z") }
    fun dateOrNull(text: String?): Long? = text?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }

    /** Reads a library. A virtual category is the computer's unless it says it was made on a phone. */
    fun read(input: Reader): Library {
        val json = JsonReader(input)
        val categories = mutableListOf<Category>()
        var sets = emptyList<AlgSet>(); var schemes = emptyList<Scheme>(); var revision = 0L; var known = false
        json.obj { key ->
            when (key) {
                "categories" -> { known = true; json.array {
                    var id = ""; var name = ""; var type = "physical"; var device = ""; var puzzle: String? = null; val solves = ArrayList<Solve>()
                    json.obj { field ->
                        when (field) {
                            "id" -> id = json.read().text
                            "name" -> name = json.read().text
                            "type" -> type = json.read().textOrNull ?: "physical"
                            "device" -> device = json.read().text
                            "puzzle" -> puzzle = json.read().textOrNull
                            "solves" -> json.array { solves += solve(json.read()) }
                            else -> json.skip()
                        }
                    }
                    val kind = if (type != "virtual") Kind.Physical else if (device == "phone") Kind.Phone else Kind.Computer
                    categories += Category(id, name, solves, kind, Puzzle.of(puzzle))
                } }
                "algSets" -> sets = json.read().list.map(::algSet)
                "blindSchemes" -> schemes = json.read().list.map(::scheme)
                "revision" -> revision = json.read().number.toLong()
                else -> json.skip()
            }
        }
        require(known) { "This is not a CubeTracker library" }
        return Library(categories, sets, schemes, revision)
    }

    fun solve(j: Json) = Solve(
        j["rawMs"].int, Penalty.of(j["penalty"].textOrNull), j["scramble"].text, dateOrNull(j["date"].textOrNull), j["note"].text,
        j["id"].textOrNull ?: newId(),
        j["video"].takeIf { it.exists }?.let { Video(it["mimeType"].text, it["size"].number.toLong(), it["width"].int, it["height"].int, it["fps"].int) },
        j["reconstruction"].takeIf { it.exists }?.let(Replay::read)?.text,
    )
    fun algSet(j: Json) = AlgSet(
        j["id"].text, j["name"].text, j["groups"].list.map { AlgGroup(it["id"].text, it["name"].text) },
        j["cases"].list.map { c ->
            val s = c["stats"]
            AlgCase(c["id"].text, c["name"].text, c["groupId"].textOrNull, c["favoriteId"].textOrNull, c["algs"].list.map { CaseAlg(it["id"].text, it["moves"].text) },
                CaseStats(s["attempts"].int, s["best"].numberOrNull, s["total"].number, s["last"].numberOrNull, s["lastDate"].textOrNull))
        }.filter { it.algs.isNotEmpty() }, j["builtin"].textOrNull,
    )
    fun scheme(j: Json) = Scheme(j["id"].text, j["name"].text, Method.of(j["method"].textOrNull), j["letters"].entries.mapValues { it.value.text.uppercase() }, j["builtin"].textOrNull)

    /** The fields the phone knows about; the computer keeps any others it already had. The moves of a virtual solve never change, so they only travel in a backup. */
    fun map(s: Solve, kind: Kind = Kind.Physical, replay: Boolean = false): Map<String, Any?> = buildMap {
        put("id", s.id); put("rawMs", s.rawMs); put("penalty", s.penalty.code); put("scramble", s.scramble)
        put("date", s.date?.let(::date)); put("note", s.note); put("source", if (kind.virtual) "virtual" else "physical")
        if (replay && s.replay != null) put("reconstruction", Replay.of(s.replay).map())
    }
    fun map(s: AlgSet): Map<String, Any?> = mapOf(
        "id" to s.id, "name" to s.name, "builtin" to s.builtin, "groups" to s.groups.map { mapOf("id" to it.id, "name" to it.name) },
        "cases" to s.cases.map { c ->
            mapOf("id" to c.id, "name" to c.name, "groupId" to c.groupId, "favoriteId" to c.favoriteId, "algs" to c.algs.map { mapOf("id" to it.id, "moves" to it.moves) },
                "stats" to mapOf("attempts" to c.stats.attempts, "best" to c.stats.best, "total" to c.stats.total, "last" to c.stats.last, "lastDate" to c.stats.lastDate))
        },
    )
    fun map(s: Scheme): Map<String, Any?> = buildMap {
        put("id", s.id); put("name", s.name); put("method", s.method.key); put("letters", s.letters); if (s.builtin != null) put("builtin", s.builtin)
    }

    fun write(library: Library, out: Appendable) = Json.write(
        mapOf(
            "version" to 1, "revision" to library.revision,
            "categories" to library.categories.map { c -> buildMap {
                put("id", c.id); put("name", c.name); put("type", if (c.kind.virtual) "virtual" else "physical"); put("puzzle", c.puzzle.id)
                if (c.kind == Kind.Phone) put("device", "phone")
                put("solves", c.solves.asSequence().map { map(it, c.kind, replay = true) }.asIterable())
            } },
            "algSets" to library.algSets.map(::map), "blindSchemes" to library.schemes.map(::map),
        ), out,
    )
}
