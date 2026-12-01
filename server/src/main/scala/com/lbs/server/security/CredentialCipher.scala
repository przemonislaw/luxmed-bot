package com.lbs.server.security

import org.jasypt.util.text.TextEncryptor
import java.nio.charset.StandardCharsets.UTF_8
import java.security.SecureRandom
import java.util.{Arrays, Base64, HexFormat}
import javax.crypto.Cipher
import javax.crypto.spec.{GCMParameterSpec, SecretKeySpec}
import scala.util.control.NonFatal

/** Versioned, authenticated encryption. Never includes inputs or causes in errors. */
final class CredentialCipher(secret: String) extends TextEncryptor {
  require(secret != null && secret.matches("[0-9a-fA-F]{64}") && secret.toLowerCase.distinct.length >= 8,
    "SECURITY_SECRET must be a randomly generated 32-byte key encoded as 64 hex characters")
  private val key = new SecretKeySpec(HexFormat.of().parseHex(secret), "AES")
  private val random = new SecureRandom()
  private val prefix = "gcm1:"
  private val aad = "luxmed-bot/credentials/gcm1".getBytes(UTF_8)

  override def encrypt(message: String): String = {
    val nonce = new Array[Byte](12)
    random.nextBytes(nonce)
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, nonce))
    cipher.updateAAD(aad)
    val plaintext = message.getBytes(UTF_8)
    try prefix + Base64.getEncoder.encodeToString(nonce ++ cipher.doFinal(plaintext))
    finally Arrays.fill(plaintext, 0.toByte)
  }

  override def decrypt(encryptedMessage: String): String = {
    try {
      if (encryptedMessage == null || !encryptedMessage.startsWith(prefix))
        throw new IllegalArgumentException()
      val bytes = Base64.getDecoder.decode(encryptedMessage.substring(prefix.length))
      if (bytes.length < 28) throw new IllegalArgumentException()
      val cipher = Cipher.getInstance("AES/GCM/NoPadding")
      cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, bytes.take(12)))
      cipher.updateAAD(aad)
      val plaintext = cipher.doFinal(bytes.drop(12))
      try new String(plaintext, UTF_8)
      finally Arrays.fill(plaintext, 0.toByte)
    } catch {
      case NonFatal(_) => throw new IllegalArgumentException("Stored credentials cannot be decrypted; log in again")
    }
  }
}
