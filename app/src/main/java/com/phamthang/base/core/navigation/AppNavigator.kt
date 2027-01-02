package com.phamthang.base.core.navigation

import android.content.Context

/** Lets core/ open screens without knowing them. presentation/ provides the implementation. */
interface AppNavigator {
    fun openNoInternet(context: Context)
}
