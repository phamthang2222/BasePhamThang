package com.phamthang.launcher.common

import java.util.UUID
import javax.inject.Inject

/** Generates unique string identifiers; injectable for deterministic unit tests. */
interface IdGenerator {
    fun newId(): String
}

class UuidIdGenerator @Inject constructor() : IdGenerator {
    override fun newId(): String = UUID.randomUUID().toString()
}
