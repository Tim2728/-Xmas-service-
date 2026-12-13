package com.example.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class SaltedPasswordHash(
  val saltHex: String,
  val hashHex: String,
)

object AppPasscodeHasher {

  const val MIN_PASSWORD_LENGTH = 6
  private const val SALT_BYTES = 16
  private const val KEY_LENGTH_BYTES = 32
  private const val ITERATIONS = 65_536

  fun createSaltedHash(plainPassword: String): SaltedPasswordHash {
    val salt = ByteArray(SALT_BYTES)
    SecureRandom().nextBytes(salt)
    val hash = derivePbkdf2HmacSha256(plainPassword.toByteArray(Charsets.UTF_8), salt)
    return SaltedPasswordHash(
      saltHex = salt.toHex(),
      hashHex = hash.toHex(),
    )
  }

  fun verifyPassword(
    plainPassword: String,
    saltHex: String,
    expectedHashHex: String,
  ): Boolean {
    if (plainPassword.isEmpty() || saltHex.isBlank() || expectedHashHex.isBlank()) return false
    val salt = runCatching { hexToBytes(saltHex) }.getOrNull() ?: return false
    val expectedHash = runCatching { hexToBytes(expectedHashHex) }.getOrNull() ?: return false
    if (salt.isEmpty() || expectedHash.size != KEY_LENGTH_BYTES) return false

    val computed = derivePbkdf2HmacSha256(plainPassword.toByteArray(Charsets.UTF_8), salt)
    return MessageDigest.isEqual(computed, expectedHash)
  }

  private fun derivePbkdf2HmacSha256(passwordBytes: ByteArray, salt: ByteArray): ByteArray {
    val mac = Mac.getInstance("HmacSHA256")
    mac.init(SecretKeySpec(passwordBytes, "HmacSHA256"))

    // 1 block (32 bytes) matches HMAC-SHA256 digest length.
    val initialInput = ByteArray(salt.size + 4)
    System.arraycopy(salt, 0, initialInput, 0, salt.size)
    initialInput[salt.size] = 0
    initialInput[salt.size + 1] = 0
    initialInput[salt.size + 2] = 0
    initialInput[salt.size + 3] = 1

    var u = mac.doFinal(initialInput)
    val result = u.copyOf()
    for (i in 1 until ITERATIONS) {
      u = mac.doFinal(u)
      for (j in result.indices) {
        result[j] = (result[j].toInt() xor u[j].toInt()).toByte()
      }
    }
    return result
  }

  private fun ByteArray.toHex(): String {
    val chars = CharArray(size * 2)
    val hexDigits = "0123456789abcdef"
    for (i in indices) {
      val v = this[i].toInt() and 0xFF
      chars[i * 2] = hexDigits[v ushr 4]
      chars[i * 2 + 1] = hexDigits[v and 0x0F]
    }
    return String(chars)
  }

  private fun hexToBytes(hex: String): ByteArray {
    require(hex.length % 2 == 0) { "Invalid hex length" }
    return ByteArray(hex.length / 2) { index ->
      val high = Character.digit(hex[index * 2], 16)
      val low = Character.digit(hex[index * 2 + 1], 16)
      require(high >= 0 && low >= 0) { "Invalid hex character" }
      ((high shl 4) or low).toByte()
    }
  }
}
