package com.phamthang.launcher.data.repository

import com.phamthang.launcher.data.local.db.HiddenAppDao
import com.phamthang.launcher.data.local.db.HiddenAppEntity
import com.phamthang.launcher.common.suspendRunCatching
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import com.phamthang.launcher.domain.repository.HiddenAppsRepository

/** Lưu các app đang ẩn trong Room, mỗi app là một dòng [HiddenAppEntity]. */
internal class HiddenAppsRepositoryImpl @Inject constructor(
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
        withContext(NonCancellable + Dispatchers.IO) { suspendRunCatching { action() } }
}
