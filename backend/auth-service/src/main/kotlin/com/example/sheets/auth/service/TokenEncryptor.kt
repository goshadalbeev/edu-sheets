package com.example.sheets.auth.service

import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

@Service
class TokenEncryptor(
    @Value("\${google.token.encryption-key}") private val keyBase64: String,
) {
    companion object {
        private const val ALGORITHM = "AES/GCM/NoPadding"
        private const val IV_LENGTH = 12
        private const val TAG_BITS = 128
        private const val KEY_BYTES = 32
    }

    private val key: SecretKey by lazy {
        val raw = Base64.getDecoder().decode(keyBase64.trim())
        require(raw.size == KEY_BYTES) { "Invalid token encryption key configuration" }
        SecretKeySpec(raw, "AES")
    }

    private val random = SecureRandom()

    fun encrypt(plaintext: String): String {
        val iv = ByteArray(IV_LENGTH).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance(ALGORITHM)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        val ciphertextWithTag: ByteArray = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(IV_LENGTH + ciphertextWithTag.size)
        System.arraycopy(iv, 0, combined, 0, IV_LENGTH)
        System.arraycopy(ciphertextWithTag, 0, combined, IV_LENGTH, ciphertextWithTag.size)
        return Base64.getEncoder().encodeToString(combined)
    }

    fun decrypt(encrypted: String): String {
        val combined: ByteArray = Base64.getDecoder().decode(encrypted.trim())
        require(combined.size > IV_LENGTH) { "Invalid encrypted value: too short" }
        val iv = combined.copyOfRange(0, IV_LENGTH)
        val ciphertext = combined.copyOfRange(IV_LENGTH, combined.size)
        val cipher = Cipher.getInstance(ALGORITHM)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }
}
