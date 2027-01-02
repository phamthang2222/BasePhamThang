package com.phamthang.base.presentation.navigation

import android.content.Context
import android.content.Intent
import com.phamthang.base.core.navigation.AppNavigator
import com.phamthang.base.presentation.default_ui.no_internet.NoInternetActivity
import javax.inject.Inject

class AppNavigatorImpl @Inject constructor() : AppNavigator {

    override fun openNoInternet(context: Context) {
        val intent = Intent(context, NoInternetActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
