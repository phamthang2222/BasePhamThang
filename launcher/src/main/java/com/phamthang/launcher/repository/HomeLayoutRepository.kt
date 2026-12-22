package com.phamthang.launcher.repository

import com.phamthang.launcher.model.HomeLayout

/** Lưu và đọc bố cục màn Home (vị trí app, widget, Dock). */
interface HomeLayoutRepository {
    /** Bố cục đã lưu; Success(null) nếu chưa lưu lần nào. */
    suspend fun load(): Result<HomeLayout?>

    /** Ghi đè toàn bộ bố cục đã lưu. */
    suspend fun save(layout: HomeLayout): Result<Unit>
}
