package com.imagevault.app.security

import android.content.SharedPreferences
import java.util.Base64

/**
 * Stores only the salt, the derived hash and the iteration count. The raw PIN is never persisted.
 *
 * Both [savePin] and [verifyPin] run PBKDF2 and must be called off the main thread.
 */
class PinStore(private val prefs: SharedPreferences) {

    fun hasPin(): Boolean =
        prefs.contains(KEY_SALT) && prefs.contains(KEY_HASH) && prefs.contains(KEY_ITERATIONS)

    /** Returns true only if the credentials were durably written. */
    fun savePin(pin: String): Boolean {
        if (!PinHasher.isValidPin(pin)) return false
        val salt = PinHasher.generateSalt()
        val iterations = PinHasher.DEFAULT_ITERATIONS
        val hash = PinHasher.hash(pin, salt, iterations)
        return prefs.edit()
            .putString(KEY_SALT, Base64.getEncoder().encodeToString(salt))
            .putString(KEY_HASH, Base64.getEncoder().encodeToString(hash))
            .putInt(KEY_ITERATIONS, iterations)
            .commit()
    }

    fun verifyPin(pin: String): Boolean {
        val salt = prefs.getString(KEY_SALT, null) ?: return false
        val hash = prefs.getString(KEY_HASH, null) ?: return false
        val iterations = prefs.getInt(KEY_ITERATIONS, 0)
        if (iterations <= 0) return false
        return try {
            PinHasher.verify(
                pin = pin,
                salt = Base64.getDecoder().decode(salt),
                expectedHash = Base64.getDecoder().decode(hash),
                iterations = iterations
            )
        } catch (e: IllegalArgumentException) {
            false // corrupt stored value: treat as failed verification
        }
    }

    private companion object {
        const val KEY_SALT = "pin_salt"
        const val KEY_HASH = "pin_hash"
        const val KEY_ITERATIONS = "pin_iterations"
    }
}
