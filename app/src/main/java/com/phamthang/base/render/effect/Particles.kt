package com.phamthang.base.render.effect

import kotlin.math.exp

/** Small lights that fly on their own until they burn out. When full, the oldest are replaced. */
class Particles(private val capacity: Int) {

    private class Particle {
        var x = 0f
        var y = 0f
        var speedX = 0f
        var speedY = 0f
        var radius = 0f
        var color = LightColor(0f, 0f, 0f)
        var endColor = color
        var age = 0f
        var lifetime = 0f
    }

    private val particles = List(capacity) { Particle() }
    private var next = 0

    val aliveCount: Int get() = particles.count { it.age < it.lifetime }

    /** The light turns from [color] to [endColor] as it burns out. */
    fun add(
        x: Float,
        y: Float,
        speedX: Float,
        speedY: Float,
        radius: Float,
        color: LightColor,
        lifetime: Float,
        endColor: LightColor = color
    ) {
        val particle = particles[next]
        next = (next + 1) % capacity
        particle.x = x
        particle.y = y
        particle.speedX = speedX
        particle.speedY = speedY
        particle.radius = radius
        particle.color = color
        particle.endColor = endColor
        particle.age = 0f
        particle.lifetime = lifetime
    }

    /**
     * @param drag how fast the lights slow down: 0 keeps them flying
     * @param fall how fast they pick up speed downwards
     */
    fun update(step: Float, drag: Float = 0f, fall: Float = 0f) {
        val kept = exp(-drag * step)
        for (particle in particles) {
            if (particle.age >= particle.lifetime) continue
            particle.age += step
            particle.speedX *= kept
            particle.speedY = particle.speedY * kept - fall * step
            particle.x += particle.speedX * step
            particle.y += particle.speedY * step
        }
    }

    fun draw(lights: LightBatch, brightness: Float = 1f, heat: Float = 1f) {
        for (particle in particles) {
            if (particle.age >= particle.lifetime) continue
            val left = 1f - particle.age / particle.lifetime
            lights.spot(
                particle.x, particle.y, particle.radius * (0.4f + 0.6f * left),
                particle.endColor.mix(particle.color, left), brightness * left, heat
            )
        }
    }
}

/** Turns a rate per second into a whole number of events per frame, without losing the rest. */
class Emitter(private val perSecond: Float) {
    private var due = 0f

    fun count(step: Float): Int {
        due += perSecond * step
        return due.toInt().also { due -= it }
    }
}
