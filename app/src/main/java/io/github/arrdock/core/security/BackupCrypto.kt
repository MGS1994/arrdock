package io.github.arrdock.core.security

import android.util.Base64
import androidx.annotation.Keep
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

@Keep
@Serializable
internal data class EncryptedBackupEnvelope(
    val encrypted: Boolean = true,
    val salt: String,
    val iv: String,
    val data: String
)

/**
 * Pure JDK/Android AES-256-GCM + PBKDF2WithHmacSHA256 backup encryption.
 * Zero extra dependencies.
 */
object BackupCrypto {
    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    fun encrypt(plaintext: String, passphrase: String): String {
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }
        val key = deriveKey(passphrase, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))

        val envelope = EncryptedBackupEnvelope(
            encrypted = true,
            salt = Base64.encodeToString(salt, Base64.NO_WRAP),
            iv = Base64.encodeToString(iv, Base64.NO_WRAP),
            data = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        )
        return json.encodeToString(envelope)
    }

    fun isEncrypted(raw: String): Boolean =
        raw.contains("\"encrypted\"") && raw.contains("\"salt\"") && raw.contains("\"iv\"")

    fun decrypt(raw: String, passphrase: String): String {
        val env = json.decodeFromString<EncryptedBackupEnvelope>(raw)
        val salt = Base64.decode(env.salt, Base64.NO_WRAP)
        val iv = Base64.decode(env.iv, Base64.NO_WRAP)
        val ciphertext = Base64.decode(env.data, Base64.NO_WRAP)
        val key = deriveKey(passphrase, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, ITERATIONS, KEY_BITS)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }
}
