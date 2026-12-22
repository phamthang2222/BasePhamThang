package com.phamthang.launcher.model

/** Các loại widget launcher tự vẽ (kính mờ kiểu iOS). */
enum class WidgetKind(val id: String) {
    CLOCK("clock"),
    ANALOG_CLOCK("analog"),
    WEATHER("weather"),
    CALENDAR("calendar"),
    BATTERY("battery");

    companion object {
        /** Loại widget theo [id] đã lưu; null nếu là loại không còn hỗ trợ. */
        fun fromId(id: String): WidgetKind? = entries.firstOrNull { it.id == id }
    }
}

/** Cỡ widget: Nhỏ 2x2, Vừa rộng hết lưới x 2 hàng (giống iOS). */
enum class WidgetSize {
    SMALL,
    MEDIUM;

    /** Số cột widget chiếm trên lưới [grid]. */
    fun spanX(grid: GridSize): Int = if (this == SMALL) SMALL_SPAN else grid.columns

    /** Số hàng widget chiếm (cả hai cỡ đều 2 hàng). */
    fun spanY(): Int = SMALL_SPAN

    companion object {
        private const val SMALL_SPAN = 2

        /** Cỡ suy ra từ số cột đang chiếm: rộng hơn 2 cột là Vừa. */
        fun ofSpan(spanX: Int): WidgetSize = if (spanX > SMALL_SPAN) MEDIUM else SMALL

        /** Cỡ của widget đang nằm ở ô [item]. */
        fun of(item: GridItem): WidgetSize = ofSpan(item.spanX)
    }
}

/**
 * Một widget trên trang Home. Được lưu như một ô của lưới với key dạng "widget:<loại>:<id>",
 * nên dùng chung cơ chế đặt, kéo thả, Undo/Redo và lưu Room với icon app.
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
