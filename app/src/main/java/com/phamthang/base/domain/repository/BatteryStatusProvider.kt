package com.phamthang.base.domain.repository

import com.phamthang.launcher.presentation.home.homewidget.BatteryInfo

interface BatteryStatusProvider {
    fun readBatteryInfo(): BatteryInfo
}
