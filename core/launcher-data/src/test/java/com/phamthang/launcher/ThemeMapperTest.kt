package com.phamthang.launcher

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.phamthang.launcher.data.remote.theme.ThemeCategoryDto
import com.phamthang.launcher.data.remote.theme.ThemeDto
import com.phamthang.launcher.data.remote.theme.ThemeIconsDto
import com.phamthang.launcher.data.remote.theme.ThemeWallpaperDto
import com.phamthang.launcher.data.remote.theme.ThemeWidgetsDto
import com.phamthang.launcher.data.remote.theme.WidgetColorsDto
import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.domain.model.home.WidgetSize
import com.phamthang.launcher.domain.model.theme.IconSlot
import com.phamthang.launcher.domain.model.theme.ThemeCatalog
import com.phamthang.launcher.domain.model.theme.ThemeCategory
import com.phamthang.launcher.data.mapper.ThemeMapper
import com.phamthang.launcher.domain.model.theme.WidgetBackgroundKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeMapperTest {

    private val wallpaper = ThemeWallpaperDto("http://s/w.webp", "http://s/wt.webp")
    private val colors = WidgetColorsDto("#214937", "#4B8739", "#E97734", "#FFFFFF", "#B8FFFAE9")

    private fun theme(id: String? = "kitty") =
        ThemeDto(id = id, name = "Kitty", thumbnail = "http://s/t.webp", wallpaper = wallpaper)

    private fun map(vararg themes: ThemeDto?): ThemeCatalog =
        ThemeMapper.toCatalog(listOf(ThemeCategoryDto("cute", "Cute", themes.toList())))

    @Test
    fun fullTheme_mapsEveryPart() {
        val json = """
            [{"id":"outdoor_whimsy","name":"Outdoor Whimsy","themes":[{
              "id":"sleepy_kitty","name":"Sleepy Kitty","version":3,
              "thumbnail":"http://s/thumbnail.webp",
              "wallpaper":{"url":"http://s/wallpaper.webp","thumbnail":"http://s/wallpaper_thumb.webp"},
              "icons":{"base":"http://s/base.webp","items":{"chrome":"http://s/chrome.webp"}},
              "widgets":{
                "colors":{"primary":"#214937","secondary":"#4B8739","accent":"#E97734","onAccent":"#FFFFFF","surface":"#B8FFFAE9"},
                "backgrounds":{
                  "battery":{"2x2":"http://s/b2.webp","2x4":"http://s/b24.webp","4x4":"http://s/b4.webp"},
                  "date_time":{"2x2":"http://s/d2.webp"},
                  "analog_clock":{"2x2":"http://s/a2.webp"},
                  "calendar":{"2x2":"http://s/c2.webp"},
                  "app":{"2x4":"http://s/app24.webp"}}}}]}]
        """.trimIndent()
        val type = object : TypeToken<List<ThemeCategoryDto?>>() {}.type
        val catalog = ThemeMapper.toCatalog(Gson().fromJson(json, type))

        assertEquals(listOf(ThemeCategory("outdoor_whimsy", "Outdoor Whimsy")), catalog.categories)
        val theme = catalog.themes.single()
        assertEquals("outdoor_whimsy", theme.categoryId)
        assertEquals(3, theme.version)
        assertEquals("http://s/wallpaper.webp", theme.wallpaper?.url)
        assertEquals("http://s/base.webp", theme.iconPack?.baseUrl)
        assertEquals(mapOf(IconSlot.CHROME to "http://s/chrome.webp"), theme.iconPack?.icons)
        assertEquals(
            mapOf(
                WidgetBackgroundKey(WidgetKind.BATTERY, WidgetSize.SMALL) to "http://s/b2.webp",
                WidgetBackgroundKey(WidgetKind.BATTERY, WidgetSize.MEDIUM) to "http://s/b24.webp",
                WidgetBackgroundKey(WidgetKind.BATTERY, WidgetSize.LARGE) to "http://s/b4.webp",
                WidgetBackgroundKey(WidgetKind.CLOCK, WidgetSize.SMALL) to "http://s/d2.webp",
                WidgetBackgroundKey(WidgetKind.ANALOG_CLOCK, WidgetSize.SMALL) to "http://s/a2.webp",
                WidgetBackgroundKey(WidgetKind.CALENDAR, WidgetSize.SMALL) to "http://s/c2.webp",
                WidgetBackgroundKey(WidgetKind.APP_SUGGESTIONS, WidgetSize.MEDIUM) to "http://s/app24.webp",
            ),
            theme.widgetSet?.backgrounds,
        )
        assertEquals(0xFF214937.toInt(), theme.widgetSet?.colors?.primary)
        assertEquals(0xB8FFFAE9.toInt(), theme.widgetSet?.colors?.surface)
    }

    @Test
    fun missingVersion_defaultsToOne() {
        assertEquals(1, Gson().fromJson("""{"id":"a"}""", ThemeDto::class.java).version)
    }

    @Test
    fun themeWithOnlyWallpaper_isKept_otherPartsAreNull() {
        val theme = map(theme().copy(thumbnail = null)).themes.single()
        assertEquals("http://s/wt.webp", theme.thumbnail)
        assertNotNull(theme.wallpaper)
        assertNull(theme.iconPack)
        assertNull(theme.widgetSet)
    }

    @Test
    fun invalidThemes_areDropped_validOnesStay() {
        val catalog = map(null, theme(id = " "), theme().copy(id = "empty", wallpaper = null), theme("ok"))
        assertEquals(listOf("ok"), catalog.themes.map { it.id })
    }

    @Test
    fun invalidCategories_areDropped_andDuplicateThemeKeepsFirst() {
        val catalog = ThemeMapper.toCatalog(
            listOf(
                null,
                ThemeCategoryDto("a", "A", listOf(theme())),
                ThemeCategoryDto("b", "B", listOf(theme())),
                ThemeCategoryDto("c", "C", null),
                ThemeCategoryDto(null, "D", listOf(theme("d"))),
            ),
        )
        assertEquals(listOf("a"), catalog.categories.map { it.id })
        assertEquals("a", catalog.themes.single().categoryId)
    }

    @Test
    fun unknownKeysAndBadLinks_areSkipped() {
        val dto = theme().copy(
            icons = ThemeIconsDto(
                base = "",
                items = mapOf("phone" to "http://s/p.webp", "unknown" to "http://s/u.webp", "mail" to null, "music" to "{BASE_URL}/m.webp"),
            ),
            widgets = ThemeWidgetsDto(
                colors = colors,
                backgrounds = mapOf(
                    "battery" to mapOf("2x2" to "http://s/b.webp", "9x9" to "http://s/x.webp"),
                    "app" to mapOf("4x4" to "http://s/app.webp"),
                    "weather" to mapOf("2x2" to "http://s/w.webp"),
                    "calendar" to null,
                ),
            ),
        )
        val theme = map(dto).themes.single()
        assertNull(theme.iconPack?.baseUrl)
        assertEquals(setOf(IconSlot.PHONE), theme.iconPack?.icons?.keys)
        assertEquals(
            setOf(WidgetBackgroundKey(WidgetKind.BATTERY, WidgetSize.SMALL)),
            theme.widgetSet?.backgrounds?.keys,
        )
    }

    @Test
    fun missingColors_fallBack_butPrimaryAndSurfaceAreRequired() {
        val backgrounds = mapOf("battery" to mapOf("2x2" to "http://s/b.webp"))
        fun setWith(dto: WidgetColorsDto) =
            map(theme().copy(widgets = ThemeWidgetsDto(dto, backgrounds))).themes.single().widgetSet

        val partial = setWith(WidgetColorsDto(primary = "#000001", secondary = "red", surface = "#000002"))?.colors
        assertEquals(0xFF000001.toInt(), partial?.secondary)
        assertEquals(0xFF000001.toInt(), partial?.accent)
        assertEquals(0xFF000002.toInt(), partial?.onAccent)
        assertNull(setWith(colors.copy(primary = null)))
        assertNull(setWith(colors.copy(surface = "#12345")))
    }

    @Test
    fun repeatedSlashes_areCollapsed_exceptSchemeAndQuery() {
        val dto = theme().copy(thumbnail = " http://s//themes///t.webp?u=a//b ")
        assertEquals("http://s/themes/t.webp?u=a//b", map(dto).themes.single().thumbnail)
        assertTrue(map(theme().copy(wallpaper = ThemeWallpaperDto("ftp://s/w.webp"))).themes.isEmpty())
    }
}
