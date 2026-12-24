package com.phamthang.base.navigation

import android.app.Activity
import android.content.Context
import android.content.Intent
import com.phamthang.base.ui.default_ui.setting.SettingActivity
import com.phamthang.base.ui.feature.add_widget.AddWidgetActivity
import com.phamthang.base.ui.feature.weather.WeatherActivity
import com.phamthang.launcher.presentation.navigation.LauncherNavigator
import javax.inject.Inject

class LauncherNavigatorImpl @Inject constructor() : LauncherNavigator {

    override fun openSettings(context: Context) {
        context.startActivity(Intent(context, SettingActivity::class.java))
    }

    override fun openAddWidget(context: Context, page: Int) {
        val intent = Intent(context, AddWidgetActivity::class.java).apply {
            putExtra(AddWidgetActivity.EXTRA_TARGET_PAGE, page)
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(intent)
    }

    override fun openWeather(context: Context) {
        context.startActivity(Intent(context, WeatherActivity::class.java))
    }
}
