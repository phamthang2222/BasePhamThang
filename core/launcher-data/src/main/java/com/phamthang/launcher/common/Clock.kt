package com.phamthang.launcher.common

import javax.inject.Inject

/** Provides current wall-clock time in milliseconds; injectable for deterministic unit tests. */
interface Clock {
    fun nowMillis(): Long
}

class SystemClock @Inject constructor() : Clock {
    override fun nowMillis(): Long = System.currentTimeMillis()
}
