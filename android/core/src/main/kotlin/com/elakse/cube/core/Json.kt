package com.elakse.cube.core

import java.io.Reader

/** A small JSON value. Missing keys read as null, so optional fields need no special care. */
@JvmInline
value class Json(val raw: Any?) {
    operator fun get(key: String) = Json((raw as? Map<*, *>)?.get(key))
    val list: List<Json> get() = (raw as? List<*>)?.map { Json(it) } ?: emptyList()
    val entries: Map<String, Json> get() = (raw as? Map<*, *>)?.entries?.associate { it.key as String to Json(it.value) } ?: emptyMap()
    val exists get() = raw != null
    val textOrNull get() = raw as? String
    val text get() = textOrNull.orEmpty()
    val numberOrNull get() = raw as? Double
    val number get() = numberOrNull ?: 0.0
    val int get() = number.toInt()
    val bool get() = raw == true

    companion object {
        fun parse(text: String) = JsonReader(text.reader()).read()
        fun quote(s: String): String = buildString(s.length + 2) {
            append('"')
            for (c in s) when (c) {
                '"' -> append("\\\""); '\\' -> append("\\\\"); '\n' -> append("\\n"); '\r' -> append("\\r"); '\t' -> append("\\t")
                else -> if (c < ' ') append("\\u%04x".format(c.code)) else append(c)
            }
            append('"')
        }
        /** Maps, lists, strings, numbers, booleans and null. */
        fun write(value: Any?, out: Appendable) {
            when (value) {
                null -> out.append("null")
                is Json -> write(value.raw, out)
                is String -> out.append(quote(value))
                is Double -> out.append(if (value % 1.0 == 0.0 && kotlin.math.abs(value) < 1e15) value.toLong().toString() else value.toString())
                is Number, is Boolean -> out.append(value.toString())
                is Map<*, *> -> { out.append('{'); var first = true; for ((k, v) in value) { if (!first) out.append(','); first = false; out.append(quote(k as String)).append(':'); write(v, out) }; out.append('}') }
                is Iterable<*> -> { out.append('['); var first = true; for (v in value) { if (!first) out.append(','); first = false; write(v, out) }; out.append(']') }
                else -> error("Cannot write ${value::class}")
            }
        }
        fun string(value: Any?) = StringBuilder().also { write(value, it) }.toString()
    }
}

/** Streams JSON: large arrays can be walked one element at a time instead of being held whole. */
class JsonReader(private val input: Reader) {
    private val buffer = CharArray(1 shl 16)
    private var size = 0
    private var at = 0

    private fun peek(): Int { if (at == size) { size = input.read(buffer); at = 0; if (size <= 0) { size = 0; return -1 } }; return buffer[at].code }
    private fun next(): Char { val c = peek(); require(c >= 0) { "The file ends too soon" }; at++; return c.toChar() }
    private fun space() { while (true) { val c = peek(); if (c == 32 || c == 10 || c == 13 || c == 9 || c == 0xFEFF) at++ else return } }
    private fun expect(c: Char) { space(); val n = next(); require(n == c) { "Unexpected '$n' in JSON" } }

    fun read(): Json { space(); return Json(value()) }

    /** Calls [field] for every key; it must consume the value with [read], [skip], [obj] or [array]. */
    fun obj(field: (String) -> Unit) {
        expect('{'); space()
        if (peek() == '}'.code) { at++; return }
        while (true) { space(); val key = string(); expect(':'); field(key); space(); if (next() == '}') return }
    }
    fun array(element: () -> Unit) {
        expect('['); space()
        if (peek() == ']'.code) { at++; return }
        while (true) { element(); space(); if (next() == ']') return }
    }
    fun isNull(): Boolean { space(); if (peek() != 'n'.code) return false; value(); return true }
    fun skip() {
        space()
        when (peek().toChar()) { '{' -> obj { skip() }; '[' -> array { skip() }; else -> value() }
    }

    private fun value(): Any? = when (val c = peek().toChar()) {
        '{' -> LinkedHashMap<String, Any?>().also { map -> obj { map[it] = read().raw } }
        '[' -> ArrayList<Any?>().also { list -> array { list += read().raw } }
        '"' -> string()
        't' -> { word("true"); true }
        'f' -> { word("false"); false }
        'n' -> { word("null"); null }
        else -> { require(c == '-' || c.isDigit()) { "Unexpected '$c' in JSON" }; number() }
    }
    private fun word(w: String) { for (c in w) require(next() == c) { "Bad JSON" } }
    private fun number(): Double { val s = StringBuilder(); while (true) { val c = peek(); if (c < 0 || c.toChar() !in "+-.eE0123456789") break; s.append(next()) }; return s.toString().toDouble() }
    private fun string(): String {
        require(next() == '"') { "Bad JSON text" }
        val s = StringBuilder()
        while (true) when (val c = next()) {
            '"' -> return s.toString()
            '\\' -> when (val e = next()) {
                'n' -> s.append('\n'); 't' -> s.append('\t'); 'r' -> s.append('\r'); 'b' -> s.append('\b'); 'f' -> s.append('\u000c')
                'u' -> s.append(String(CharArray(4) { next() }).toInt(16).toChar())
                else -> s.append(e)
            }
            else -> s.append(c)
        }
    }
}
