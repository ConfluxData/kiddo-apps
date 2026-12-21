package com.confluxdata.storyshelf

import android.content.Context
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Device-local verifier and retry state. Never included in the ordinary library document. */
class ParentPin(context: Context) {
    private val prefs = context.getSharedPreferences("parent-gate", Context.MODE_PRIVATE)
    fun configured() = prefs.contains("verifier")
    fun set(pin: String) {
        require(pin.matches(Regex("[0-9]{4,8}"))) { "Choose a PIN of 4–8 digits." }
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        check(prefs.edit().putString("salt", encode(salt)).putString("verifier", encode(derive(pin, salt)))
            .putInt("failures", 0).putLong("retryAt", 0).commit()) { "Could not save your PIN. Please retry." }
    }
    fun verify(pin: String) {
        require(configured())
        require(System.currentTimeMillis() >= prefs.getLong("retryAt", 0)) { "Please wait 30 seconds before trying again." }
        val salt = Base64.getDecoder().decode(prefs.getString("salt", null) ?: error("PIN storage needs attention."))
        val expected = Base64.getDecoder().decode(prefs.getString("verifier", null) ?: error("PIN storage needs attention."))
        val correct = pin.matches(Regex("[0-9]{4,8}")) && MessageDigest.isEqual(derive(pin, salt), expected)
        val failures = if (correct) 0 else prefs.getInt("failures", 0) + 1
        check(prefs.edit().putInt("failures", if (failures >= 5) 0 else failures)
            .putLong("retryAt", if (failures >= 5) System.currentTimeMillis() + 30_000 else 0).commit())
        require(correct) { if (failures >= 5) "Too many attempts. Wait 30 seconds." else "That PIN didn't match. Try again." }
    }
    private fun derive(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, 210_000, 256)
        return try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded }
        finally { spec.clearPassword() }
    }
    private fun encode(bytes: ByteArray) = Base64.getEncoder().encodeToString(bytes)
}
