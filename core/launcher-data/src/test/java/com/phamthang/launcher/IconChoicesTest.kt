package com.phamthang.launcher

import com.phamthang.launcher.domain.logic.IconChoices
import com.phamthang.launcher.domain.model.theme.IconSlot
import com.phamthang.launcher.domain.model.theme.IconPackItem
import com.phamthang.launcher.domain.model.theme.ThemeItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Danh sách icon để chọn cho một app: đủ icon của mọi theme, icon hợp với app đứng trước. */
class IconChoicesTest {

    private val cat = theme("cat", IconSlot.PHONE, IconSlot.MAIL, IconSlot.CLOCK)
    private val dog = theme("dog", IconSlot.MAIL, IconSlot.CLOCK, IconSlot.GMAIL)

    @Test
    fun matchingIconOfEveryTheme_comesFirst_thenAllOthersOnce() {
        val urls = IconChoices.of(listOf(cat, dog), IconSlot.CLOCK).map { it.url }
        assertEquals(listOf("cat/clock", "dog/clock", "cat/phone", "cat/mail", "dog/mail", "dog/gmail"), urls)
    }

    @Test
    fun gmail_usesMailIconOfThemesWithoutGmail() {
        val urls = IconChoices.of(listOf(cat, dog), IconSlot.GMAIL).map { it.url }
        assertEquals(listOf("cat/mail", "dog/gmail"), urls.take(2))
        assertEquals(6, urls.toSet().size)
    }

    @Test
    fun unknownApp_getsEveryIconInThemeOrder() {
        val choices = IconChoices.of(listOf(cat, dog), slot = null)
        assertEquals(listOf("cat", "cat", "cat", "dog", "dog", "dog"), choices.map { it.themeId })
    }

    @Test
    fun themesWithoutIcons_areSkipped() {
        assertTrue(IconChoices.of(listOf(cat.copy(iconPack = null)), IconSlot.CLOCK).isEmpty())
    }

    private fun theme(id: String, vararg slots: IconSlot) = ThemeItem(
        id = id,
        name = id,
        categoryId = "c",
        version = 1,
        thumbnail = "",
        wallpaper = null,
        iconPack = IconPackItem(id, id, "c", baseUrl = null, icons = slots.associateWith { "$id/${it.slotId}" }),
        widgetSet = null,
    )
}
