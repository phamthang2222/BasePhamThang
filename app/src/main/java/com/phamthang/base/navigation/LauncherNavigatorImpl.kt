package com.phamthang.base.navigation

import android.content.Context
import android.content.Intent
import com.phamthang.base.ui.default_ui.setting.SettingActivity
import com.phamthang.base.ui.feature.add_widget.AddWidgetActivity
import com.phamthang.launcher.navigation.LauncherNavigator
import javax.inject.Inject

class LauncherNavigatorImpl @Inject constructor() : LauncherNavigator {

    override fun openSettings(context: Context) {
        context.startActivity(Intent(context, SettingActivity::class.java))
    }

    override fun openAddWidget(context: Context) {
        context.startActivity(Intent(context, AddWidgetActivity::class.java))
    }
}
