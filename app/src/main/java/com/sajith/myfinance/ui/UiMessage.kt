package com.sajith.myfinance.ui

import androidx.annotation.StringRes

/** Something to tell the user. The text is looked up on screen, in the language chosen there. */
data class UiMessage(@StringRes val text: Int, val args: List<Any> = emptyList()) {
    constructor(@StringRes text: Int, vararg args: Any) : this(text, args.toList())
}

/** Keeps a screen's data flowing through a rotation, but stops soon after the user leaves. */
const val STOP_TIMEOUT_MS = 5_000L
