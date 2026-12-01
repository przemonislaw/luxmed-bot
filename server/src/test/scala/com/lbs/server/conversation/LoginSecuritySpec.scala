package com.lbs.server.conversation

import com.lbs.bot.Bot
import com.lbs.bot.model.{Command, Message, MessageSource, TelegramMessageSourceSystem}
import com.lbs.server.conversation.base.Interactional
import com.lbs.server.lang.Localization
import com.lbs.server.service.{ApiService, DataService}
import org.jasypt.util.text.TextEncryptor
import org.mockito.Mockito.*

class LoginSecuritySpec extends AkkaTestKit {
  "Password login" must {
    "refuse collection by default without encrypting, authenticating or storing a password" in {
      val source = MessageSource(TelegramMessageSourceSystem, "1")
      val bot = mock(classOf[Bot])
      val dataService = mock(classOf[DataService])
      val apiService = mock(classOf[ApiService])
      val encryptor = mock(classOf[TextEncryptor])
      val login = new Login(source, bot, dataService, apiService, encryptor,
        mock(classOf[Localization]), mock(classOf[Interactional]))(system)
      login.start()
      login ! Command(source, Message("1", Some("/login")))
      verify(bot, timeout(3000)).sendMessage(source,
        "Password login through Telegram is disabled. Use the official LUX MED portal.")
      verifyNoInteractions(dataService, apiService, encryptor)
      login.destroy()
    }
  }
}
