package com.phamthang.launcher.domain.model.home

/** Các loại widget launcher tự vẽ (kính mờ kiểu iOS). */
enum class WidgetKind(val id: String) {
    CLOCK("clock"),
    ANALOG_CLOCK("analog"),
    WEATHER("weather"),
    CALENDAR("calendar"),
    BATTERY("battery"),
    PHOTO("photo"),
    APP_SUGGESTIONS("app_suggestions");

    /** Các cỡ widget được hỗ trợ cho loại widget này. */
    val supportedSizes: List<WidgetSize>
        get() = when (this) {
            APP_SUGGESTIONS -> listOf(WidgetSize.SMALL, WidgetSize.MEDIUM)
            else -> listOf(WidgetSize.SMALL, WidgetSize.MEDIUM, WidgetSize.LARGE)
        }

    companion object {
        /** Loại widget theo [id] đã lưu; null nếu là loại không còn hỗ trợ. */
        fun fromId(id: String): WidgetKind? = entries.firstOrNull { it.id == id }
    }
}

/** Cỡ widget: Nhỏ 2x2, Vừa rộng hết lưới x 2 hàng, Lớn rộng hết lưới x 4 hàng. */
enum class WidgetSize {
    SMALL,
    MEDIUM,
    LARGE;

    /** Số cột widget chiếm trên lưới [grid]. */
    fun spanX(grid: GridSize): Int = if (this == SMALL) SMALL_SPAN else grid.columns

    /** Số hàng widget chiếm: Nhỏ và Vừa là 2 hàng, Lớn là 4 hàng. */
    fun spanY(): Int = if (this == LARGE) LARGE_SPAN else SMALL_SPAN

    companion object {
        private const val SMALL_SPAN = 2
        private const val LARGE_SPAN = 4

        /** Cỡ suy ra từ số cột và số hàng đang chiếm. */
        fun ofSpan(spanX: Int, spanY: Int = SMALL_SPAN): WidgetSize = when {
            spanY > SMALL_SPAN -> LARGE
            spanX > SMALL_SPAN -> MEDIUM
            else -> SMALL
        }

        /** Cỡ của widget đang nằm ở ô [item]. */
        fun of(item: GridItem): WidgetSize = ofSpan(item.spanX, item.spanY)
    }
}

/**
 * Một widget trên trang Home. Được lưu như một ô của lưới với key dạng "widget:<loại>:<id>",
 * nên dùng chung cơ chế đặt, kéo thả và lưu Room với icon app.
 * Key app là "package/activity" và package không chứa dấu ":", nên không thể trùng.
 */
data class HomeWidget(val key: String, val kind: WidgetKind) {

    companion object {
        private const val PREFIX = "widget:"

        /** Phân biệt key của widget với key của app. */
        fun isWidgetKey(key: String): Boolean = key.startsWith(PREFIX)

        /** Tạo key cho widget mới; [id] là chuỗi ngẫu nhiên để đặt được nhiều widget cùng loại. */
        fun createKey(kind: WidgetKind, id: String): String = "$PREFIX${kind.id}:$id"

        /** Đọc lại widget từ key đã lưu; null nếu là key của app hoặc loại lạ. */
        fun parse(key: String): HomeWidget? {
            if (!isWidgetKey(key)) return null
            val kindId = key.removePrefix(PREFIX).substringBefore(':')
            return WidgetKind.fromId(kindId)?.let { HomeWidget(key, it) }
        }
    }
}
