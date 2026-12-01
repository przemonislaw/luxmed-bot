package com.lbs.api.http

import cats.instances.either.*
import com.lbs.api.json.JsonSerializer
import com.lbs.api.json.model.*
import com.lbs.api.json.model.JsonCodecs.given
import ch.qos.logback.classic.{Level, Logger}
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import org.slf4j.LoggerFactory
import org.scalatest.funsuite.AnyFunSuite
import org.scalatest.matchers.should.Matchers
import sttp.client3.*
import sttp.client3.testing.SttpBackendStub
import sttp.model.{Header, StatusCode}
import java.net.HttpCookie
import scala.jdk.CollectionConverters.*

class SensitiveLoggingSpec extends AnyFunSuite with Matchers {
  private type ThrowableOr[T] = Either[Throwable, T]
  private val marker = "SYNTHETIC_SECRET_f19d0c"

  private def captured(run: => Unit): Unit = {
    val logger = LoggerFactory.getLogger("com.lbs.api").asInstanceOf[Logger]
    val previous = logger.getLevel
    val appender = new ListAppender[ILoggingEvent]()
    appender.start()
    logger.setLevel(Level.ALL)
    logger.addAppender(appender)
    try {
      run
      appender.list.size should be > 0
      appender.list.asScala.foreach { event =>
        event.getFormattedMessage should not include marker
        event.getThrowableProxy shouldBe null
      }
    } finally {
      logger.detachAppender(appender)
      logger.setLevel(previous)
      appender.stop()
    }
  }

  test("HTTP logs omit URL, query, credentials, cookies and response payload without changing transport") {
    var received = false
    given backend: SttpBackend[Identity, Any] = SttpBackendStub.synchronous
      .whenRequestMatches { req =>
        received = req.uri.toString.contains(marker) && req.headers.exists(_.value.contains(marker))
        true
      }
      .thenRespond(Response.ok(s"{\"access_token\":\"$marker\"}").copy(
        headers = Seq(Header("Set-Cookie", s"session=$marker"), Header("Authorization-Token", marker))))
    captured {
      val result: ThrowableOr[LuxmedResponse[String]] = basicRequest
        .post(uri"https://example.test/$marker?token=$marker")
        .header("Authorization", s"Bearer $marker")
        .cookie("session", marker)
        .body(Map("username" -> marker, "password" -> marker))
        .response(asStringAlways).invoke
      result.toOption.get.body should include(marker)
      received shouldBe true
    }
  }

  test("HTTP error body and backend exception do not escape through exceptions or logs") {
    for (json <- Seq(s"{\"Message\":\"$marker\"}", marker)) {
      given backend: SttpBackend[Identity, Any] = SttpBackendStub.synchronous
        .whenAnyRequest.thenRespond(Response(json, StatusCode.BadRequest))
      captured {
        val result: ThrowableOr[LuxmedResponse[String]] = basicRequest
          .get(uri"https://example.test/").response(asStringAlways).invoke
        val error = result.swap.toOption.get
        error.getMessage should not include marker
        error.getCause shouldBe null
      }
    }
    given backend: SttpBackend[Identity, Any] = SttpBackendStub.synchronous
      .whenAnyRequest.thenRespond(throw new RuntimeException(marker))
    captured {
      val result: ThrowableOr[LuxmedResponse[String]] = basicRequest
        .get(uri"https://example.test/").response(asStringAlways).invoke
      result.swap.toOption.get.getMessage should not include marker
      result.swap.toOption.get.getCause shouldBe null
    }
  }

  test("malformed JSON errors discard raw input and parser details; serialization does not log secrets") {
    captured {
      for (input <- Seq(marker, s"{\"access_token\":\"$marker\"}")) {
        val error = intercept[RuntimeException] { JsonSerializer.extract[LoginResponse](input) }
        error.getMessage shouldBe "LUX MED JSON decode error"
        error.getCause shouldBe null
      }
      JsonSerializer.write(LoginResponse(marker, 1, marker, "Bearer")) should include(marker)
      // A harmless HTTP request gives a positive control for the log capture.
      given backend: SttpBackend[Identity, Any] = SttpBackendStub.synchronous.whenAnyRequest.thenRespond("ok")
      val result: ThrowableOr[LuxmedResponse[String]] = basicRequest.get(uri"https://example.test/").response(asStringAlways).invoke
      result.isRight shouldBe true
    }
  }

  test("session and token model string representations are safe") {
    val cookies = Seq(new HttpCookie("session", marker))
    Seq(Session(marker, marker, marker, cookies), XsrfToken(marker, cookies),
      LoginResponse(marker, 1, marker, marker), LuxmedResponse(marker, 200, cookies, Map("Set-Cookie" -> marker)))
      .foreach(_.toString should not include marker)
  }
}
