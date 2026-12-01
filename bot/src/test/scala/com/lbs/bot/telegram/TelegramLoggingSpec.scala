package com.lbs.bot.telegram

import ch.qos.logback.classic.{Level, Logger}
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.bot4s.telegram.models.{Chat, ChatType, Message}
import org.slf4j.LoggerFactory
import org.scalatest.funsuite.AnyFunSuite
import org.scalatest.matchers.should.Matchers
import scala.concurrent.{Await, Future}
import scala.concurrent.duration.*
import scala.jdk.CollectionConverters.*

class TelegramLoggingSpec extends AnyFunSuite with Matchers {
  test("incoming password is delivered to handler but absent from DEBUG logs") {
    val marker = "SYNTHETIC_TELEGRAM_PASSWORD_71"
    var received = false
    val logger = LoggerFactory.getLogger(classOf[TelegramClient]).asInstanceOf[Logger]
    val level = logger.getLevel
    val appender = new ListAppender[ILoggingEvent]()
    appender.start()
    logger.addAppender(appender)
    logger.setLevel(Level.DEBUG)
    try {
      val client = new TelegramClient(event => received = event.msg.text.contains(marker), "synthetic-token")
      val message = Message(messageId = 1, date = 0, chat = Chat(1L, ChatType.Private), text = Some(marker))
      Await.result(client.receiveMessage(message), 3.seconds)
      received shouldBe true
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
