package com.phamthang.launcher.domain.logic

import java.text.Collator
import java.text.Normalizer
import java.util.Locale

/** Một dòng trong danh sách tìm kiếm A–Z của Thư viện. */
sealed interface SearchRow<out T> {
    /** Tiêu đề nhóm chữ cái ("A".."Z", "#" cho tên bắt đầu bằng số/ký hiệu/chữ không phải Latin). */
    data class Header(val letter: String) : SearchRow<Nothing>

    data class Item<T>(val value: T) : SearchRow<T>
}

/**
 * Dựng danh sách A–Z kiểu iOS (Figma "App Library / Search"): sắp theo tên, chèn tiêu đề chữ cái
 * trước mỗi nhóm. Chữ có dấu tính theo chữ gốc (Ấ → A, Đ → D). Nhóm "#" luôn ở cuối.
 * Viết thuần Kotlin, không phụ thuộc Android để unit test được.
 */
object LibrarySearchIndex {

    const val OTHER = "#"

    fun <T> build(
        items: List<T>,
        labelOf: (T) -> String,
        locale: Locale = Locale.getDefault(),
    ): List<SearchRow<T>> {
        val collator = Collator.getInstance(locale).apply { strength = Collator.PRIMARY }
        val sorted = items
            .map { it to letterOf(labelOf(it)) }
            .sortedWith(
                compareBy<Pair<T, String>> { it.second == OTHER }
                    .thenBy { it.second }
                    .thenComparator { a, b -> collator.compare(labelOf(a.first), labelOf(b.first)) },
            )
        val rows = ArrayList<SearchRow<T>>(sorted.size + LETTER_COUNT)
        var current: String? = null
        for ((item, letter) in sorted) {
            if (letter != current) {
                rows += SearchRow.Header(letter)
                current = letter
            }
            rows += SearchRow.Item(item)
        }
        return rows
    }

    /** Chữ cái đầu (A–Z) của [label] sau khi bỏ dấu; không phải chữ Latin thì trả về [OTHER]. */
    fun letterOf(label: String): String {
        val first = label.trim().firstOrNull() ?: return OTHER
        val base = when (first) {
            'đ', 'Đ' -> 'D'
            else -> Normalizer.normalize(first.toString(), Normalizer.Form.NFD)
                .firstOrNull()
                ?.uppercaseChar()
                ?: return OTHER
        }
        return if (base in 'A'..'Z') base.toString() else OTHER
    }

    private const val LETTER_COUNT = 27
}
