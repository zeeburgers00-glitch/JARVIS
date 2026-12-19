package ai.jarvis.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Generates and stores a per-install memory capability key encrypted by Android Keystore.
 * The raw key is only returned to the API client and is never logged or placed in URLs.
 */
class MemoryKeyStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE
    )

    @Synchronized
    fun getOrCreateKey(): String {
        readKey()?.let { return it }
        val bytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val generated = bytes.joinToString("") { "%02x".format(it.toInt() and 0xff) }
        saveKey(generated)
        return generated
    }

    @Synchronized
    fun readKey(): String? {
        val stored = preferences.getString(MEMORY_KEY, null) ?: return null
        return try {
            val parts = stored.split(IV_SEPARATOR, limit = 2)
            require(parts.size == 2) { "Invalid encrypted memory key record" }
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                getOrCreateKeystoreKey(),
                GCMParameterSpec(TAG_LENGTH_BITS, iv)
            )
            cipher.doFinal(ciphertext).toString(Charsets.UTF_8).takeIf { it.length == 64 }
        } catch (_: Exception) {
            clearKey()
            null
        }
    }

    @Synchronized
    fun clearKey() {
        preferences.edit().remove(MEMORY_KEY).apply()
    }

    private fun saveKey(value: String) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKeystoreKey())
        val ciphertext = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        val encoded = listOf(
            Base64.encodeToString(cipher.iv, Base64.NO_WRAP),
            Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        ).joinToString(IV_SEPARATOR)
        check(preferences.edit().putString(MEMORY_KEY, encoded).commit()) {
            "Could not persist JARVIS memory key."
        }
    }

    private fun getOrCreateKeystoreKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEY_STORE
        )
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val KEY_ALIAS = "jarvis_memory_key_v1"
        const val PREFERENCES_NAME = "jarvis_secure_memory"
        const val MEMORY_KEY = "encrypted_memory_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val TAG_LENGTH_BITS = 128
        const val IV_SEPARATOR = "."
    }
}
