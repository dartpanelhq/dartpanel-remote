package com.dartpanel.remote

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.concurrent.TimeUnit

class PartsTest {
    private fun answer(status: String) = "@@status\n$status\n@@changes\nTIME              KIND         RESULT  WORK\n2026-12-27 10:00  reversible   done    Backup finished\nChecks that only read are left out: dartpanel activity --all\n" +
        "@@all\n2026-12-27 10:00  reversible   done    Backup finished\n2026-12-27 09:59  read-only    failed  services list\n@@ports\nListening on this server (a firewall may still close them from outside):\n" +
        "  PORT   TYPE   REACHABLE FROM     PROGRAM\n  22     tcp    network            sshd\n  3306   tcp    this server only   mariadbd\n  68     udp    network            ?\n\nThe agent's connections out of this server:\n  none\n@@end\n"

    @Test fun readsTimedAccess() {
        val r = Answer.read(answer("Access: FULL. DartPanel can manage this server.\n  Chosen             Monitoring only, on this server, 2026-12-27 08:00 UTC\n  Full access until  2026-12-27 21:16 UTC, then back to Monitoring only\n  Log lines          off (used in \"Monitoring only\")\n  Agent updates      on\n  Agent              0.171.0, running\n  Connection         connected to DartPanel (outbound, encrypted)"))!!
        assertEquals("full", r.mode); assertEquals("monitor", r.back); assertEquals(1798406160000L, r.until); assertFalse(r.logs); assertTrue(r.linked); assertTrue(r.running); assertEquals("0.171.0", r.agent)
        assertEquals(listOf(Port(22, "sshd", true), Port(3306, "mariadbd", false), Port(68, "Unknown program", true)), r.ports)
        assertEquals(2, r.activity.size); assertEquals("read", r.activity[1].kind); assertEquals("Services list (failed)", r.activity[1].what)
    }

    @Test fun refusesWhatIsNotAnAnswer() {
        assertNull(Answer.read("")); assertNull(Answer.read("bash: dartpanel: not found")); assertNull(Answer.read("@@status\nhello\n@@end")); assertNull(Answer.read(answer("Access: FULL. x").replace("@@end", "")))
        assertEquals("off", Answer.read(answer("Access: LOCKED. DartPanel cannot read or change anything on this server."))!!.mode)
    }

    @Test fun backupOpensOnlyWithItsPassword() {
        val f = Backup.seal("secret list", "a long password"); assertFalse(f.contains("secret list")); assertEquals("secret list", Backup.open(f, "a long password"))
        for (bad in listOf<() -> Unit>({ Backup.open(f, "wrong") }, { Backup.open("{}", "a") }, { Backup.open("no", "a") }, { Backup.open(f.replace("\"rounds\": 600000", "\"rounds\": 100000"), "a long password") })) try { bad(); fail() } catch (e: Told) {}
    }

    @Test fun makesAKey() { val k = Ssh.newKey(); assertTrue(k.secret.contains("PRIVATE KEY")); assertTrue(k.blob.startsWith("AAAAE2VjZHNhLXNoYTItbmlzdHAyNTY")) }

    /** The gate as a program: nothing but its own words may come through, whatever the holder of the key sends. */
    @Test fun gateRefusesEverythingElse() {
        val d = File.createTempFile("gate", "").apply { delete(); mkdirs() }; val g = File(d, "gate").apply { writeText(Gate.SCRIPT) }
        fun run(cmd: String): Pair<Int, String> { val p = ProcessBuilder("sh", g.path).redirectErrorStream(true).apply { environment()["SSH_ORIGINAL_COMMAND"] = cmd; environment()["HOME"] = d.path }.start(); val t = p.inputStream.bufferedReader().readText(); p.waitFor(20, TimeUnit.SECONDS); return p.exitValue() to t }
        for (c in listOf("id", "state; id", "state\nid", "\$(id)", "`id`", "open 8d", "open 2h; id", "logs on|sh", "uninstall", "full --x", "../../bin/sh", "-c id", "forget", "forget a b", "forget ;id", "forget \$(id)", "state ", " state", "forget *"))
            run(c).let { assertEquals(c, 64, it.first); assertEquals(c, "@@refused\n", it.second) }
        // Forgetting takes away exactly one line and keeps every other key.
        File(d, ".ssh").mkdirs(); val a = File(d, ".ssh/authorized_keys")
        val keep = "ssh-ed25519 AAAAowner me@home\n# note\nrestrict,command=\"/usr/local/sbin/dartpanel-remote\" ecdsa-sha2-nistp256 BBBB dartpanel-remote\n"
        a.writeText(keep + "restrict,command=\"/usr/local/sbin/dartpanel-remote\" ecdsa-sha2-nistp256 CCCC= dartpanel-remote\n")
        assertEquals(0, run("forget CCCC=").first); assertEquals(keep, a.readText()); d.deleteRecursively()
    }

    @Test fun refusesUnsafeNames() { for (u in listOf("a b", "a;id", "", "root\n", "x'y")) try { Gate.rootPart(u); fail(u) } catch (e: IllegalArgumentException) {} }
}
