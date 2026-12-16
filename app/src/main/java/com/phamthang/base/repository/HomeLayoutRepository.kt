package com.phamthang.base.repository

import com.phamthang.base.model.HomeLayout

interface HomeLayoutRepository {
    /** Bố cục đã lưu; Success(null) nếu chưa lưu lần nào. */
    suspend fun load(): Result<HomeLayout?>

    suspend fun save(layout: HomeLayout): Result<Unit>
}
