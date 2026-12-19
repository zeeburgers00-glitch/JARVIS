package ai.jarvis.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores the user's AI provider API key (Groq/Gemini/OpenAI) encrypted
 * with an Android Keystore AES-GCM key. Used only for direct provider calls
 * the user explicitly configured; never sent to the JARVIS backend.
 *
 * The key is non-exportable and is never written to source code or
 * BuildConfig. Callers must not log the key or Authorization header.
 */
class AiApiKeyStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE
    )

    @Synchronized
    fun saveKey(token: String) {
        require(token.isNotBlank()) { "AI API key must not be blank" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val ciphertext = cipher.doFinal(token.toByteArray(Charsets.UTF_8))
        val encoded = listOf(
            Base64.encodeToString(cipher.iv, Base64.NO_WRAP),
            Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        ).joinToString(IV_SEPARATOR)
        check(preferences.edit().putString(TOKEN_KEY, encoded).commit()) {
            "Could not persist AI API key"
        }
    }

    @Synchronized
    fun readKey(): String? {
        val stored = preferences.getString(TOKEN_KEY, null) ?: return null
        return try {
            val parts = stored.split(IV_SEPARATOR, limit = 2)
            require(parts.size == 2) { "Invalid encrypted AI key record" }
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(TAG_LENGTH_BITS, iv))
            cipher.doFinal(ciphertext).toString(Charsets.UTF_8).takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            clearKey()
            null
        }
    }

    @Synchronized
    fun clearKey() {
        preferences.edit().remove(TOKEN_KEY).apply()
    }

    private fun getOrCreateKey(): SecretKey {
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


    fun saveProvider(providerId: String) {
        preferences.edit().putString(PROVIDER_KEY, providerId).apply()
    }

    fun readProvider(): String = preferences.getString(PROVIDER_KEY, null) ?: "groq"

    private companion object {
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val KEY_ALIAS = "jarvis_ai_provider_key_v1"
        const val PREFERENCES_NAME = "jarvis_ai_credentials"
        const val TOKEN_KEY = "encrypted_ai_key"
        const val PROVIDER_KEY = "provider_id"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val TAG_LENGTH_BITS = 128
        const val IV_SEPARATOR = "."
    }
}
