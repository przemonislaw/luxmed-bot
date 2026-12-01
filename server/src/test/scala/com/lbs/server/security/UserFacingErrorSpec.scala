package com.lbs.server.security

import com.lbs.api.exception.{GenericException, InvalidLoginOrPasswordException, SessionExpiredException}
import org.scalatest.funsuite.AnyFunSuite
import org.scalatest.matchers.should.Matchers

class UserFacingErrorSpec extends AnyFunSuite with Matchers {
  test("untrusted exception text is not forwarded to a chat, including remote API errors") {
    val marker = "SYNTHETIC_ERROR_TOKEN_92"
    Seq(new RuntimeException(marker), GenericException(400, marker), null).foreach { error =>
      UserFacingError.message(error) shouldBe "Operation failed. Please use the official LUX MED portal."
    }
    UserFacingError.message(new InvalidLoginOrPasswordException) shouldBe "Invalid login or password"
    UserFacingError.message(new SessionExpiredException) shouldBe "LUX MED session expired; log in again"
  }
}
