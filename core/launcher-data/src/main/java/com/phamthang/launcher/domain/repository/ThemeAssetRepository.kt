package com.phamthang.launcher.domain.repository

import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.domain.model.home.WidgetSize
import com.phamthang.launcher.domain.model.theme.IconSlot
import java.io.File

/** Truy cập ảnh asset của theme đã tải trên máy mà không lộ [ThemeFileStore]. */
interface ThemeAssetRepository {
    fun widgetBackgrounds(themeId: String, version: Int, kind: WidgetKind): Map<WidgetSize, File>
    fun iconFile(packId: String, version: Int, slot: IconSlot): File?
    fun iconBaseFile(packId: String, version: Int): File?
}
