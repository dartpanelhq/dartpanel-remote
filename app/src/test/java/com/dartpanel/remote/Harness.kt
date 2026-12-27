package com.dartpanel.remote

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URLDecoder
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/** The app without its Android shell: the real page and the real connection code in a desktop browser (test/e2e/drive.js, WEB=...). Runs only with DPR_PORT. */
class Harness {
    @Test fun serve() {
        val port = System.getenv("DPR_PORT")?.toIntOrNull(); assumeTrue(port != null)
        val events = LinkedBlockingQueue<String>(); val proof = LinkedBlockingQueue<Boolean>(); var kept: String? = null; var open = false; var confirmed = false
        val keep = object : Keep { override fun load() = kept?.let { JSONObject(it) }; override fun save(o: JSONObject) { kept = o.toString() }; override fun setAside() {} }
        val remote = Remote(keep) { events.put(JSONObject().put("ev", "state").put("s", it).toString()) }
        val web = File("src/main/assets/web"); val sock = ServerSocket(port!!, 50, InetAddress.getLoopbackAddress())
        fun prove(): Boolean { proof.clear(); return proof.poll(60, TimeUnit.SECONDS) == true }
        fun call(m: String, a: JSONArray): Any? {
            if (m == "unlock") { if (!prove()) throw Told("no"); remote.open(); open = true; return JSONObject().put("s", remote.view()).put("said", "") }
            if (!open) throw Told("The app is locked.")
            return when (m) {
                "verify" -> { if (!prove()) throw Told("Not confirmed. Nothing was changed."); confirmed = true; null }
                "act" -> { val w = a.getJSONObject(1); if (w.optString("mode") == "full" || w.has("ms")) { if (!confirmed) throw Told("Confirm it is you first."); confirmed = false }; remote.act(a.getJSONArray(0).let { l -> (0 until l.length()).map { l.getInt(it) } }, w) }
                "refresh" -> { remote.refresh(listOf(a.getInt(0))); null }
                "probe" -> Ssh.probe(a.getJSONObject(0).getString("ip"), a.getJSONObject(0).getInt("port")).let { JSONObject().put("print", it.print).put("type", it.type) }
                "add" -> remote.add(a.getJSONArray(0)); "label" -> { remote.label(a.getInt(0), a.getString(1)); null }; "remove" -> remote.remove(a.getInt(0)); "lockAfter" -> { remote.setLock(a.getInt(0)); null }
                else -> throw Told("Not here.")
            }
        }
        while (true) {
            val s = sock.accept()
            Thread {
                s.use {
                    val i = s.getInputStream().buffered(); val head = StringBuilder(); while (!head.endsWith("\r\n\r\n")) { val c = i.read(); if (c < 0) return@Thread; head.append(c.toChar()) }
                    val path = head.split(" ")[1]; val n = Regex("(?i)content-length: (\\d+)").find(head)?.groupValues?.get(1)?.toInt() ?: 0
                    val b = ByteArray(n); var at = 0; while (at < n) at += i.read(b, at, n - at)
                    fun send(t: String, d: ByteArray) { s.getOutputStream().run { write("HTTP/1.1 200 OK\r\nContent-Type: $t\r\nContent-Length: ${d.size}\r\nConnection: close\r\n\r\n".toByteArray()); write(d); flush() } }
                    when {
                        path.startsWith("/ctl") -> { proof.put(path.endsWith("yes")); send("text/plain", ByteArray(0)) }
                        path == "/events" -> send("application/json", (events.poll(20, TimeUnit.SECONDS) ?: "{}").toByteArray())
                        path == "/call" -> { val o = JSONObject(String(b)); val r = JSONObject().put("id", o.getInt("id"))
                            try { r.put("r", call(o.getString("m"), o.getJSONArray("a")) ?: JSONObject.NULL) } catch (e: Told) { r.put("e", e.message) } catch (e: Exception) { e.printStackTrace(); r.put("e", "Something went wrong.") }; send("application/json", r.toString().toByteArray()) }
                        else -> { val f = File(web, URLDecoder.decode(if (path == "/") "index.html" else path.trimStart('/').substringBefore('?'), "UTF-8")); var d = f.takeIf { it.isFile }?.readBytes() ?: ByteArray(0)
                            if (f.name == "index.html") d = String(d).replace("connect-src", "x").replace("default-src 'none'", "default-src 'none'; connect-src 'self'").toByteArray()
                            if (f.name == "native.js") d = ("window.dpNative={postMessage:function(t){fetch('/call',{method:'POST',body:t}).then(function(r){return r.text()}).then(function(t){dpNative.onmessage({data:t})})}};(function go(){fetch('/events').then(function(r){return r.text()}).then(function(t){if(t!=='{}')dpNative.onmessage({data:t});go()})})();\n" + String(d)).toByteArray()
                            send(mapOf("html" to "text/html", "js" to "text/javascript", "css" to "text/css", "png" to "image/png", "woff2" to "font/woff2")[f.extension] ?: "text/plain", d) }
                    }
                }
            }.start()
        }
    }
}
