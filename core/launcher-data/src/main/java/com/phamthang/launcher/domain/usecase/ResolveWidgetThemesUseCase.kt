package com.phamthang.launcher.domain.usecase

import com.phamthang.launcher.common.IoDispatcher
import com.phamthang.launcher.domain.model.home.HomeWidget
import com.phamthang.launcher.domain.model.home.WidgetSize
import com.phamthang.launcher.domain.repository.LauncherThemeRepository
import com.phamthang.launcher.domain.model.theme.WidgetThemeRef
import com.phamthang.launcher.domain.repository.ThemeAssetRepository
import com.phamthang.launcher.domain.model.theme.WidgetColors
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.io.File
import javax.inject.Inject

/** Theme đã gắn sẵn ảnh nền tải trên máy cho một widget (không phụ thuộc tầng UI). */
data class ResolvedWidgetTheme(
    val colors: WidgetColors,
    val backgrounds: Map<WidgetSize, File>,
)

/** Ghép theme của từng widget với ảnh nền đã tải; widget mất ảnh sẽ bị bỏ qua để dùng giao diện gốc. */
class ResolveWidgetThemesUseCase @Inject constructor(
    private val themeRepository: LauncherThemeRepository,
    private val themeAssets: ThemeAssetRepository,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    operator fun invoke(): Flow<Map<String, ResolvedWidgetTheme>> =
        themeRepository.state
            .map { it.widgetThemes }
            .distinctUntilChanged()
            .map(::resolve)
            .flowOn(ioDispatcher)

    private fun resolve(themes: Map<String, WidgetThemeRef>): Map<String, ResolvedWidgetTheme> =
        buildMap {
            themes.forEach { (key, ref) ->
                val kind = HomeWidget.parse(key)?.kind ?: return@forEach
                val backgrounds = themeAssets.widgetBackgrounds(ref.themeId, ref.version, kind)
                if (backgrounds.isNotEmpty()) put(key, ResolvedWidgetTheme(ref.colors, backgrounds))
            }
        }
}
