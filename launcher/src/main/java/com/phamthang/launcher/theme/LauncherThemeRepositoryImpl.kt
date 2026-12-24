package com.phamthang.launcher.theme

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.phamthang.launcher.data.theme.WidgetThemeJson
import com.phamthang.launcher.model.HomeWidget
import com.phamthang.launcher.model.WidgetKind
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * SharedPreferences-backed repository (`launcher_theme`) tracking the active theme,
 * icon pack, and wallpaper along with a monotonic revision counter.
 */
@Singleton
class LauncherThemeRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : LauncherThemeRepository {

    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val writeMutex = Mutex()
    private val _state = MutableStateFlow(readPersisted())
    override val state: StateFlow<AppliedThemeState> = _state.asStateFlow()

    override suspend fun applyIconPack(packId: String, version: Int): Result<Unit> = mutate { current ->
        // Đổi sang bộ icon của theme khác thì theme cũ không còn được coi là đang dùng.
        val keepTheme = current.activeThemeId?.let(BundledTheme::iconPackIdOf) == packId
        current.copy(
            activeThemeId = if (keepTheme) current.activeThemeId else null,
            activeIconPackId = packId,
            activeIconPackVersion = version,
            revision = current.revision + 1L,
        )
    }

    override suspend fun resetIconPack(): Result<Unit> = mutate { current ->
        current.copy(
            activeThemeId = null,
            activeIconPackId = null,
            revision = current.revision + 1L,
        )
    }

    override suspend fun setActiveWallpaperId(wallpaperId: String): Result<Unit> = mutate { current ->
        // Hình nền của theme luôn mang id của chính theme đó.
        val keepTheme = current.activeThemeId == wallpaperId
        current.copy(
            activeThemeId = if (keepTheme) current.activeThemeId else null,
            activeWallpaperId = wallpaperId,
            revision = current.revision + 1L,
        )
    }

    override suspend fun setActiveThemeId(themeId: String): Result<Unit> = mutate { current ->
        current.copy(
            activeThemeId = themeId,
            revision = current.revision + 1L,
        )
    }

    override suspend fun setWidgetTheme(
        widgetKeys: Set<String>,
        kinds: Set<WidgetKind>,
        theme: WidgetThemeRef?,
    ): Result<Unit> = mutate { current ->
        val byKind = current.newWidgetThemes.byKind
        current.copy(
            widgetThemes = if (theme == null) {
                current.widgetThemes - widgetKeys
            } else {
                current.widgetThemes + widgetKeys.associateWith { theme }
            },
            newWidgetThemes = NewWidgetThemes(
                byKind = if (theme == null) byKind - kinds else byKind + kinds.associateWith { theme },
                fallback = theme,
            ),
            revision = current.revision + 1L,
        )
    }

    override suspend fun setNewWidgetTheme(theme: WidgetThemeRef?): Result<Unit> = mutate { current ->
        current.copy(newWidgetThemes = NewWidgetThemes(fallback = theme), revision = current.revision + 1L)
    }

    override suspend fun assignThemeToNewWidget(widgetKey: String): Result<Unit> {
        if (_state.value.newWidgetThemes.themeFor(widgetKey) == null) return Result.success(Unit)
        return mutate { current ->
            val theme = current.newWidgetThemes.themeFor(widgetKey) ?: return@mutate current
            current.copy(
                widgetThemes = current.widgetThemes + (widgetKey to theme),
                revision = current.revision + 1L,
            )
        }
    }

    private suspend fun mutate(
        transform: (AppliedThemeState) -> AppliedThemeState,
    ): Result<Unit> = withContext(NonCancellable + Dispatchers.IO) {
        runCatching {
            writeMutex.withLock {
                val next = transform(_state.value)
                prefs.edit(commit = true) {
                    putNullableString(KEY_ACTIVE_THEME_ID, next.activeThemeId)
                    putNullableString(KEY_ACTIVE_ICON_PACK_ID, next.activeIconPackId)
                    putNullableString(KEY_ACTIVE_WALLPAPER_ID, next.activeWallpaperId)
                    putInt(KEY_ACTIVE_ICON_PACK_VERSION, next.activeIconPackVersion)
                    putString(KEY_WIDGET_THEMES, WidgetThemeJson.encode(next.widgetThemes))
                    putString(KEY_NEW_WIDGET_THEMES, encodeNewWidgetThemes(next.newWidgetThemes))
                    putLong(KEY_REVISION, next.revision)
                }
                _state.value = next
            }
        }
    }

    private fun readPersisted(): AppliedThemeState = runCatching {
        AppliedThemeState(
            activeThemeId = prefs.getString(KEY_ACTIVE_THEME_ID, null),
            activeIconPackId = prefs.getString(KEY_ACTIVE_ICON_PACK_ID, null),
            activeWallpaperId = prefs.getString(KEY_ACTIVE_WALLPAPER_ID, null),
            activeIconPackVersion = prefs.getInt(KEY_ACTIVE_ICON_PACK_VERSION, 0),
            widgetThemes = WidgetThemeJson.decode(prefs.getString(KEY_WIDGET_THEMES, null)),
            newWidgetThemes = readNewWidgetThemes(),
            revision = prefs.getLong(KEY_REVISION, 0L),
        )
    }.getOrDefault(AppliedThemeState())

    private fun encodeNewWidgetThemes(themes: NewWidgetThemes): String = WidgetThemeJson.encode(
        themes.byKind.mapKeys { it.key.id } + listOfNotNull(themes.fallback?.let { FALLBACK_KIND to it }),
    )

    /** Bản cài cũ chưa lưu mục này: suy ra từ theme của các widget đang có trên Home. */
    private fun readNewWidgetThemes(): NewWidgetThemes {
        if (!prefs.contains(KEY_NEW_WIDGET_THEMES)) {
            val onHome = WidgetThemeJson.decode(prefs.getString(KEY_WIDGET_THEMES, null))
            return NewWidgetThemes(byKind = onHome.mapKeysNotNull { HomeWidget.parse(it)?.kind })
        }
        val saved = WidgetThemeJson.decode(prefs.getString(KEY_NEW_WIDGET_THEMES, null))
        return NewWidgetThemes(byKind = saved.mapKeysNotNull(WidgetKind::fromId), fallback = saved[FALLBACK_KIND])
    }

    private fun Map<String, WidgetThemeRef>.mapKeysNotNull(kindOf: (String) -> WidgetKind?) =
        mapNotNull { (key, theme) -> kindOf(key)?.let { it to theme } }.toMap()

    private fun SharedPreferences.Editor.putNullableString(key: String, value: String?) {
        if (value == null) remove(key) else putString(key, value)
    }

    private companion object {
        const val PREFS_NAME = "launcher_theme"
        const val KEY_ACTIVE_THEME_ID = "active_theme_id"
        const val KEY_ACTIVE_ICON_PACK_ID = "active_icon_pack_id"
        const val KEY_ACTIVE_WALLPAPER_ID = "active_wallpaper_id"
        const val KEY_ACTIVE_ICON_PACK_VERSION = "active_icon_pack_version"
        const val KEY_WIDGET_THEMES = "widget_themes"
        const val KEY_NEW_WIDGET_THEMES = "new_widget_themes"
        const val FALLBACK_KIND = "*"
        const val KEY_REVISION = "revision"
    }
}
