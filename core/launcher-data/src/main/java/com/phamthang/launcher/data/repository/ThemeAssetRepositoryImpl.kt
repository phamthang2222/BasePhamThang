package com.phamthang.launcher.data.repository

import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.domain.model.home.WidgetSize
import com.phamthang.launcher.domain.model.theme.IconSlot
import java.io.File
import javax.inject.Inject
import com.phamthang.launcher.data.local.file.ThemeFileStore
import com.phamthang.launcher.domain.repository.ThemeAssetRepository

internal class ThemeAssetRepositoryImpl @Inject constructor(
    private val themeFiles: ThemeFileStore,
) : ThemeAssetRepository {

    override fun widgetBackgrounds(themeId: String, version: Int, kind: WidgetKind): Map<WidgetSize, File> =
        themeFiles.widgetBackgrounds(themeId, version, kind)

    override fun iconFile(packId: String, version: Int, slot: IconSlot): File? =
        themeFiles.iconFile(packId, version, slot)

    override fun iconBaseFile(packId: String, version: Int): File? =
        themeFiles.iconBaseFile(packId, version)
}
