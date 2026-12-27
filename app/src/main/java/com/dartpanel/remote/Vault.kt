package com.dartpanel.remote

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Where the list is kept between two openings of the app. */
interface Keep { fun load(): JSONObject?; fun save(o: JSONObject); fun setAside() }

/** The list on the phone: AES-256-GCM, with a key that lives in the phone's own key store and cannot be read out. */
class Vault(dir: File) : Keep {
    private val file = AtomicFile(File(dir, "servers.bin"))

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(NAME, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(NAME, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setKeySize(256)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
            generateKey()
        }
    }

    fun exists() = file.baseFile.exists()

    override fun load(): JSONObject? {
        if (!exists()) return null
        val b = file.readFully()
        val c = Cipher.getInstance(GCM).apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, b, 0, 12)); updateAAD(NAME.toByteArray()) }
        return JSONObject(String(c.doFinal(b, 12, b.size - 12)))
    }

    @Synchronized override fun save(o: JSONObject) {
        val c = Cipher.getInstance(GCM).apply { init(Cipher.ENCRYPT_MODE, key()); updateAAD(NAME.toByteArray()) }
        val body = c.doFinal(o.toString().toByteArray())
        val s = file.startWrite()
        try { s.write(c.iv); s.write(body); file.finishWrite(s) } catch (e: Exception) { file.failWrite(s); throw e }
    }

    /** A file this phone cannot open is kept beside the new one, never deleted unseen. */
    override fun setAside() { file.baseFile.renameTo(File(file.baseFile.parentFile, "servers-unreadable-${System.currentTimeMillis()}.bin")) }

    companion object { private const val NAME = "dartpanel-remote-list"; const val GCM = "AES/GCM/NoPadding" }
}

/** The backup file: the same list, locked with the owner's password. */
object Backup {
    private const val ROUNDS = 600_000
    private const val APP = "dartpanel-remote-backup"

    private fun key(password: String, salt: ByteArray, rounds: Int): SecretKeySpec {
        val s = PBEKeySpec(password.toCharArray(), salt, rounds, 256)
        try { return SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(s).encoded, "AES") } finally { s.clearPassword() }
    }

    fun seal(text: String, password: String): String {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }; val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val c = Cipher.getInstance(Vault.GCM).apply { init(Cipher.ENCRYPT_MODE, key(password, salt, ROUNDS), GCMParameterSpec(128, iv)); updateAAD("$APP 1 $ROUNDS".toByteArray()) }
        val e = Base64.getEncoder()
        return JSONObject().put("app", APP).put("version", 1).put("rounds", ROUNDS).put("salt", e.encodeToString(salt)).put("iv", e.encodeToString(iv))
            .put("data", e.encodeToString(c.doFinal(text.toByteArray()))).toString(1)
    }

    fun open(file: String, password: String): String {
        val o = try { JSONObject(file) } catch (e: Exception) { throw Told("This is not a backup of DartPanel Remote.") }
        val rounds = o.optInt("rounds")
        if (o.optString("app") != APP || o.optInt("version") != 1 || rounds !in 100_000..5_000_000) throw Told("This is not a backup of DartPanel Remote.")
        try {
            val d = Base64.getDecoder(); val iv = d.decode(o.getString("iv"))
            val c = Cipher.getInstance(Vault.GCM).apply { init(Cipher.DECRYPT_MODE, key(password, d.decode(o.getString("salt")), rounds), GCMParameterSpec(128, iv)); updateAAD("$APP 1 $rounds".toByteArray()) }
            return String(c.doFinal(d.decode(o.getString("data"))))
        } catch (e: Exception) { throw Told("The password is wrong, or the file is damaged.") }
    }
}
