package com.phamthang.launcher.common

import kotlinx.coroutines.CancellationException

/**
 * Runs [block] and wraps failures in [Result.failure], while always rethrowing
 * [CancellationException] so structured concurrency cancellation is preserved.
 */
suspend inline fun <T> suspendRunCatching(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Result.failure(e)
}
