package com.bd2germany.app.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper

/** The activity behind a Compose context, for windows that Android opens on top of it. */
tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
