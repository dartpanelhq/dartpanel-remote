package com.dartpanel.remote

import org.json.JSONArray
import org.json.JSONObject

/** One line of the server's or the phone's record. kind: read, change, sensitive (DartPanel) or you (this phone). */
data class Act(val at: Long, val what: String, val kind: String)

data class Port(val port: Int, val prog: String, val open: Boolean)

/** What a server answered: always read from the server itself, never guessed from what was asked. */
data class Reading(
    val mode: String, val back: String = "", val until: Long = 0, val logs: Boolean = true, val agent: String = "", val running: Boolean = true,
    val linked: Boolean = false, val ports: List<Port> = emptyList(), val activity: List<Act> = emptyList(),
)

class Server(val id: Int, var label: String, val ip: String, val port: Int, val user: String, val print: String, val hostKeyType: String, val key: String, val pub: String) {
    var last = Reading("off")
    var known = false           // false until the server answered once
    var span = 0L               // length of the present timed access, for the ring
    var mine = listOf<Act>()    // what was done from this phone
    @Volatile var busy = ""
    @Volatile var error = ""

    /** For the screen. The phone's key never goes there. */
    fun view(): JSONObject = JSONObject().put("id", id).put("label", label).put("ip", ip).put("port", port).put("user", user).put("print", print)
        .put("mode", last.mode).put("back", last.back).put("until", last.until).put("span", span).put("logs", last.logs).put("agent", last.agent.ifEmpty { "Not known" })
        .put("running", last.running).put("linked", last.linked).put("busy", busy).put("error", error)
        .put("ports", JSONArray(last.ports.map { JSONObject().put("port", it.port).put("prog", it.prog).put("open", it.open) }))
        .put("activity", JSONArray((last.activity + mine).sortedByDescending { it.at }.map { JSONObject().put("at", it.at).put("what", it.what).put("kind", it.kind) }))

    /** For the encrypted file. What the server said is kept too, so the list is there before the first answer. */
    fun store(): JSONObject = JSONObject().put("id", id).put("label", label).put("ip", ip).put("port", port).put("user", user).put("print", print)
        .put("hostKeyType", hostKeyType).put("key", key).put("pub", pub).put("known", known).put("span", span)
        .put("mode", last.mode).put("back", last.back).put("until", last.until).put("logs", last.logs).put("agent", last.agent)
        .put("mine", JSONArray(mine.map { JSONObject().put("at", it.at).put("what", it.what).put("kind", it.kind) }))

    companion object {
        fun from(o: JSONObject, id: Int = o.getInt("id")) = Server(id, o.getString("label"), o.getString("ip"), o.getInt("port"), o.getString("user"), o.getString("print"),
            o.getString("hostKeyType"), o.getString("key"), o.getString("pub")).apply {
            known = o.optBoolean("known"); span = o.optLong("span")
            last = Reading(o.optString("mode", "off"), o.optString("back"), o.optLong("until"), o.optBoolean("logs", true), o.optString("agent"))
            val a = o.optJSONArray("mine") ?: JSONArray()
            mine = (0 until a.length()).map { a.getJSONObject(it) }.map { Act(it.getLong("at"), it.getString("what"), it.getString("kind")) }
        }
    }
}
