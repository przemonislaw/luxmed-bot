package com.lbs.server.security

import org.scalatest.funsuite.AnyFunSuite
import org.scalatest.matchers.should.Matchers
import java.util.Base64

class CredentialCipherSpec extends AnyFunSuite with Matchers {
  private val testKey = "0123456789abcdef" * 4
  private val password = "SYNTHETIC_PASSWORD_żółć_42"

  test("round trip including empty and Unicode passwords with randomized ciphertext") {
    val cipher = new CredentialCipher(testKey)
    Seq("", password).foreach { value =>
      val first = cipher.encrypt(value)
      val second = cipher.encrypt(value)
      first should not be second
      first should startWith("gcm1:")
      cipher.decrypt(first) shouldBe value
      cipher.decrypt(second) shouldBe value
    }
  }

  test("wrong key, legacy ciphertext, malformed input and every altered byte fail closed") {
    val cipher = new CredentialCipher(testKey)
    val encrypted = cipher.encrypt(password)
    val bytes = Base64.getDecoder.decode(encrypted.stripPrefix("gcm1:"))
    val tampered = bytes.indices.map { index =>
      val changed = bytes.clone()
      changed(index) = (changed(index) ^ 1).toByte
      "gcm1:" + Base64.getEncoder.encodeToString(changed)
    }
    (tampered ++ Seq(null, "", password, "gcm1:!", "gcm1:AAAA")).foreach { input =>
      val ex = intercept[IllegalArgumentException] { cipher.decrypt(input) }
      ex.getMessage shouldBe "Stored credentials cannot be decrypted; log in again"
      ex.getCause shouldBe null
    }
    intercept[IllegalArgumentException] {
      new CredentialCipher("fedcba9876543210" * 4).decrypt(encrypted)
    }.getCause shouldBe null
  }

  test("missing, placeholder and low-diversity keys cannot start encryption") {
    Seq(null, "", "some random string", "random_secret_hfjdsk72euhdsbcgg6", "a" * 64, "f" * 63).foreach { key =>
      val ex = intercept[IllegalArgumentException] { new CredentialCipher(key) }
      ex.getCause shouldBe null
      ex.getMessage should not include "random_secret_hfjdsk72euhdsbcgg6"
    }
  }
}
