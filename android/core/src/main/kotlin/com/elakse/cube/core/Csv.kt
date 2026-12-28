package com.elakse.cube.core

import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The four-column CSV shared with the web app, CubeDesk and others: Index, Time, Scramble, Date. Newest first. */
object Csv {
    class Imported(val solves: List<Solve>, val undated: Int)

    fun rows(source: String): List<List<String>> {
        val text = source.removePrefix("\uFEFF")
        val rows = mutableListOf<List<String>>(); var row = mutableListOf<String>(); val cell = StringBuilder(); var quoted = false
        fun endCell() { row += cell.toString(); cell.clear() }
        fun endRow() { endCell(); if (row.any { it.isNotBlank() }) rows += row; row = mutableListOf() }
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                c == '"' && quoted && text.getOrNull(i + 1) == '"' -> { cell.append('"'); i++ }
                c == '"' -> { require(quoted || cell.isEmpty()) { "Unexpected quote in the file" }; quoted = !quoted }
                quoted -> cell.append(c)
                c == ',' -> endCell()
                c == '\n' || c == '\r' -> { if (c == '\r' && text.getOrNull(i + 1) == '\n') i++; endRow() }
                else -> cell.append(c)
            }
            i++
        }
        require(!quoted) { "The file has an unclosed quote" }
        endRow()
        return rows
    }

    private val LEGACY = listOf("M/d/yyyy, h:mm:ss a", "M/d/yyyy h:mm:ss a", "yyyy-MM-dd HH:mm:ss", "M/d/yyyy, H:mm:ss", "yyyy-MM-dd'T'HH:mm:ss").map { DateTimeFormatter.ofPattern(it, Locale.US) }
    private fun date(text: String): Long? {
        val t = text.trim().replace('\u202f', ' ')
        LibraryFile.dateOrNull(t)?.let { return it }
        runCatching { return OffsetDateTime.parse(t).toInstant().toEpochMilli() }
        for (format in LEGACY) runCatching { return LocalDateTime.parse(t, format).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() }
        return null
    }

    /** Reads every row or none: a file with invalid rows is rejected saying which ones. */
    fun read(text: String): Imported {
        val rows = rows(text)
        require(rows.size > 1) { "The file has no solves" }
        val header = rows[0].map { it.trim().lowercase() }
        val time = header.indexOf("time"); val scramble = header.indexOf("scramble"); val date = header.indexOf("date"); val index = header.indexOf("index")
        require(time >= 0 && scramble >= 0 && date >= 0) { "Expected the columns Time, Scramble and Date" }
        val bad = mutableListOf<Int>(); var undated = 0
        val read = rows.drop(1).mapIndexedNotNull { i, row ->
            runCatching {
                val t = Times.parse(row[time])
                val whenText = if (date == header.lastIndex && row.size > header.size) row.drop(date).joinToString(",") else row.getOrElse(date) { "" }
                val ms = date(whenText).also { if (it == null) undated++ }
                (row.getOrNull(index)?.toIntOrNull() ?: (i + 1)) to Solve(t.rawMs, t.penalty, row.getOrElse(scramble) { "" }.trim(), ms)
            }.onFailure { bad += i + 2 }.getOrNull()
        }
        require(bad.isEmpty()) { "${bad.size} invalid rows: ${bad.take(5).joinToString()}" }
        val sorted = if (undated == 0) read.sortedWith(compareBy({ it.second.date }, { it.first })) else read.sortedBy { it.first }
        return Imported(sorted.map { it.second }, undated)
    }

    fun write(solves: List<Solve>): String = buildString {
        append("Index,Time,Scramble,Date\r\n")
        for (i in solves.indices.reversed()) {
            val s = solves[i]
            val time = if (s.penalty == Penalty.Dnf) "DNF" else String.format(Locale.US, if (s.rawMs % 10 == 0) "%.2f" else "%.3f", s.value) + if (s.penalty == Penalty.Plus2) "+" else ""
            append(listOf("${i + 1}", time, s.scramble, s.date?.let(LibraryFile::date).orEmpty()).joinToString(",") { "\"" + it.replace("\"", "\"\"") + "\"" }).append("\r\n")
        }
    }
}
