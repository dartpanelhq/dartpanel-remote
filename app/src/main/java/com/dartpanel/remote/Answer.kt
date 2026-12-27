package com.dartpanel.remote

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/** Reads the text of the program "dartpanel" (agent/accessmenu.go), as the gate script on the server prints it in UTC. */
object Answer {
    private val NAMES = mapOf("Full access" to "full", "Monitoring only" to "monitor", "Locked" to "off", "Disconnected" to "off")
    private val TIME = Regex("""(\d{4}-\d\d-\d\d \d\d:\d\d)""")

    fun time(s: String): Long = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC"); isLenient = false }
        .let { f -> TIME.find(s)?.let { runCatching { f.parse(it.value)?.time }.getOrNull() } ?: 0L }

    /** Null when this is not an answer of the program. */
    fun read(text: String): Reading? {
        val parts = HashMap<String, MutableList<String>>()
        var now: MutableList<String>? = null
        for (raw in text.lineSequence()) {
            val l = raw.trimEnd('\r')
            if (l.startsWith("@@")) now = parts.getOrPut(l.substring(2)) { mutableListOf() } else now?.add(l)
        }
        if ("end" !in parts) return null
        val status = parts["status"] ?: return null
        val mode = when {
            status.any { it.startsWith("Access: FULL.") } -> "full"
            status.any { it.startsWith("Access: MONITORING ONLY.") } -> "monitor"
            status.any { it.startsWith("Access: DISCONNECTED.") || it.startsWith("Access: LOCKED.") } -> "off"
            else -> return null
        }
        fun row(k: String) = status.firstOrNull { it.startsWith("  $k  ") }?.substring(k.length + 2)?.trim() ?: ""
        val timed = row("Full access until")
        val back = if (mode == "full" && timed.isNotEmpty()) NAMES[timed.substringAfter("then back to ").trim()] ?: "" else ""
        val agent = row("Agent")
        return Reading(
            mode, back, if (back.isEmpty()) 0 else time(timed), !row("Log lines").startsWith("off"), agent.substringBefore(","), !agent.contains("not running"),
            row("Connection").startsWith("connected"), ports(parts["ports"].orEmpty()),
            (activity(parts["changes"].orEmpty()) + activity(parts["all"].orEmpty())).distinct().sortedByDescending { it.at },
        )
    }

    private fun ports(l: List<String>): List<Port> = l.mapNotNull { Regex("""^ {2}(\d+) +\S+ +(network|this server only) +(.+)$""").find(it) }
        .map { Port(it.groupValues[1].toInt(), it.groupValues[3].trim().let { p -> if (p == "?") "Unknown program" else p }, it.groupValues[2] == "network") }.distinct()

    private fun activity(l: List<String>): List<Act> = l.mapNotNull { Regex("""^(\d{4}-\d\d-\d\d \d\d:\d\d) +(read-only|reversible|sensitive)? +(done|failed) +(.+)$""").find(it) }.map {
        val (at, kind, result, what) = it.destructured
        Act(time(at), what.trim().replaceFirstChar { c -> c.uppercase(Locale.US) } + if (result == "failed") " (failed)" else "", when (kind) { "read-only" -> "read"; "sensitive" -> "sensitive"; else -> "change" })
    }
}
