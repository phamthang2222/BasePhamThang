package com.phamthang.launcher.repository

import com.phamthang.launcher.data.HiddenAppDao
import com.phamthang.launcher.data.HiddenAppEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Lưu các app đang ẩn trong Room, mỗi app là một dòng [HiddenAppEntity]. */
class HiddenAppsRepositoryImpl @Inject constructor(
    private val dao: HiddenAppDao,
) : HiddenAppsRepository {

    // Đọc lỗi thì coi như không ẩn app nào, để màn Home vẫn mở được.
    override val hiddenKeys: Flow<Set<String>> = dao.observeKeys()
        .map { it.toSet() }
        .catch { emit(emptySet()) }
        .distinctUntilChanged()

    override suspend fun hide(key: String): Result<Unit> = write { dao.insert(HiddenAppEntity(key)) }

    override suspend fun unhide(key: String): Result<Unit> = write { dao.delete(key) }

    /** Rời màn hình ngay sau khi bấm thì vẫn phải ghi xong, nên phần này không huỷ được. */
    private suspend fun write(action: suspend () -> Unit): Result<Unit> =
        withContext(NonCancellable + Dispatchers.IO) { runCatching { action() } }
}
