package com.sekusarisu.nenami.ui.screen

import com.sekusarisu.nenami.domain.repository.SessionExpiredException

fun Throwable.isSessionAuthError(): Boolean =
    this is SessionExpiredException || message?.contains("401 Unauthorized") == true
