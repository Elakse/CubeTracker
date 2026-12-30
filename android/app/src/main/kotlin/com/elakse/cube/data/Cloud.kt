package com.elakse.cube.data

import android.content.Context
import android.net.ConnectivityManager
import android.os.Build
import android.util.Log
import com.elakse.cube.BuildConfig
import com.elakse.cube.core.Json
import com.elakse.cube.core.Records
import com.elakse.cube.video.VideoFiles
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * This phone's side of the cloud (cloud/README.md): who is signed in, and carrying the library both ways.
 * Until the app is built with an address nothing here runs and the interface shows nothing about it.
 */
class Cloud(private val context: Context, private val store: Store, private val prefs: Prefs, private val videos: VideoFiles) {
    /** What the cloud answered when it said no. [code] is for the app and the message for the person. */
    class Refused(val status: Int, val code: String, message: String, val wait: Int = 0) : IOException(message)
    class Device(val id: String, val name: String, val seen: Long, val here: Boolean)
    class Account(val email: String, val devices: List<Device>, val videoBytes: Long, val videoRoom: Long)
    data class Status(val email: String? = null, val working: Boolean = false, val at: Long = 0, val problem: String? = null)

    val available = BuildConfig.CLOUD.isNotEmpty()
    /** Apart from the settings, and left out of Android's own backup: a copied phone signs in again. */
    private val file = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO); private val one = Mutex(); private var soon: Job? = null
    private val _status = MutableStateFlow(Status(file.getString("email", null), at = file.getLong("at", 0)))
    val status: StateFlow<Status> = _status
    val on get() = _status.value.email != null

    init { if (available) store.listeners += { later() } }

    /** After a change: waits for a quiet moment so a run of solves travels together. */
    private fun later() { if (!on) return; soon?.cancel(); soon = scope.launch { delay(4000); runCatching { sync() } } }
    fun now() { if (available && on) scope.launch { runCatching { sync() } } }

    // ---- The account ----
    /** Sends a code to [email]; the seconds until another can be asked for. */
    suspend fun code(email: String) = waiting { ask("POST", "/v1/auth/code", mapOf("email" to email), free = true) }
    suspend fun verify(email: String, code: String): Account {
        val answer = ask("POST", "/v1/auth/verify", mapOf("email" to email, "code" to code, "device" to Build.MODEL, "platform" to "android"), free = true)
        file.edit().putString("token", answer["token"].text).putString("account", answer["account"]["id"].text).apply()
        return known(answer).also { now() }
    }
    suspend fun account() = known(ask("GET", "/v1/account"))
    suspend fun newEmail(email: String) = waiting { ask("POST", "/v1/account/email", mapOf("email" to email)) }
    suspend fun confirmEmail(email: String, code: String) = known(ask("POST", "/v1/account/email/verify", mapOf("email" to email, "code" to code)))
    suspend fun signOut(device: Device) { ask("DELETE", "/v1/devices/${device.id}") }
    suspend fun leave() { runCatching { ask("DELETE", "/v1/auth") }; forget() }
    suspend fun deletionCode() = waiting { ask("POST", "/v1/account/delete/code", emptyMap<String, Any>()) }
    suspend fun delete(code: String) { ask("DELETE", "/v1/account", mapOf("code" to code)); forget(); file.edit().remove("synced").apply() }

    private fun known(answer: Json): Account {
        val account = answer["account"]; val email = account["email"].text
        file.edit().putString("email", email).apply(); _status.update { it.copy(email = email, problem = null) }
        return Account(email, answer["devices"].list.map { Device(it["id"].text, it["device"].text, it["seen"].number.toLong(), it["current"].bool) }, account["videos"]["bytes"].number.toLong(), account["videos"]["limit"].number.toLong())
    }
    private fun forget() { file.edit().remove("token").remove("email").remove("account").remove("at").apply(); _status.value = Status() }
    /** A code that is already on its way is as good as a new one. */
    private inline fun waiting(ask: () -> Json) = try { ask()["wait"].int } catch (e: Refused) { if (e.code == "wait") e.wait else throw e }

    // ---- The library ----
    suspend fun sync() = one.withLock {
        val account = file.getString("account", null) ?: return@withLock
        _status.update { it.copy(working = true) }
        try {
            if (file.getString("synced", null) != account) {   // the first time with this account: everything goes up and everything comes down
                withContext(store.disk) { store.database.resend() }
                file.edit().putString("synced", account).putLong("cursor", 0).apply()
            }
            var cursor = file.getLong("cursor", 0); var listening = cursor == 0L; var more = true; var changed = false
            while (more) {
                // The first time it only listens, so the empty library of a new installation gives way before anything is sent.
                val out = if (listening) emptyList() else withContext(store.disk) { store.database.records(BATCH) }
                val answer = ask("POST", "/v1/sync", mapOf("cursor" to cursor, "records" to out.map { it.map() }))
                val fresh = answer["records"].list.map(Records::read)
                withContext(store.disk) { if (store.database.merge(fresh, prefs.value.hidden)) changed = true; store.database.delivered(out) }
                cursor = answer["cursor"].number.toLong(); file.edit().putLong("cursor", cursor).apply()
                more = answer["more"].bool || out.isNotEmpty() || listening
                if (!answer["more"].bool) listening = false
            }
            if (changed) store.reload()
            System.currentTimeMillis().let { now -> file.edit().putLong("at", now).apply(); _status.update { it.copy(working = false, at = now, problem = null) } }
            recordings()
        } catch (e: Exception) {
            Log.w("QBo", "The cloud could not be synced: $e")
            if (e is Refused && e.code == "signin") forget() else _status.update { it.copy(working = false, problem = (e as? Refused)?.message ?: "Something went wrong") }
            throw e
        }
    }
    /** Recordings follow the solves, one at a time, on WiFi and for those whose plan keeps them. */
    private suspend fun recordings() {
        val network = context.getSystemService(ConnectivityManager::class.java)
        if (network.isActiveNetworkMetered || account().videoRoom == 0L) return
        val there = ask("GET", "/v1/videos")["videos"].list.mapTo(HashSet()) { it["id"].text }
        for (id in withContext(store.disk) { store.database.removedAmong(there) }) ask("DELETE", "/v1/videos/$id")
        for (id in videos.ids.value - there) videos.file(id).takeIf { it.length() in 1..LARGEST }?.let { ask("PUT", "/v1/videos/$id", film = it) }
    }

    private suspend fun ask(method: String, path: String, body: Any? = null, free: Boolean = false, film: File? = null): Json = withContext(Dispatchers.IO) {
        val token = file.getString("token", null); if (!free && token == null) throw Refused(401, "signin", "Sign in to sync")
        val c = try { URL(BuildConfig.CLOUD + path).openConnection() as HttpURLConnection } catch (e: IOException) { throw offline() }
        try {
            c.requestMethod = method; c.connectTimeout = 8000; c.readTimeout = if (film != null) 300_000 else 60_000
            if (!free) c.setRequestProperty("Authorization", "Bearer $token")
            if (film != null) { c.doOutput = true; c.setRequestProperty("Content-Type", "video/mp4"); c.setFixedLengthStreamingMode(film.length()); c.outputStream.use { out -> film.inputStream().use { it.copyTo(out) } } }
            else if (body != null) { val bytes = Json.string(body).toByteArray(); c.doOutput = true; c.setRequestProperty("Content-Type", "application/json"); c.setFixedLengthStreamingMode(bytes.size); c.outputStream.use { it.write(bytes) } }
            val code = c.responseCode
            if (code in 200..299) return@withContext Json.parse(c.inputStream.bufferedReader().use { it.readText() })
            val why = runCatching { Json.parse(c.errorStream.bufferedReader().use { it.readText() }) }.getOrDefault(Json(null))
            throw Refused(code, why["error"].text.ifEmpty { "server" }, why["message"].text.ifEmpty { "The cloud did not answer as expected" }, why["wait"].int)
        } catch (e: Refused) { throw e } catch (e: IOException) { throw offline() } finally { c.disconnect() }
    }
    private fun offline() = Refused(503, "offline", "The cloud cannot be reached. Your solves are safe here.")

    private companion object { const val FILE = "cloud"; const val BATCH = 500; const val LARGEST = 95L * 1024 * 1024 }
}
