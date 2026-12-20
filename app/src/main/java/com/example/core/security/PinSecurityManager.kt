package com.example.core.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

class PinSecurityManager {

    private val random = SecureRandom()

    fun ensureKeystoreKeyExists(): SecretKey? {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getKey(KEYSTORE_ALIAS, null) as? SecretKey
            if (existing != null) return existing

            val keyGen = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                ANDROID_KEYSTORE
            )
            keyGen.init(
                KeyGenParameterSpec.Builder(
                    KEYSTORE_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
            keyGen.generateKey()
        } catch (_: Exception) {
            // Keystore may be unavailable on JVM unit test runners; PBKDF2 remains active.
            null
        }
    }

    fun hashPin(pin: String): Pair<String, String> {
        val normalized = com.example.core.common.MoneyFormatter.toAsciiDigits(pin.trim())
        require(normalized.length in 4..8 && normalized.all { it in '0'..'9' }) {
            "PIN must be 4 to 8 digits"
        }
        val keystoreKey = ensureKeystoreKeyExists()
        val salt = ByteArray(16).also { random.nextBytes(it) }
        val hash = pbkdf2(normalized.toCharArray(), salt)
        val saltStr = wrapIfKeyAvailable(salt, keystoreKey)
        val hashStr = wrapIfKeyAvailable(hash, keystoreKey)
        return saltStr to hashStr
    }

    fun verifyPin(pin: String, saltStored: String?, hashStored: String?): Boolean {
        if (saltStored.isNullOrBlank() || hashStored.isNullOrBlank()) return false
        val normalized = com.example.core.common.MoneyFormatter.toAsciiDigits(pin.trim())
        if (normalized.length !in 4..8 || !normalized.all { it in '0'..'9' }) return false
        return try {
            val keystoreKey = ensureKeystoreKeyExists()
            val salt = unwrapIfNeeded(saltStored, keystoreKey) ?: return false
            val expectedHash = unwrapIfNeeded(hashStored, keystoreKey) ?: return false
            val actualHash = pbkdf2(normalized.toCharArray(), salt)
            MessageDigest.isEqual(expectedHash, actualHash)
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Checks whether the stored PIN credentials are wrapped with Android Keystore.
     */
    fun isKeystoreWrapped(storedValue: String?): Boolean =
        storedValue?.startsWith(KEYSTORE_PREFIX) == true

    private fun wrapIfKeyAvailable(rawBytes: ByteArray, key: SecretKey?): String {
        if (key != null) {
            try {
                val cipher = Cipher.getInstance(AES_GCM_TRANSFORM)
                cipher.init(Cipher.ENCRYPT_MODE, key)
                val iv = cipher.iv
                val cipherBytes = cipher.doFinal(rawBytes)
                val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
                val ctB64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
                return "$KEYSTORE_PREFIX$ivB64:$ctB64"
            } catch (_: Exception) {
                // Fall back to base64 encoding only if Keystore cipher fails unexpectedly.
            }
        }
        return Base64.encodeToString(rawBytes, Base64.NO_WRAP)
    }

    private fun unwrapIfNeeded(stored: String, key: SecretKey?): ByteArray? {
        if (!stored.startsWith(KEYSTORE_PREFIX)) {
            return Base64.decode(stored, Base64.NO_WRAP)
        }
        if (key == null) return null
        val payload = stored.removePrefix(KEYSTORE_PREFIX)
        val parts = payload.split(":")
        if (parts.size != 2) return null
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val cipherBytes = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORM)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return cipher.doFinal(cipherBytes)
    }

    private fun pbkdf2(chars: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(chars, salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEYSTORE_ALIAS = "rentledger_pin_guard"
        private const val AES_GCM_TRANSFORM = "AES/GCM/NoPadding"
        private const val KEYSTORE_PREFIX = "ks1:"
        private const val ITERATIONS = 100_000
        private const val KEY_LENGTH_BITS = 256
    }
}
