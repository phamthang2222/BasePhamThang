package com.phamthang.launcher.repository

import com.phamthang.launcher.model.GridSize
import com.phamthang.launcher.model.LauncherSettings
import com.phamthang.launcher.model.PageTransition

interface LauncherSettingsRepository {
    suspend fun load(): Result<LauncherSettings>

    suspend fun setGrid(grid: GridSize): Result<Unit>

    suspend fun setTransition(transition: PageTransition): Result<Unit>
}
