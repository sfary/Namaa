package com.sfary.namaa.data.repo

import androidx.annotation.StringRes

/** A user-correctable input problem; [messageRes] is shown to the user. */
class ValidationException(@param:StringRes val messageRes: Int) : Exception()
