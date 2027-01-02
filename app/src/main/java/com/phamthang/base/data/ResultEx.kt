package com.phamthang.base.data

import kotlin.coroutines.cancellation.CancellationException

/** Like runCatching, but lets a cancelled coroutine stop. */
internal inline fun <T> resultOf(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Result.failure(e)
}
