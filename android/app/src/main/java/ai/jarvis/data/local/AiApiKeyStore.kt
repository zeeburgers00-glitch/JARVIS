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
 * Stores one encrypted API key per provider. AES-GCM keys are non-exportable
 * Android Keystore keys; credentials are never written to source or BuildConfig.
 */
class AiApiKeyStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE
    )

    @Synchronized
    fun saveKey(token: String, providerId: String = readProvider()) {
        require(token.isNotBlank()) { "AI API key must not be blank" }
        require(providerId.matches(Regex("[a-z0-9_-]{2,32}"))) { "Invalid provider ID" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val ciphertext = cipher.doFinal(token.toByteArray(Charsets.UTF_8))
        val encoded = listOf(
            Base64.encodeToString(cipher.iv, Base64.NO_WRAP),
            Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        ).joinToString(IV_SEPARATOR)
        check(preferences.edit().putString(tokenKey(providerId), encoded).commit()) {
            "Could not persist AI API key"
        }
    }

    @Synchronized
    fun readKey(providerId: String = readProvider()): String? {
        require(providerId.matches(Regex("[a-z0-9_-]{2,32}"))) { "Invalid provider ID" }
        var stored = preferences.getString(tokenKey(providerId), null)
        if (stored == null) {
            // Migrate the single-key format from releases before multi-provider
            // support, but only to the provider that was selected when it was saved.
            val legacy = preferences.getString(LEGACY_TOKEN_KEY, null)
            if (legacy != null && readProvider() == providerId) {
                preferences.edit()
                    .putString(tokenKey(providerId), legacy)
                    .remove(LEGACY_TOKEN_KEY)
                    .commit()
                stored = legacy
            }
        }
        stored ?: return null
        return try {
            val parts = stored.split(IV_SEPARATOR, limit = 2)
            require(parts.size == 2) { "Invalid encrypted AI key record" }
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(TAG_LENGTH_BITS, iv))
            cipher.doFinal(ciphertext).toString(Charsets.UTF_8).takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            clearKey(providerId)
            null
        }
    }

    @Synchronized
    fun clearKey(providerId: String = readProvider()) {
        preferences.edit().remove(tokenKey(providerId)).apply()
        if (readProvider() == providerId) {
            preferences.edit().remove(LEGACY_TOKEN_KEY).apply()
        }
    }

    fun saveProvider(providerId: String) {
        require(providerId.matches(Regex("[a-z0-9_-]{2,32}"))) { "Invalid provider ID" }
        check(preferences.edit().putString(PROVIDER_KEY, providerId).commit()) {
            "Could not save selected provider"
        }
    }

    fun readProvider(): String = preferences.getString(PROVIDER_KEY, null) ?: "groq"

    private fun tokenKey(providerId: String): String = "$TOKEN_KEY_PREFIX$providerId"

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

    private companion object {
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val KEY_ALIAS = "jarvis_ai_provider_key_v1"
        const val PREFERENCES_NAME = "jarvis_ai_credentials"
        const val TOKEN_KEY_PREFIX = "encrypted_ai_key_"
        const val LEGACY_TOKEN_KEY = "encrypted_ai_key"
        const val PROVIDER_KEY = "provider_id"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val TAG_LENGTH_BITS = 128
        const val IV_SEPARATOR = "."
    }
}
