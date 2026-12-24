package com.phamthang.launcher

import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.domain.model.theme.AppliedThemeState
import com.phamthang.launcher.domain.repository.LauncherThemeRepository
import com.phamthang.launcher.domain.model.theme.NewWidgetThemes
import com.phamthang.launcher.domain.model.theme.WidgetThemeRef
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Bản giả giữ theme đang áp dụng trong bộ nhớ, dùng chung cho các test. */
class FakeThemeRepository : LauncherThemeRepository {
    override val state = MutableStateFlow(AppliedThemeState())

    override suspend fun applyIconPack(packId: String, version: Int) = runCatching {
        state.update { it.copy(activeIconPackId = packId, activeIconPackVersion = version) }
    }

    override suspend fun resetIconPack() = runCatching { state.update { it.copy(activeIconPackId = null) } }

    override suspend fun setActiveWallpaperId(wallpaperId: String) = Result.success(Unit)

    override suspend fun setActiveThemeId(themeId: String) = Result.success(Unit)

    override suspend fun setWidgetTheme(widgetKeys: Set<String>, kinds: Set<WidgetKind>, theme: WidgetThemeRef?) =
        runCatching {
            state.update { current ->
                val others = current.widgetThemes - widgetKeys
                current.copy(
                    widgetThemes = if (theme == null) others else others + widgetKeys.associateWith { theme },
                    newWidgetThemes = NewWidgetThemes(fallback = theme),
                )
            }
        }

    override suspend fun setNewWidgetTheme(theme: WidgetThemeRef?) =
        runCatching { state.update { it.copy(newWidgetThemes = NewWidgetThemes(fallback = theme)) } }

    override suspend fun assignThemeToNewWidget(widgetKey: String) = runCatching {
        state.update { current ->
            val theme = current.newWidgetThemes.themeFor(widgetKey) ?: return@update current
            current.copy(widgetThemes = current.widgetThemes + (widgetKey to theme))
        }
    }
}
