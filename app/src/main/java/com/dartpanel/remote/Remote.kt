package com.dartpanel.remote

import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/** The servers of this phone and what can be done with them. No Android screen in here; tell() is called after every change. */
class Remote(private val vault: Keep, @Volatile var tell: (JSONObject) -> Unit) {
    private val pool = Executors.newFixedThreadPool(12)
    private val servers = ArrayList<Server>()
    private var next = 1
    @Volatile var lockAfter = 1; private set
    @Volatile private var loaded = false

    /** Returns a sentence when the stored list could not be opened. */
    @Synchronized fun open(): String? {
        if (loaded) return null
        var said: String? = null
        val o = try { vault.load() } catch (e: Exception) { vault.setAside(); said = "The stored list could not be opened on this phone. Restore your backup in Settings."; null }
        servers.clear()
        if (o != null) { val a = o.getJSONArray("servers"); for (i in 0 until a.length()) servers += Server.from(a.getJSONObject(i)); next = o.optInt("next", 1); lockAfter = o.optInt("lockAfter", 1) }
        next = maxOf(next, (servers.maxOfOrNull { it.id } ?: 0) + 1); loaded = true
        return said
    }

    /** Forgets the open list when the app locks. Work that is under way still saves its result first. */
    @Synchronized fun close() { if (servers.none { it.busy.isNotEmpty() }) { servers.clear(); loaded = false } }

    @Synchronized fun view(): JSONObject = JSONObject().put("lockAfter", lockAfter).put("servers", JSONArray(servers.map { it.view() }))
    @Synchronized private fun save() { if (loaded) vault.save(JSONObject().put("version", 1).put("next", next).put("lockAfter", lockAfter).put("servers", JSONArray(servers.map { it.store() }))) }
    @Synchronized private fun find(id: Int) = servers.firstOrNull { it.id == id }
    private fun told() { tell(view()) }

    fun setLock(n: Int) { require(n in setOf(0, 1, 5)); lockAfter = n; save(); told() }
    fun label(id: Int, t: String) { val v = t.trim().take(40); if (v.isEmpty()) throw Told("Enter a label."); synchronized(this) { find(id)?.label = v }; save(); told() }

    private fun take(s: Server, r: Reading) = synchronized(this) {
        if (r.back.isNotEmpty() && (r.until != s.last.until || s.span <= 0)) s.span = maxOf(r.until - System.currentTimeMillis(), 1)
        s.last = r; s.known = true; s.error = ""
    }

    private fun ask(s: Server, word: String) = Ssh.ask(s.ip, s.port, s.user, Identity(s.print, s.hostKeyType), s.key, word)

    /** Changes every chosen server on its own; the answer lists those that did not do it. */
    fun act(ids: List<Int>, a: JSONObject): JSONArray {
        val list = synchronized(this) { ids.distinct().mapNotNull { id -> find(id)?.takeIf { it.busy.isEmpty() }?.also { it.busy = "Connecting"; it.error = "" } } }
        told()
        val failed = pool.invokeAll(list.map { s -> Callable { one(s, a) } }).map { it.get() }.filterNotNull()
        save(); told()
        return JSONArray(failed + ids.filter { id -> list.none { it.id == id } })
    }

    private fun one(s: Server, a: JSONObject): Int? {
        try {
            val (word, want, note) = plan(s, a)
            val r = synchronized(s) { ask(s, word) }
            take(s, r)
            if (want != null && !want(r)) { s.error = "The server kept: " + (NAME[r.mode] ?: r.mode); return s.id }
            if (note != null) synchronized(this) { s.mine = (listOf(Act(System.currentTimeMillis(), note, "you")) + s.mine).take(200) }
            return null
        } catch (e: Exception) { s.error = if (e is Told) e.message!! else "Something went wrong."; return s.id } finally { s.busy = ""; told() }
    }

    private fun plan(s: Server, a: JSONObject): Triple<String, ((Reading) -> Boolean)?, String?> {
        val last = s.last
        when (a.optString("do")) {
            // The server ends timed access by itself; after that moment only its present state is read.
            "close" -> return if (last.back.isEmpty() || last.until <= System.currentTimeMillis()) Triple("state", null, null)
                else Triple(last.back, { r -> r.mode == last.back }, "Back to " + NAME[last.back]!!.lowercase())
            "logs" -> { val on = a.getBoolean("on"); return Triple(if (on) "logs on" else "logs off", { r -> r.logs == on }, null) }
        }
        if (a.has("ms")) {
            val span = SPANS[a.getLong("ms")] ?: throw Told("Choose how long.")
            if (last.mode == "full" && last.back.isEmpty()) return Triple("state", null, null) // already open without an end
            return Triple("open ${span.first}", { r -> r.mode == "full" }, "Full access for ${span.second}")
        }
        val m = a.getString("mode"); if (m !in NAME) throw Told("Choose a mode.")
        return Triple(m, { r -> r.mode == m && r.back.isEmpty() }, NAME[m] + " chosen")
    }

    /** Reads the present state of servers that are not being changed. */
    fun refresh(ids: List<Int>?) {
        val list = synchronized(this) { servers.filter { (ids == null || it.id in ids) && it.busy.isEmpty() } }
        pool.invokeAll(list.map { s -> Callable {
            try { synchronized(s) { if (s.busy.isEmpty()) { val r = ask(s, "state"); if (s.busy.isEmpty()) take(s, r) } } } catch (e: Exception) { if (s.busy.isEmpty()) s.error = if (e is Told) e.message!! else "Something went wrong." }
            told()
        } })
        save()
    }

    /** Several at once, first in the file first in the list. Passwords and keys live only in this call. */
    fun add(l: JSONArray): JSONObject {
        class Made(val at: Int, val s: Server?, val bad: String?)
        val made = pool.invokeAll((0 until l.length()).map { i -> Callable {
            val o = l.getJSONObject(i); val ip = o.getString("ip"); val port = o.getInt("port"); val user = o.getString("user")
            try {
                if (synchronized(this) { servers.any { it.ip.equals(ip, true) && it.port == port } }) throw Told("Already in your list")
                val id = Identity(o.getString("print"), o.optString("type")); val key = o.optString("how") == "key"
                val (k, r) = Ssh.enrol(ip, port, user, id, if (key) null else o.getString("secret"), if (key) o.getString("secret") else null, o.optString("phrase"))
                val s = synchronized(this) { Server(next++, o.optString("label").trim().take(40).ifEmpty { ip }, ip, port, user, id.print, id.type, k.secret, k.blob) }
                take(s, r); s.mine = listOf(Act(System.currentTimeMillis(), "Server added to this phone", "you")); Made(i, s, null)
            } catch (e: Exception) { Made(i, null, if (e is Told) e.message else "This server could not be added.") }
        } }).map { it.get() }
        synchronized(this) { servers.addAll(0, made.mapNotNull { it.s }) }
        save(); told()
        return JSONObject().put("ids", JSONArray(made.mapNotNull { it.s?.id })).put("failed", JSONArray(made.filter { it.s == null }.map { JSONObject().put("at", it.at).put("why", it.bad) }))
    }

    /** True when the phone's key is gone from the server too. The private half is deleted here in any case. */
    fun remove(id: Int): Boolean {
        val s = find(id) ?: return true
        val gone = try { synchronized(s) { Ssh.forget(s.ip, s.port, s.user, Identity(s.print, s.hostKeyType), s.key, s.pub) }; true } catch (e: Exception) { false }
        synchronized(this) { servers.remove(s) }; save(); told()
        return gone
    }

    fun backup(password: String): String = Backup.seal(synchronized(this) { JSONObject().put("servers", JSONArray(servers.map { it.store() })) }.toString(), password)

    /** Adds what is not in the list yet; answers how many. */
    fun restore(file: String, password: String): Int {
        val a = JSONObject(Backup.open(file, password)).getJSONArray("servers"); var n = 0
        synchronized(this) { for (i in 0 until a.length()) { val s = Server.from(a.getJSONObject(i), next); if (servers.none { it.ip.equals(s.ip, true) && it.port == s.port }) { servers += s; next++; n++ } } }
        save(); told(); return n
    }

    companion object {
        val NAME = mapOf("full" to "Full access", "monitor" to "Monitoring only", "off" to "Disconnected")
        val SPANS = mapOf(1_800_000L to ("30m" to "30 min"), 7_200_000L to ("2h" to "2 hours"), 86_400_000L to ("1d" to "1 day"), 604_800_000L to ("7d" to "7 days"))
    }
}
