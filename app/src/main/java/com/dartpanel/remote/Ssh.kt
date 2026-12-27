package com.dartpanel.remote

import com.jcraft.jsch.ChannelExec
import com.jcraft.jsch.HostKey
import com.jcraft.jsch.HostKeyRepository
import com.jcraft.jsch.JSch
import com.jcraft.jsch.JSchException
import com.jcraft.jsch.KeyPair
import com.jcraft.jsch.Session
import com.jcraft.jsch.UIKeyboardInteractive
import com.jcraft.jsch.UserInfo
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.Base64

/** A sentence for the person who holds the phone. */
class Told(message: String) : Exception(message)

class Identity(val print: String, val type: String)

/** Straight from the phone to the server. The server's identity is checked before any password or key is offered. */
object Ssh {
    private const val CONNECT = 12_000
    private const val ANSWER = 45_000L
    private const val MOST = 512 * 1024

    init {
        // Android's own providers do not know these on every version; Bouncy Castle does.
        JSch.setConfig("ssh-ed25519", "com.jcraft.jsch.bc.SignatureEd25519")
        JSch.setConfig("ssh-ed448", "com.jcraft.jsch.bc.SignatureEd448")
        JSch.setConfig("keypairgen_fromprivate.eddsa", "com.jcraft.jsch.bc.KeyPairGenEdDSA")
        JSch.setConfig("keypairgen.eddsa", "com.jcraft.jsch.bc.KeyPairGenEdDSA")
        JSch.setConfig("xdh", "com.jcraft.jsch.bc.XDH")
        JSch.setConfig("StrictHostKeyChecking", "yes")
        JSch.setConfig("PreferredAuthentications", "publickey,password,keyboard-interactive")
        JSch.setConfig("MaxAuthTries", "2")
    }

    fun fingerprint(blob: ByteArray) = "SHA256:" + Base64.getEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256").digest(blob))

    /** Accepts exactly one fingerprint; without one it accepts nothing and only remembers what it saw. */
    private class Pin(val want: String?) : HostKeyRepository {
        var seen: Identity? = null
        override fun check(host: String?, key: ByteArray): Int {
            val p = fingerprint(key); seen = Identity(p, type(key))
            return if (want != null && MessageDigest.isEqual(p.toByteArray(), want.toByteArray())) HostKeyRepository.OK else HostKeyRepository.NOT_INCLUDED
        }
        private fun type(b: ByteArray): String { val n = ((b[2].toInt() and 255) shl 8) or (b[3].toInt() and 255); return String(b, 4, n.coerceIn(0, b.size - 4), Charsets.US_ASCII) }
        override fun add(hostkey: HostKey?, ui: UserInfo?) {}
        override fun remove(host: String?, type: String?) {}
        override fun remove(host: String?, type: String?, key: ByteArray?) {}
        override fun getKnownHostsRepositoryID() = "pin"
        override fun getHostKey(): Array<HostKey> = emptyArray()
        override fun getHostKey(host: String?, type: String?): Array<HostKey> = emptyArray()
    }

    /** Answers one hidden question with the password, once. Everything else stays without an answer. */
    private class Pass(val pass: String?) : UserInfo, UIKeyboardInteractive {
        private var used = false
        override fun getPassphrase(): String? = null
        override fun getPassword(): String? = pass
        override fun promptPassword(m: String?) = false
        override fun promptPassphrase(m: String?) = false
        override fun promptYesNo(m: String?) = false
        override fun showMessage(m: String?) {}
        override fun promptKeyboardInteractive(dest: String?, name: String?, instr: String?, prompt: Array<String>, echo: BooleanArray): Array<String>? {
            if (prompt.isEmpty()) return emptyArray()
            if (pass == null || used || prompt.size != 1 || echo[0]) return null
            used = true; return arrayOf(pass)
        }
    }

    private const val HOST_KEYS = "ssh-ed25519,ecdsa-sha2-nistp256,ecdsa-sha2-nistp384,ecdsa-sha2-nistp521,rsa-sha2-512,rsa-sha2-256"
    private fun algorithms(type: String) = when (type) { "" -> HOST_KEYS; "ssh-rsa" -> "rsa-sha2-512,rsa-sha2-256"; else -> type }

    private fun session(j: JSch, ip: String, port: Int, user: String, pin: Pin, type: String): Session = j.getSession(user, ip, port).apply {
        hostKeyRepository = pin
        setConfig("server_host_key", algorithms(type)); setConfig("prefer_known_host_key_types", "no")
        timeout = 20_000; serverAliveInterval = 10_000; serverAliveCountMax = 3
    }

    private fun plain(e: Exception, pin: Pin, ip: String): Exception {
        if (e is Told) return e
        val m = e.message.orEmpty()
        return Told(when {
            pin.want != null && pin.seen != null && pin.seen!!.print != pin.want -> "The server's fingerprint has changed. Stopped, nothing was sent."
            m.contains("Auth fail", true) || m.contains("Auth cancel", true) || m.contains("Too many auth", true) || m.contains("disconnect: 2", true) -> "The server refused the user, password or key."
            m.contains("Algorithm negotiation", true) -> "The server's SSH program is too old for a safe connection."
            else -> "No answer from $ip. Check the port, the firewall and your network."
        })
    }

    /** Asks for the server's identity and leaves before signing in. */
    fun probe(ip: String, port: Int): Identity {
        val pin = Pin(null)
        val s = session(JSch(), ip, port, "probe", pin, "")
        try { s.connect(CONNECT) } catch (e: Exception) { if (pin.seen == null) throw plain(e, pin, ip) } finally { s.disconnect() }
        return pin.seen ?: throw Told("No answer from $ip. Check the port, the firewall and your network.")
    }

    private fun <T> with(ip: String, port: Int, user: String, id: Identity, prepare: (JSch, Session) -> Unit, info: Pass, work: (Session) -> T): T {
        val pin = Pin(id.print); val j = JSch(); val s = session(j, ip, port, user, pin, id.type)
        try {
            s.userInfo = info; prepare(j, s)
            try { s.connect(CONNECT) } catch (e: Exception) { throw plain(e, pin, ip) }
            try { return work(s) } catch (e: Told) { throw e } catch (e: Exception) { throw Told("The connection to $ip broke off.") }
        } finally { s.disconnect(); runCatching { j.removeAllIdentity() } }
    }

    private fun run(s: Session, command: String, stdin: String? = null): String {
        val c = s.openChannel("exec") as ChannelExec
        try {
            c.setCommand(command); c.setInputStream(null)
            val out = c.inputStream; val err = c.errStream; val to = c.outputStream
            c.connect(CONNECT)
            if (stdin != null) { to.write(stdin.toByteArray()); to.flush() }
            to.close()
            val b = ByteArrayOutputStream(); val buf = ByteArray(8192); val end = System.nanoTime() + ANSWER * 1_000_000
            while (true) {
                var got = false
                while (out.available() > 0) { val n = out.read(buf); if (n < 0) break; b.write(buf, 0, n); got = true; if (b.size() > MOST) throw Told("The server sent too much.") }
                while (err.available() > 0) { if (err.read(buf) < 0) break; got = true }
                if (!got && c.isClosed) { if (out.available() == 0) break }
                if (System.nanoTime() > end) throw Told("The server did not finish in time.")
                if (!got) Thread.sleep(25)
            }
            return b.toString("UTF-8")
        } finally { c.disconnect() }
    }

    class NewKey(val secret: String, val type: String, val blob: String)

    fun newKey(): NewKey {
        val k = KeyPair.genKeyPair(JSch(), KeyPair.ECDSA, 256)
        try {
            val o = ByteArrayOutputStream(); k.writePrivateKey(o)
            return NewKey(o.toString("US-ASCII"), "ecdsa-sha2-nistp256", Base64.getEncoder().encodeToString(k.publicKeyBlob))
        } finally { k.dispose() }
    }

    private fun withPhoneKey(j: JSch, secret: String) = j.addIdentity("phone", secret.toByteArray(), null, null)

    /** One round: a word of the gate, then what the server says about itself. */
    fun ask(ip: String, port: Int, user: String, id: Identity, key: String, word: String): Reading {
        require(word in Gate.WORDS)
        return with(ip, port, user, id, { j, _ -> withPhoneKey(j, key) }, Pass(null)) { s ->
            val t = run(s, word)
            if (t.contains("@@noagent")) throw Told("The DartPanel agent is not on this server.")
            Answer.read(t) ?: throw Told("The server gave no usable answer.")
        }
    }

    fun forget(ip: String, port: Int, user: String, id: Identity, key: String, blob: String) {
        with(ip, port, user, id, { j, _ -> withPhoneKey(j, key) }, Pass(null)) { s -> if (!run(s, "forget $blob").contains("@@forgotten")) throw Told("The key is still on the server.") }
    }

    /** Signs in once with what the owner typed, places the gate and a key of this phone, and proves that the key works. */
    fun enrol(ip: String, port: Int, user: String, id: Identity, password: String?, userKey: String?, phrase: String?): Pair<NewKey, Reading> {
        if (!Gate.USER.matches(user)) throw Told("Enter the user you sign in with.")
        val made = newKey()
        val prepare = { j: JSch, s: Session ->
            if (userKey != null) {
                val bytes = (userKey.trim().replace("\r\n", "\n") + "\n").toByteArray()
                val k = try { KeyPair.load(j, bytes, null) } catch (e: JSchException) { throw Told("This is not a private key the app can read.") }
                try { if (k.isEncrypted && !k.decrypt(phrase.orEmpty())) throw Told(if (phrase.isNullOrEmpty()) "This key has a passphrase. Enter it too." else "The passphrase of the key is wrong.") } finally { k.dispose() }
                j.addIdentity("owner", bytes, null, phrase?.ifEmpty { null }?.toByteArray())
            } else s.setPassword(password.orEmpty())
        }
        with(ip, port, user, id, prepare, Pass(password)) { s ->
            val root = Gate.rootPart(user)
            val t = if (user == "root") run(s, Gate.line(root)) else if (run(s, "sudo -n true >/dev/null 2>&1 && echo @@free").contains("@@free")) run(s, Gate.line(root, "sudo -n "))
                else if (password != null) run(s, Gate.line(root, "sudo -S -p '' "), password + "\n")
                else throw Told("$user needs a password for sudo. Add this server with the password instead of the key.")
            when {
                t.contains("@@noagent") -> throw Told("No DartPanel agent with access control on this server. Install or update the agent first.")
                !t.contains("@@ready") -> throw Told(if (user == "root") "The server could not be prepared." else "$user may not use sudo on this server.")
            }
            if (!run(s, Gate.line(Gate.keyPart(made.type, made.blob))).contains("@@placed")) throw Told("The phone's key could not be placed on the server.")
        }
        try { return made to ask(ip, port, user, id, made.secret, "state") }
        catch (e: Told) { runCatching { with(ip, port, user, id, prepare, Pass(password)) { s -> run(s, "$PATH_SH ${Gate.PATH} 'forget ${made.blob}'") } }; throw Told("The server did not accept the phone's key. " + e.message) }
    }

    private const val PATH_SH = "/bin/sh"
}
