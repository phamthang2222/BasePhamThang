package com.phamthang.base.render.effect

import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** A colour of light. Values are linear and may exceed 1, which makes the glow around it stronger. */
data class LightColor(val red: Float, val green: Float, val blue: Float) {

    fun mix(other: LightColor, amount: Float) = LightColor(
        red + (other.red - red) * amount,
        green + (other.green - green) * amount,
        blue + (other.blue - blue) * amount
    )
}

/** One joint of a glowing line. */
class LinePoint(
    val x: Float,
    val y: Float,
    val halfWidth: Float,
    val color: LightColor,
    val brightness: Float,
    val heat: Float = 0f
)

/**
 * Collects the glowing shapes of one frame. Every shape is a four-cornered patch of light that is
 * brightest in the middle. All of them are drawn together, so thousands cost little.
 *
 * Coordinates are those of the scene: x to the right and y up, with 0 in the middle of the view.
 * `heat` adds a white core to a shape.
 */
class LightBatch(val capacity: Int = MAX_SHAPES) {

    /** Four vertices per shape, each with a position (3), a place in the shape (2) and a colour (4). */
    val vertices = FloatArray(capacity * FLOATS_PER_SHAPE)

    var shapeCount = 0
        private set

    private var next = 0

    fun clear() {
        shapeCount = 0
        next = 0
    }

    /** A round, soft spot of light. */
    fun spot(x: Float, y: Float, radius: Float, color: LightColor, brightness: Float, heat: Float = 0f) =
        streak(x, y, radius, radius, 0f, color, brightness, heat)

    /** A spot stretched along [angle], given in radians. */
    fun streak(
        x: Float,
        y: Float,
        halfLength: Float,
        halfWidth: Float,
        angle: Float,
        color: LightColor,
        brightness: Float,
        heat: Float = 0f
    ) {
        if (brightness <= 0f || !startShape()) return
        val alongX = cos(angle) * halfLength
        val alongY = sin(angle) * halfLength
        val acrossX = -sin(angle) * halfWidth
        val acrossY = cos(angle) * halfWidth
        vertex(x - alongX - acrossX, y - alongY - acrossY, -1f, -1f, color, brightness, heat)
        vertex(x + alongX - acrossX, y + alongY - acrossY, 1f, -1f, color, brightness, heat)
        vertex(x - alongX + acrossX, y - alongY + acrossY, -1f, 1f, color, brightness, heat)
        vertex(x + alongX + acrossX, y + alongY + acrossY, 1f, 1f, color, brightness, heat)
    }

    /** A glowing line through [points]. A closed line also joins the last point to the first. */
    fun line(points: List<LinePoint>, isClosed: Boolean = false) {
        if (points.size < 2) return
        val segments = if (isClosed) points.size else points.size - 1
        for (index in 0 until segments) {
            val from = points[index]
            val to = points[(index + 1) % points.size]
            if (from.brightness <= 0f && to.brightness <= 0f) continue
            if (!startShape()) return
            edge(points, index, isClosed)
            edge(points, (index + 1) % points.size, isClosed)
        }
    }

    /** Both sides of the line at one point, at a right angle to the direction of travel there. */
    private fun edge(points: List<LinePoint>, index: Int, isClosed: Boolean) {
        val last = points.lastIndex
        val before = points[if (index > 0) index - 1 else if (isClosed) last else 0]
        val after = points[if (index < last) index + 1 else if (isClosed) 0 else last]
        val point = points[index]
        val length = hypot(after.x - before.x, after.y - before.y).coerceAtLeast(MIN_LENGTH)
        val acrossX = -(after.y - before.y) / length * point.halfWidth
        val acrossY = (after.x - before.x) / length * point.halfWidth
        vertex(point.x - acrossX, point.y - acrossY, 0f, -1f, point.color, point.brightness, point.heat)
        vertex(point.x + acrossX, point.y + acrossY, 0f, 1f, point.color, point.brightness, point.heat)
    }

    private fun startShape(): Boolean {
        if (shapeCount == capacity) return false
        shapeCount++
        return true
    }

    private fun vertex(
        x: Float, y: Float, u: Float, v: Float, color: LightColor, brightness: Float, heat: Float
    ) {
        vertices[next++] = x
        vertices[next++] = y
        vertices[next++] = 0f
        vertices[next++] = u
        vertices[next++] = v
        vertices[next++] = color.red * brightness
        vertices[next++] = color.green * brightness
        vertices[next++] = color.blue * brightness
        vertices[next++] = heat * brightness
    }

    companion object {
        /** Enough for two hands that release lightning at once. */
        const val MAX_SHAPES = 5_500
        const val FLOATS_PER_VERTEX = 9
        const val VERTICES_PER_SHAPE = 4
        const val FLOATS_PER_SHAPE = FLOATS_PER_VERTEX * VERTICES_PER_SHAPE
        private const val MIN_LENGTH = 1e-6f
    }
}
