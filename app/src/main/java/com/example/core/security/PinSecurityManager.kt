package com.example.core.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.KeyGenerator
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class PinSecurityManager {

    private val random = SecureRandom()

    fun ensureKeystoreKeyExists() {
        try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (!keyStore.containsAlias(KEYSTORE_ALIAS)) {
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
            }
        } catch (_: Exception) {
            // Keystore may be unavailable on some JVM unit test runners; PBKDF2 remains active.
        }
    }

    fun hashPin(pin: String): Pair<String, String> {
        val normalized = com.example.core.common.MoneyFormatter.toAsciiDigits(pin.trim())
        require(normalized.length in 4..8 && normalized.all { it in '0'..'9' }) {
            "PIN must be 4 to 8 digits"
        }
        ensureKeystoreKeyExists()
        val salt = ByteArray(16).also { random.nextBytes(it) }
        val hash = pbkdf2(normalized.toCharArray(), salt)
        return Base64.encodeToString(salt, Base64.NO_WRAP) to
            Base64.encodeToString(hash, Base64.NO_WRAP)
    }

    fun verifyPin(pin: String, saltBase64: String?, hashBase64: String?): Boolean {
        if (saltBase64.isNullOrBlank() || hashBase64.isNullOrBlank()) return false
        val normalized = com.example.core.common.MoneyFormatter.toAsciiDigits(pin.trim())
        return try {
            val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
            val expectedHash = Base64.decode(hashBase64, Base64.NO_WRAP)
            val actualHash = pbkdf2(normalized.toCharArray(), salt)
            MessageDigest.isEqual(expectedHash, actualHash)
        } catch (_: Exception) {
            false
        }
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
        private const val ITERATIONS = 100_000
        private const val KEY_LENGTH_BITS = 256
    }
}
