package com.phamthang.launcher.presentation.home.state

import com.phamthang.launcher.domain.model.home.WidgetSize
import com.phamthang.launcher.domain.model.theme.WidgetColors
import java.io.File

/** Giao diện theo theme của một widget trên Home: màu và ảnh nền đã tải theo từng cỡ. */
data class HomeWidgetTheme(val colors: WidgetColors, val backgrounds: Map<WidgetSize, File>)
