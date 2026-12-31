package com.elakse.cube.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.elakse.cube.core.Json
import com.elakse.cube.core.Kind
import com.elakse.cube.core.Library
import com.elakse.cube.core.LibraryFile
import com.elakse.cube.core.Merge
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.URL
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Keeps this phone and the computer's library the same, both ways, over the home network.
 * It talks to `tools/bridge.mjs`; the exchange is described in docs/sync.md.
 *
 * Temporary: once the cloud is in use ([Cloud]) this goes away, with the bridge and its sheet. docs/sync.md lists what to take out.
 */
class Sync(private val context: Context, private val store: Store, private val prefs: Prefs) {
    enum class Status { Off, Working, Done, Away, Refused }
    private class Http(val code: Int, message: String) : IOException(message)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val one = Mutex()
    private var soon: Job? = null
    private val _status = MutableStateFlow(if (prefs.value.computer == null) Status.Off else Status.Away)
    val status: StateFlow<Status> = _status

    init { store.listeners += { later() } }

    /** After a change: waits for a quiet moment so a run of solves travels together. */
    fun later() { if (prefs.value.computer == null) return; soon?.cancel(); soon = scope.launch { delay(5000); run() } }
    fun now() { if (prefs.value.computer != null) scope.launch { run() } }
    fun forget() { prefs.update { it.copy(computer = null, computerKey = null, lastSync = 0, revision = 0) }; _status.value = Status.Off }

    // ---- Finding the computer ----
    /** Asks the whole network who is there; the bridge answers with its address. */
    suspend fun find(): String? = withContext(Dispatchers.IO) {
        runCatching {
            DatagramSocket().use { socket ->
                socket.broadcast = true; socket.soTimeout = 700
                val hello = "CUBETRACKER?".toByteArray()
                repeat(4) {
                    for (address in broadcasts()) runCatching { socket.send(DatagramPacket(hello, hello.size, address, PORT)) }
                    try {
                        val answer = DatagramPacket(ByteArray(64), 64); socket.receive(answer)
                        if (String(answer.data, 0, answer.length).startsWith("CUBETRACKER ")) return@runCatching "${answer.address.hostAddress}:$PORT"
                    } catch (_: SocketTimeoutException) {}
                }
                null
            }
        }.getOrNull()
    }
    private fun broadcasts(): List<InetAddress> = java.net.NetworkInterface.getNetworkInterfaces().toList().filter { it.isUp && !it.isLoopback }.flatMap { it.interfaceAddresses }.mapNotNull { it.broadcast } + InetAddress.getByName("255.255.255.255")

    /** Trades the code shown on the computer for a key that lasts. */
    suspend fun pair(address: String, code: String): Boolean = withContext(Dispatchers.IO) {
        val host = if (':' in address) address.trim() else "${address.trim()}:$PORT"
        runCatching {
            val answer = Json.parse(call(host, "POST", "/pair", mapOf("code" to code, "name" to android.os.Build.MODEL), null) { it.reader().readText() })
            prefs.update { it.copy(computer = host, computerKey = answer["key"].text, revision = 0, lastSync = 0) }
        }.isSuccess.also { if (it) now() }
    }

    private fun <T> call(host: String, method: String, path: String, body: Any?, key: String?, read: (java.io.InputStream) -> T): T {
        val c = URL("http://$host$path").openConnection() as HttpURLConnection
        try {
            c.requestMethod = method; c.connectTimeout = 2500; c.readTimeout = 60_000
            c.setRequestProperty("Accept-Encoding", "gzip"); if (key != null) c.setRequestProperty("X-Cube-Key", key)
            if (body != null) {
                c.doOutput = true; c.setRequestProperty("Content-Type", "application/json"); c.setRequestProperty("Content-Encoding", "gzip"); c.setChunkedStreamingMode(0)
                GZIPOutputStream(c.outputStream).writer().use { Json.write(body, it) }
            }
            if (c.responseCode !in 200..299) throw Http(c.responseCode, "HTTP ${c.responseCode}")
            return (if (c.contentEncoding == "gzip") GZIPInputStream(c.inputStream) else c.inputStream).use(read)
        } finally { c.disconnect() }
    }

    private fun wifi(): Boolean = (context.getSystemService(ConnectivityManager::class.java)).let { it.getNetworkCapabilities(it.activeNetwork)?.run { hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) } == true }

    /** Silent while the cloud does the work, so nothing travels twice. */
    var paused: () -> Boolean = { false }
    private suspend fun run() = one.withLock {
        if (paused()) return@withLock
        val host = prefs.value.computer ?: return@withLock; val key = prefs.value.computerKey
        if (!wifi()) { _status.value = Status.Away; return@withLock }
        _status.value = Status.Working
        _status.value = try {
            repeat(5) {
                if (exchange(host, key)) { prefs.update { it.copy(lastSync = System.currentTimeMillis()) }; return@withLock run { _status.value = Status.Done } }
            }
            Status.Away
        } catch (e: Http) { if (e.code == 401) Status.Refused else Status.Away } catch (e: Exception) { android.util.Log.w("CubeTracker", "Sync stopped: $e"); Status.Away }
    }

    /** One round: take what is new there, send what is new here. True once both sides agree. */
    private suspend fun exchange(host: String, key: String?): Boolean {
        val known = prefs.value.revision
        try { val library = call(host, "GET", "/library?known=$known", null, key) { LibraryFile.read(it.bufferedReader()) }; withContext(store.disk) { take(library) }; prefs.update { it.copy(revision = library.revision) }; store.reload() }
        catch (e: Http) { if (e.code != 304) throw e }

        val out = withContext(store.disk) { store.database.unsent() }
        if (out.empty) return true
        val kinds = withContext(store.disk) { store.database.categories().associate { it.id to it.kind } }
        val ops = buildList {
            for (c in out.categories) add(mapOf("op" to "category", "id" to c.id, "name" to c.name, "type" to if (c.kind.virtual) "virtual" else "physical", "puzzle" to c.puzzle.id))
            for ((category, solve) in out.solves) add(mapOf("op" to "put", "category" to category, "solve" to LibraryFile.map(solve.copy(video = null), kinds[category] ?: Kind.Physical)))
            for ((id, category) in out.removed) add(mapOf("op" to "remove", "category" to category, "id" to id))
            for ((name, json) in out.docs) add(mapOf("op" to name, "value" to Json.parse(json).raw))
        }
        val revision = try { Json.parse(call(host, "POST", "/changes", mapOf("revision" to prefs.value.revision, "ops" to ops), key) { it.reader().readText() })["revision"].number.toLong() }
            catch (e: Http) { if (e.code == 409) return false else throw e }   // the computer changed meanwhile: go round again
        withContext(store.disk) { store.database.sent(out) }
        prefs.update { it.copy(revision = revision) }
        return false   // look once more, in case something was solved while sending
    }

    private fun take(library: Library) = with(store.database) {
        transaction {
            val hidden = prefs.value.hidden; val removed = removed().map { it.first }.toSet()
            // Solved here before the first sync: those times belong in the computer's category of the same name.
            for (c in categories()) if (!c.synced && c.kind == Kind.Physical) library.categories.firstOrNull { it.id != c.id && it.kind == c.kind && it.puzzle == c.puzzle && it.name.equals(c.name, true) && library.categories.none { x -> x.id == c.id } }?.let { adopt(c.id, it.id) }
            // The phone's own virtual cube is no business of the computer's: it neither sends nor removes it.
            val here = categories().filter { it.kind != Kind.Phone }.associateBy { it.id }
            val there = library.categories.filter { it.id !in hidden }
            there.forEachIndexed { pos, c ->
                val mine = here[c.id]
                val renamed = mine != null && mine.dirty && mine.name != c.name
                putCategory(c.id, if (renamed) mine!!.name else c.name, pos, dirty = renamed, synced = true, c.kind, c.puzzle)
                val rows = rows(c.id); val old = rows.associateBy { it.solve.id }
                val next = Merge.solves(c.solves, rows.map { Merge.Row(it.solve, it.dirty) }, removed)
                val keep = HashSet<String>(next.size * 2)
                next.forEachIndexed { i, r ->
                    keep += r.solve.id
                    val was = old[r.solve.id]
                    if (was == null || was.solve != r.solve || was.seq != i + 1L || was.dirty != r.dirty || !was.synced) put(c.id, r.solve, i + 1L, r.dirty, synced = !r.dirty || was?.synced == true)
                }
                for (row in rows) if (row.solve.id !in keep) erase(row.solve.id)
            }
            var pos = there.size
            for (c in here.values) if (there.none { it.id == c.id }) {
                // Deleted on the computer, or the empty one made on first run: gone. Otherwise it is new here.
                if (c.synced || (c.first && there.isNotEmpty() && rows(c.id).isEmpty())) removeCategory(c.id) else putCategory(c.id, c.name, pos++, dirty = true, synced = false, c.kind, c.puzzle)
            }
            if (!docDirty(Store.SETS) && library.algSets.isNotEmpty()) putDoc(Store.SETS, Json.string(library.algSets.map(LibraryFile::map)), false)
            if (!docDirty(Store.SCHEMES) && library.schemes.isNotEmpty()) putDoc(Store.SCHEMES, Json.string(library.schemes.map(LibraryFile::map)), false)
        }
    }

    private companion object { const val PORT = 4174 }
}
