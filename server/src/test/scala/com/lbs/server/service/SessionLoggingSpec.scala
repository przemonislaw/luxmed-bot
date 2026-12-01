package com.lbs.server.service

import com.lbs.api.http.Session
import com.lbs.server.ThrowableOr
import ch.qos.logback.classic.{Level, Logger}
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import org.slf4j.LoggerFactory
import org.scalatest.funsuite.AnyFunSuite
import org.scalatest.matchers.should.Matchers
import scala.jdk.CollectionConverters.*

class SessionLoggingSpec extends AnyFunSuite with Matchers {
  test("successful and failed session calls do not log result payloads or exceptions") {
    class Service extends SessionSupport {
      protected def dataService: DataService = throw new AssertionError("Unexpected credential lookup")
      def fullLogin(username: String, password: String, secondAttempt: Boolean): ThrowableOr[Session] =
        throw new AssertionError("Unexpected login")
      def run(result: ThrowableOr[String]): ThrowableOr[String] = withSession(1)(_ => result)
    }
    val service = new Service
    val marker = "SYNTHETIC_SESSION_SECRET_9c1"
    service.addSession(1, Session(marker, "Bearer", marker, Nil))
    val logger = LoggerFactory.getLogger(classOf[Service]).asInstanceOf[Logger]
    val level = logger.getLevel
    val appender = new ListAppender[ILoggingEvent]()
    appender.start()
    logger.setLevel(Level.DEBUG)
    logger.addAppender(appender)
    try {
      service.run(Right(marker)) shouldBe Right(marker)
      service.run(Left(new RuntimeException(marker))).isLeft shouldBe true
      appender.list.size should be > 0
      appender.list.asScala.foreach { event =>
        event.getFormattedMessage should not include marker
        event.getThrowableProxy shouldBe null
      }
    } finally {
      logger.setLevel(level)
      logger.detachAppender(appender)
      appender.stop()
    }
  }
}
