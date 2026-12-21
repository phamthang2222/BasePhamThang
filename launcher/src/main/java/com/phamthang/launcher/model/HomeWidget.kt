package com.phamthang.launcher.model

/** Các loại widget launcher tự vẽ (kính mờ kiểu iOS). */
enum class WidgetKind(val id: String) {
    CLOCK("clock"),
    ANALOG_CLOCK("analog"),
    WEATHER("weather"),
    CALENDAR("calendar"),
    BATTERY("battery");

    companion object {
        fun fromId(id: String): WidgetKind? = entries.firstOrNull { it.id == id }
    }
}

/** Cỡ widget: Nhỏ 2x2, Vừa rộng hết lưới x 2 hàng (giống iOS). */
enum class WidgetSize {
    SMALL,
    MEDIUM;

    fun spanX(grid: GridSize): Int = if (this == SMALL) SMALL_SPAN else grid.columns

    fun spanY(): Int = SMALL_SPAN

    companion object {
        private const val SMALL_SPAN = 2

        /** Cỡ suy ra từ số ô đang chiếm: rộng hơn 2 ô là Vừa. */
        fun of(item: GridItem): WidgetSize = if (item.spanX > SMALL_SPAN) MEDIUM else SMALL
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

        fun isWidgetKey(key: String): Boolean = key.startsWith(PREFIX)

        fun createKey(kind: WidgetKind, id: String): String = "$PREFIX${kind.id}:$id"

        fun parse(key: String): HomeWidget? {
            if (!isWidgetKey(key)) return null
            val kindId = key.removePrefix(PREFIX).substringBefore(':')
            return WidgetKind.fromId(kindId)?.let { HomeWidget(key, it) }
        }
    }
}
