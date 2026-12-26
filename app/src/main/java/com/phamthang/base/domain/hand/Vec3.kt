package com.phamthang.base.domain.hand

import kotlin.math.sqrt

data class Vec3(val x: Float, val y: Float, val z: Float) {

    operator fun plus(other: Vec3) = Vec3(x + other.x, y + other.y, z + other.z)
    operator fun minus(other: Vec3) = Vec3(x - other.x, y - other.y, z - other.z)
    operator fun times(factor: Float) = Vec3(x * factor, y * factor, z * factor)
    operator fun unaryMinus() = Vec3(-x, -y, -z)

    infix fun dot(other: Vec3): Float = x * other.x + y * other.y + z * other.z

    infix fun cross(other: Vec3) = Vec3(
        y * other.z - z * other.y,
        z * other.x - x * other.z,
        x * other.y - y * other.x
    )

    val length: Float get() = sqrt(this dot this)

    /** Null when the vector is too short to have a direction. */
    fun normalizedOrNull(): Vec3? = length.takeIf { it > MIN_LENGTH }?.let { this * (1f / it) }

    private companion object {
        const val MIN_LENGTH = 1e-6f
    }
}
