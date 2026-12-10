package com.personalos.app.data.backup

import android.util.Base64
import kotlinx.serialization.json.Json
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class BackupCryptoException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * PBKDF2WithHmacSHA256 (210,000 iterations) + AES-256-GCM authenticated encryption.
 * Zeroes derived key bytes and password char arrays immediately after use.
 */
class BackupCryptoEngine(
    private val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
) {
    private val secureRandom = SecureRandom()

    fun encryptPayload(
        payload: PersonalOsBackupPayload,
        passphrase: CharArray
    ): String {
        require(passphrase.isNotEmpty()) { "Backup passphrase cannot be empty" }

        val salt = ByteArray(SALT_BYTES).also(secureRandom::nextBytes)
        val iv = ByteArray(IV_BYTES).also(secureRandom::nextBytes)
        val derivedKeyBytes = deriveAesKey(passphrase, salt, KDF_ITERATIONS)

        return try {
            val secretKey = SecretKeySpec(derivedKeyBytes, "AES")
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORM)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))

            val plainJsonBytes = json.encodeToString(payload).toByteArray(StandardCharsets.UTF_8)
            val cipherText = cipher.doFinal(plainJsonBytes)

            val envelope = EncryptedBackupEnvelope(
                iterations = KDF_ITERATIONS,
                saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP),
                ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP),
                cipherTextBase64 = Base64.encodeToString(cipherText, Base64.NO_WRAP),
                createdAtEpochMillis = payload.exportedAtEpochMillis
            )
            json.encodeToString(envelope)
        } catch (t: Throwable) {
            throw BackupCryptoException("Failed to encrypt backup", t)
        } finally {
            derivedKeyBytes.fill(0)
            passphrase.fill('\u0000')
        }
    }

    fun decryptEnvelope(
        encryptedJson: String,
        passphrase: CharArray
    ): PersonalOsBackupPayload {
        require(passphrase.isNotEmpty()) { "Backup passphrase cannot be empty" }

        val envelope = try {
            json.decodeFromString<EncryptedBackupEnvelope>(encryptedJson)
        } catch (t: Throwable) {
            passphrase.fill('\u0000')
            throw BackupCryptoException("Invalid backup file format", t)
        }

        val salt = Base64.decode(envelope.saltBase64, Base64.NO_WRAP)
        val iv = Base64.decode(envelope.ivBase64, Base64.NO_WRAP)
        val cipherBytes = Base64.decode(envelope.cipherTextBase64, Base64.NO_WRAP)
        val derivedKeyBytes = deriveAesKey(passphrase, salt, envelope.iterations)

        return try {
            val secretKey = SecretKeySpec(derivedKeyBytes, "AES")
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORM)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            val plainBytes = cipher.doFinal(cipherBytes)
            json.decodeFromString<PersonalOsBackupPayload>(
                String(plainBytes, StandardCharsets.UTF_8)
            )
        } catch (t: Throwable) {
            throw BackupCryptoException("Wrong passphrase or corrupted encrypted backup", t)
        } finally {
            derivedKeyBytes.fill(0)
            passphrase.fill('\u0000')
        }
    }

    private fun deriveAesKey(
        passphrase: CharArray,
        salt: ByteArray,
        iterations: Int
    ): ByteArray {
        val spec = PBEKeySpec(passphrase, salt, iterations, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance(KDF_ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private companion object {
        const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
        const val AES_GCM_TRANSFORM = "AES/GCM/NoPadding"
        const val KDF_ITERATIONS = 210_000
        const val KEY_BITS = 256
        const val SALT_BYTES = 16
        const val IV_BYTES = 12
        const val GCM_TAG_BITS = 128
    }
}