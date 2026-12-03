package com.ascend.workout.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.core.content.edit
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class LockSecretsSnapshot(
    val appLockEnabled: Boolean = false,
    val biometricEnabled: Boolean = true,
    val pinSaltBase64: String? = null,
    val pinHashBase64: String? = null,
    val pinFailures: Int = 0,
    val pinRetryAtMillis: Long = 0L
) {
    val hasBackupPin: Boolean
        get() = !pinSaltBase64.isNullOrBlank() && !pinHashBase64.isNullOrBlank()
}

/**
 * Stores App Lock credentials and retry state encrypted with an AndroidKeyStore AES-256-GCM key.
 */
class LockSecretsStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Volatile
    private var cachedSnapshot: LockSecretsSnapshot? = null

    @Synchronized
    fun read(): LockSecretsSnapshot {
        cachedSnapshot?.let { return it }
        val rawLockEnabled = prefs.getBoolean(KEY_LOCK_ENABLED, false)
        val rawBio = prefs.getBoolean(KEY_LOCK_BIOMETRIC, true)
        val salt = decryptString(prefs.getString(KEY_PIN_SALT_ENC, null))
        val hash = decryptString(prefs.getString(KEY_PIN_HASH_ENC, null))
        val failures = decryptString(prefs.getString(KEY_PIN_FAILURES_ENC, null))?.toIntOrNull() ?: 0
        val retryAt = decryptString(prefs.getString(KEY_PIN_RETRY_AT_ENC, null))?.toLongOrNull() ?: 0L
        return LockSecretsSnapshot(
            appLockEnabled = rawLockEnabled,
            biometricEnabled = rawBio,
            pinSaltBase64 = salt,
            pinHashBase64 = hash,
            pinFailures = failures.coerceAtLeast(0),
            pinRetryAtMillis = retryAt.coerceAtLeast(0L)
        ).also { cachedSnapshot = it }
    }

    @Synchronized
    fun saveCredentials(
        saltBase64: String,
        hashBase64: String,
        appLockEnabled: Boolean,
        biometricEnabled: Boolean,
        useCommit: Boolean = false
    ) {
        val current = read()
        prefs.edit(commit = useCommit) {
            putBoolean(KEY_LOCK_ENABLED, appLockEnabled)
            putBoolean(KEY_LOCK_BIOMETRIC, biometricEnabled)
            putString(KEY_PIN_SALT_ENC, encryptString(saltBase64))
            putString(KEY_PIN_HASH_ENC, encryptString(hashBase64))
        }
        cachedSnapshot = current.copy(
            appLockEnabled = appLockEnabled,
            biometricEnabled = biometricEnabled,
            pinSaltBase64 = saltBase64,
            pinHashBase64 = hashBase64
        )
    }

    @Synchronized
    fun setBiometricEnabled(enabled: Boolean) {
        val current = read()
        prefs.edit { putBoolean(KEY_LOCK_BIOMETRIC, enabled) }
        cachedSnapshot = current.copy(biometricEnabled = enabled)
    }

    @Synchronized
    fun savePinRetryState(failures: Int, retryAtMillis: Long, useCommit: Boolean = false) {
        val current = read()
        // Synchronous commit preserves failed-attempt counts and cooldown deadlines across immediate process death.
        prefs.edit(commit = useCommit) {
            if (failures > 0) {
                putString(KEY_PIN_FAILURES_ENC, encryptString(failures.toString()))
            } else {
                remove(KEY_PIN_FAILURES_ENC)
            }
            if (retryAtMillis > 0L) {
                putString(KEY_PIN_RETRY_AT_ENC, encryptString(retryAtMillis.toString()))
            } else {
                remove(KEY_PIN_RETRY_AT_ENC)
            }
        }
        cachedSnapshot = current.copy(
            pinFailures = failures.coerceAtLeast(0),
            pinRetryAtMillis = retryAtMillis.coerceAtLeast(0L)
        )
    }

    @Synchronized
    fun clearAll() {
        val current = cachedSnapshot ?: LockSecretsSnapshot()
        prefs.edit {
            putBoolean(KEY_LOCK_ENABLED, false)
            remove(KEY_PIN_SALT_ENC)
            remove(KEY_PIN_HASH_ENC)
            remove(KEY_PIN_FAILURES_ENC)
            remove(KEY_PIN_RETRY_AT_ENC)
        }
        cachedSnapshot = LockSecretsSnapshot(
            appLockEnabled = false,
            biometricEnabled = current.biometricEnabled
        )
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encryptString(plaintext: String): String {
        val key = getOrCreateSecretKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        val encoder = Base64.getEncoder()
        return "${encoder.encodeToString(iv)}:${encoder.encodeToString(ciphertext)}"
    }

    private fun decryptString(encoded: String?): String? {
        if (encoded.isNullOrBlank()) return null
        val parts = encoded.split(":", limit = 2)
        if (parts.size != 2) return null
        return runCatching {
            val decoder = Base64.getDecoder()
            val iv = decoder.decode(parts[0])
            val ciphertext = decoder.decode(parts[1])
            val key = getOrCreateSecretKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
        }.getOrNull()
    }

    companion object {
        private const val PREFS_NAME = "ascend_lock_secrets"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "ascend_lock_aes_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128

        private const val KEY_LOCK_ENABLED = "lock_enabled"
        private const val KEY_LOCK_BIOMETRIC = "lock_biometric"
        private const val KEY_PIN_SALT_ENC = "pin_salt_enc"
        private const val KEY_PIN_HASH_ENC = "pin_hash_enc"
        private const val KEY_PIN_FAILURES_ENC = "pin_failures_enc"
        private const val KEY_PIN_RETRY_AT_ENC = "pin_retry_at_enc"
    }
}
