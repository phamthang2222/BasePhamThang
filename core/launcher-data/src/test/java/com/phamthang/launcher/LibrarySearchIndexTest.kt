package com.phamthang.launcher

import com.phamthang.launcher.domain.logic.LibrarySearchIndex
import com.phamthang.launcher.domain.logic.SearchRow
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class LibrarySearchIndexTest {

    private fun rows(vararg labels: String): List<String> =
        LibrarySearchIndex.build(labels.toList(), { it }, Locale.ENGLISH).map {
            when (it) {
                is SearchRow.Header -> "[${it.letter}]"
                is SearchRow.Item -> it.value
            }
        }

    @Test
    fun `nhóm theo chữ cái và sắp theo tên`() {
        assertEquals(
            listOf("[B]", "Books", "[C]", "Calculator", "Calendar", "Camera", "[D]", "Drive"),
            rows("Drive", "Camera", "Books", "Calendar", "Calculator"),
        )
    }

    @Test
    fun `không phân biệt hoa thường`() {
        assertEquals(listOf("[C]", "camera", "Chrome"), rows("Chrome", "camera"))
    }

    @Test
    fun `chữ có dấu tính theo chữ gốc`() {
        assertEquals("A", LibrarySearchIndex.letterOf("Ảnh"))
        assertEquals("D", LibrarySearchIndex.letterOf("Đồng hồ"))
        assertEquals("E", LibrarySearchIndex.letterOf("élan"))
        assertEquals(listOf("[D]", "Danh bạ", "Đồng hồ"), rows("Đồng hồ", "Danh bạ"))
    }

    @Test
    fun `số, ký hiệu và chữ không phải Latin vào nhóm # ở cuối`() {
        assertEquals(
            listOf("[Z]", "Zalo", "[#]", "1Password", "微信"),
            rows("微信", "Zalo", "1Password"),
        )
    }

    @Test
    fun `tên rỗng vào nhóm #`() {
        assertEquals("#", LibrarySearchIndex.letterOf("  "))
    }

    @Test
    fun `danh sách rỗng`() {
        assertEquals(emptyList<String>(), rows())
    }
}
