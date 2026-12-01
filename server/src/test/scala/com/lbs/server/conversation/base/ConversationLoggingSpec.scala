package com.lbs.server.conversation.base

import com.lbs.server.conversation.AkkaTestKit
import org.apache.pekko.actor.ActorSystem
import ch.qos.logback.classic.{Level, Logger}
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import org.slf4j.LoggerFactory
import scala.jdk.CollectionConverters.*

class ConversationLoggingSpec extends AkkaTestKit {
  "Conversation logging" must {
    "omit unhandled input, state and exception messages" in {
      val marker = "SYNTHETIC_CONVERSATION_SECRET_5b2"
      class TestConversation(val actorSystem: ActorSystem) extends Conversation[String] {
        private def waiting: Step = monologue {
          case Msg(number: Int, _) => throw new RuntimeException(marker)
        }
        entryPoint(waiting, marker)
      }
      val conversation = new TestConversation(system)
      val logger = LoggerFactory.getLogger(classOf[TestConversation]).asInstanceOf[Logger]
      val level = logger.getLevel
      val appender = new ListAppender[ILoggingEvent]()
      appender.start()
      logger.setLevel(Level.ALL)
      logger.addAppender(appender)
      try {
        conversation.initializeConversation()
        conversation.makeStepTransition(marker)
        conversation.makeStepTransition(1)
        assert(appender.list.size >= 2)
        appender.list.asScala.foreach { event =>
          assert(!event.getFormattedMessage.contains(marker))
          assert(event.getThrowableProxy == null)
        }
      } finally {
        logger.setLevel(level)
        logger.detachAppender(appender)
        appender.stop()
      }
    }
  }
}
