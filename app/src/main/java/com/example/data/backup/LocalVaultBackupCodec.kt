package com.example.data.backup

import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Zero-trust, zero-cost encrypted local workspace backup codec (WhatsApp-style local export/restore).
 * Uses PBKDF2-HMAC-SHA256 (100,000 iterations) + AES-256-GCM with random salt and IV so exported
 * `.atisa.enc` backups can be stored locally or synced anywhere without trusting a backend server.
 */
object LocalVaultBackupCodec {
    private const val PBKDF2_ALGO = "PBKDF2WithHmacSHA256"
    private const val AES_GCM_ALGO = "AES/GCM/NoPadding"
    private const val ITERATIONS = 100_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    private val secureRandom = SecureRandom()

    fun encryptSnapshot(plaintextJson: String, passphrase: String): String {
        require(passphrase.length >= 6) { "Backup passphrase must be at least 6 characters." }
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { secureRandom.nextBytes(it) }
        val key = deriveKey(passphrase, salt)

        val cipher = Cipher.getInstance(AES_GCM_ALGO)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plaintextJson.toByteArray(StandardCharsets.UTF_8))

        val b64 = Base64.getEncoder()
        return buildString {
            append("{")
            append("\"version\":1,")
            append("\"alg\":\"PBKDF2-SHA256+AES-256-GCM\",")
            append("\"iterations\":").append(ITERATIONS).append(",")
            append("\"salt\":\"").append(b64.encodeToString(salt)).append("\",")
            append("\"iv\":\"").append(b64.encodeToString(iv)).append("\",")
            append("\"data\":\"").append(b64.encodeToString(ciphertext)).append("\"")
            append("}")
        }
    }

    fun decryptSnapshot(envelopeJson: String, passphrase: String): String {
        val saltB64 = extractJsonString(envelopeJson, "salt")
            ?: throw IllegalArgumentException("Invalid backup envelope: missing salt.")
        val ivB64 = extractJsonString(envelopeJson, "iv")
            ?: throw IllegalArgumentException("Invalid backup envelope: missing iv.")
        val dataB64 = extractJsonString(envelopeJson, "data")
            ?: throw IllegalArgumentException("Invalid backup envelope: missing data.")

        val b64 = Base64.getDecoder()
        val salt = b64.decode(saltB64)
        val iv = b64.decode(ivB64)
        val ciphertext = b64.decode(dataB64)
        val key = deriveKey(passphrase, salt)

        val cipher = Cipher.getInstance(AES_GCM_ALGO)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val plaintext = cipher.doFinal(ciphertext)
        return String(plaintext, StandardCharsets.UTF_8)
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, ITERATIONS, KEY_BITS)
        val keyBytes = SecretKeyFactory.getInstance(PBKDF2_ALGO).generateSecret(spec).encoded
        return SecretKeySpec(keyBytes, "AES")
    }

    private fun extractJsonString(json: String, field: String): String? {
        val regex = Regex("\"$field\"\\s*:\\s*\"([^\"]+)\"")
        return regex.find(json)?.groupValues?.getOrNull(1)
    }
}
