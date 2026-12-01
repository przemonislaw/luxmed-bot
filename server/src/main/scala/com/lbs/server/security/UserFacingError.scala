package com.lbs.server.security

import com.lbs.api.exception.{InvalidLoginOrPasswordException, SessionExpiredException}

object UserFacingError {
  // Never send remote response text, parser details or arbitrary exception messages to Telegram.
  def message(error: Throwable): String = error match {
    case _: InvalidLoginOrPasswordException => "Invalid login or password"
    case _: SessionExpiredException => "LUX MED session expired; log in again"
    case _ => "Operation failed. Please use the official LUX MED portal."
  }
}
