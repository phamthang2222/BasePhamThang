package com.phamthang.base.custome_view.view_game

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.phamthang.base.model.game.ExitEffectTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Zero-allocation renderer for:
 * 1. Themed Background Ambiance inside GameCanvasView (active when a Super Effect is selected).
 * 2. Hero World-Space Burst Overlays (Phoenix heat-glow, Cosmic orbital rings, Royal Prism god-rays).
 */
class SuperEffectOverlayRenderer {

    private class AmbientMote {
        var nx = 0f
        var ny = 0f
        var speedY = 0f
        var driftX = 0f
        var phase = 0f
        var phaseSpeed = 1f
        var sizeScale = 1f
        var colorIndex = 0
    }

    private class AmbientStreak {
        var active = false
        var x1 = 0f
        var y1 = 0f
        var x2 = 0f
        var y2 = 0f
        val jagXs = FloatArray(6)
        val jagYs = FloatArray(6)
        var ageMs = 0f
        var lifetimeMs = 360f
        var color = Color.WHITE
    }

    private class SuperBurstOverlay {
        var active = false
        var x = 0f
        var y = 0f
        var baseSize = 40f
        var ageMs = 0f
        var lifetimeMs = 600f
        var rotationDeg = 0f
        var rotationSpeedDeg = 45f
        var theme = ExitEffectTheme.COSMIC_NOVA
    }

    private val random = Random.Default
    private val motes = Array(36) {
        AmbientMote().apply {
            nx = random.nextFloat()
            ny = random.nextFloat()
            speedY = 0.03f + random.nextFloat() * 0.06f
            driftX = (random.nextFloat() * 2f - 1f) * 0.015f
            phase = random.nextFloat() * (2f * PI.toFloat())
            phaseSpeed = 1.6f + random.nextFloat() * 2.8f
            sizeScale = 0.65f + random.nextFloat() * 0.85f
            colorIndex = random.nextInt(8)
        }
    }

    private val ambientStreak = AmbientStreak()
    private var nextStreakCooldownMs = 900f
    private var ambientTimeSec = 0f
    private var ambientPulse = 0f

    private val burstOverlays = Array(12) { SuperBurstOverlay() }
    private var activeBurstCount = 0
    private var nextBurstOverwriteIndex = 0

    // Pre-allocated Paints & Paths
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val reusablePath = Path()

    // Pre-parsed theme color palettes for zero-allocation drawing
    private val plasmaColors = intArrayOf(
        Color.parseColor("#00F5FF"),
        Color.parseColor("#38BDF8"),
        Color.parseColor("#A855F7"),
        Color.parseColor("#E879F9")
    )
    private val phoenixColors = intArrayOf(
        Color.parseColor("#FF2D00"),
        Color.parseColor("#FF6B00"),
        Color.parseColor("#FF9E00"),
        Color.parseColor("#FFD60A")
    )
    private val cosmicColors = intArrayOf(
        Color.parseColor("#FFFFFF"),
        Color.parseColor("#E0F2FE"),
        Color.parseColor("#A855F7"),
        Color.parseColor("#38BDF8"),
        Color.parseColor("#F472B6"),
        Color.parseColor("#FDE047")
    )
    private val prismColors = intArrayOf(
        Color.parseColor("#FFD700"),
        Color.parseColor("#00F5FF"),
        Color.parseColor("#FF4D8D"),
        Color.parseColor("#A855F7"),
        Color.parseColor("#34D399"),
        Color.parseColor("#FFFFFF")
    )

    fun hasActiveOverlays(): Boolean = activeBurstCount > 0 || ambientPulse > 0.01f

    fun triggerExitPulse() {
        ambientPulse = 1.0f
    }

    fun spawnBurstOverlay(
        x: Float,
        y: Float,
        baseCellSize: Float,
        theme: ExitEffectTheme
    ) {
        if (!theme.isSuper || theme == ExitEffectTheme.PLASMA_STORM) return

        var slot: SuperBurstOverlay? = null
        for (i in burstOverlays.indices) {
            if (!burstOverlays[i].active) {
                slot = burstOverlays[i]
                break
            }
        }
        val wasInactive = slot != null
        if (slot == null) {
            slot = burstOverlays[nextBurstOverwriteIndex]
            nextBurstOverwriteIndex = (nextBurstOverwriteIndex + 1) % burstOverlays.size
        }

        slot.active = true
        slot.x = x
        slot.y = y
        slot.baseSize = baseCellSize
        slot.ageMs = 0f
        slot.lifetimeMs = when (theme) {
            ExitEffectTheme.COSMIC_NOVA -> 640f
            ExitEffectTheme.ROYAL_PRISM -> 580f
            else -> 480f
        }
        slot.rotationDeg = random.nextFloat() * 360f
        slot.rotationSpeedDeg = (if (random.nextBoolean()) 1f else -1f) * (35f + random.nextFloat() * 45f)
        slot.theme = theme

        if (wasInactive) {
            activeBurstCount++
        }
    }

    fun update(dtSec: Float, ambientActive: Boolean, theme: ExitEffectTheme) {
        val dtMs = dtSec * 1000f

        if (ambientPulse > 0f) {
            ambientPulse = (ambientPulse - dtSec * 2.2f).coerceAtLeast(0f)
        }

        if (ambientActive && theme.isSuper) {
            ambientTimeSec += dtSec
            for (m in motes) {
                m.phase += m.phaseSpeed * dtSec
                if (theme == ExitEffectTheme.PHOENIX_BLAZE) {
                    m.ny -= m.speedY * dtSec
                    m.nx += (m.driftX + sin(m.phase) * 0.008f) * dtSec
                    if (m.ny < -0.04f) {
                        m.ny = 1.04f
                        m.nx = random.nextFloat()
                    }
                    if (m.nx < 0f) m.nx += 1f else if (m.nx > 1f) m.nx -= 1f
                } else {
                    m.nx += m.driftX * 0.25f * dtSec
                    if (m.nx < 0f) m.nx += 1f else if (m.nx > 1f) m.nx -= 1f
                }
            }

            // Periodic ambient lightning (Plasma) or shooting star (Cosmic)
            if (theme == ExitEffectTheme.PLASMA_STORM || theme == ExitEffectTheme.COSMIC_NOVA) {
                if (ambientStreak.active) {
                    ambientStreak.ageMs += dtMs
                    if (ambientStreak.ageMs >= ambientStreak.lifetimeMs) {
                        ambientStreak.active = false
                    }
                } else {
                    nextStreakCooldownMs -= dtMs
                    if (nextStreakCooldownMs <= 0f) {
                        triggerAmbientStreak(theme)
                        nextStreakCooldownMs = if (theme == ExitEffectTheme.PLASMA_STORM) {
                            850f + random.nextFloat() * 950f
                        } else {
                            1500f + random.nextFloat() * 1400f
                        }
                    }
                }
            } else {
                ambientStreak.active = false
            }
        }

        if (activeBurstCount > 0) {
            for (b in burstOverlays) {
                if (!b.active) continue
                b.ageMs += dtMs
                if (b.ageMs >= b.lifetimeMs) {
                    b.active = false
                    activeBurstCount = (activeBurstCount - 1).coerceAtLeast(0)
                    continue
                }
                b.rotationDeg += b.rotationSpeedDeg * dtSec
            }
        }
    }

    private fun triggerAmbientStreak(theme: ExitEffectTheme) {
        ambientStreak.active = true
        ambientStreak.ageMs = 0f
        if (theme == ExitEffectTheme.PLASMA_STORM) {
            ambientStreak.lifetimeMs = 240f + random.nextFloat() * 140f
            val x1 = 0.08f + random.nextFloat() * 0.84f
            val y1 = 0.08f + random.nextFloat() * 0.84f
            val ang = random.nextFloat() * (2f * PI.toFloat())
            val len = 0.14f + random.nextFloat() * 0.18f
            val x2 = (x1 + cos(ang) * len).coerceIn(0.03f, 0.97f)
            val y2 = (y1 + sin(ang) * len).coerceIn(0.03f, 0.97f)
            ambientStreak.x1 = x1
            ambientStreak.y1 = y1
            ambientStreak.x2 = x2
            ambientStreak.y2 = y2
            ambientStreak.color = plasmaColors[random.nextInt(plasmaColors.size)]

            val dx = x2 - x1
            val dy = y2 - y1
            val perpX = -dy
            val perpY = dx
            val count = ambientStreak.jagXs.size
            for (i in 0 until count) {
                val t = i.toFloat() / (count - 1)
                val jag = if (i == 0 || i == count - 1) 0f else (random.nextFloat() * 2f - 1f) * 0.14f
                ambientStreak.jagXs[i] = x1 + dx * t + perpX * jag
                ambientStreak.jagYs[i] = y1 + dy * t + perpY * jag
            }
        } else {
            // Cosmic shooting star
            ambientStreak.lifetimeMs = 420f + random.nextFloat() * 220f
            val startX = 0.15f + random.nextFloat() * 0.70f
            val startY = 0.08f + random.nextFloat() * 0.50f
            val dirSign = if (random.nextBoolean()) 1f else -1f
            ambientStreak.x1 = startX
            ambientStreak.y1 = startY
            ambientStreak.x2 = (startX + dirSign * (0.18f + random.nextFloat() * 0.16f)).coerceIn(0.03f, 0.97f)
            ambientStreak.y2 = (startY + 0.14f + random.nextFloat() * 0.14f).coerceIn(0.05f, 0.95f)
            ambientStreak.color = if (random.nextBoolean()) Color.parseColor("#E0F2FE") else Color.parseColor("#C084FC")
        }
    }

    fun drawBackground(canvas: Canvas, boardRect: RectF, theme: ExitEffectTheme) {
        if (!theme.isSuper || boardRect.width() <= 0f || boardRect.height() <= 0f) return

        val w = boardRect.width()
        val h = boardRect.height()
        val pulseBoost = 1f + ambientPulse * 0.85f

        when (theme) {
            ExitEffectTheme.PLASMA_STORM -> {
                // Subtle electric flash wash on exit pulse
                if (ambientPulse > 0.02f) {
                    fillPaint.color = plasmaColors[0]
                    fillPaint.alpha = (ambientPulse * 24f).toInt().coerceIn(0, 40)
                    canvas.drawRect(boardRect, fillPaint)
                }
                // Twinkling electric nodes
                val minDim = minOf(w, h)
                for (i in 0 until 24) {
                    val m = motes[i]
                    val twinkle = (0.5f + 0.5f * sin(m.phase)).pow(2.2f)
                    val alpha = (twinkle * 95f * pulseBoost).toInt().coerceIn(0, 180)
                    if (alpha <= 4) continue
                    val px = boardRect.left + m.nx * w
                    val py = boardRect.top + m.ny * h
                    val r = minDim * 0.0045f * m.sizeScale
                    fillPaint.color = plasmaColors[m.colorIndex % plasmaColors.size]
                    fillPaint.alpha = (alpha * 0.35f).toInt()
                    canvas.drawCircle(px, py, r * 2.4f, fillPaint)
                    fillPaint.alpha = alpha
                    canvas.drawCircle(px, py, r, fillPaint)
                }
                // Periodic ambient background lightning
                if (ambientStreak.active) {
                    val p = (ambientStreak.ageMs / ambientStreak.lifetimeMs).coerceIn(0f, 1f)
                    val flicker = if (((ambientStreak.ageMs / 35f).toInt() % 2) == 0) 1f else 0.5f
                    val alpha = ((1f - p) * flicker * 145f * pulseBoost).toInt().coerceIn(0, 220)
                    if (alpha > 4) {
                        reusablePath.reset()
                        reusablePath.moveTo(
                            boardRect.left + ambientStreak.jagXs[0] * w,
                            boardRect.top + ambientStreak.jagYs[0] * h
                        )
                        for (k in 1 until ambientStreak.jagXs.size) {
                            reusablePath.lineTo(
                                boardRect.left + ambientStreak.jagXs[k] * w,
                                boardRect.top + ambientStreak.jagYs[k] * h
                            )
                        }
                        strokePaint.color = ambientStreak.color
                        strokePaint.alpha = (alpha * 0.35f).toInt()
                        strokePaint.strokeWidth = (minDim * 0.010f).coerceAtLeast(3f)
                        canvas.drawPath(reusablePath, strokePaint)

                        strokePaint.alpha = alpha
                        strokePaint.strokeWidth = (minDim * 0.0035f).coerceAtLeast(1.4f)
                        canvas.drawPath(reusablePath, strokePaint)
                    }
                }
            }

            ExitEffectTheme.PHOENIX_BLAZE -> {
                // Warm breathing heat glow at bottom of board
                val breathe = 0.65f + 0.35f * sin(ambientTimeSec * 2.1f)
                val glowAlpha = ((20f * breathe + ambientPulse * 26f)).toInt().coerceIn(0, 65)
                fillPaint.color = phoenixColors[1]
                fillPaint.alpha = glowAlpha
                canvas.drawCircle(
                    boardRect.centerX(),
                    boardRect.bottom + h * 0.15f,
                    w * 0.72f,
                    fillPaint
                )

                val minDim = minOf(w, h)
                for (i in 0 until 26) {
                    val m = motes[i]
                    val px = boardRect.left + m.nx * w
                    val py = boardRect.top + m.ny * h
                    val flicker = 0.55f + 0.45f * sin(m.phase * 1.4f)
                    val alpha = (flicker * 105f * pulseBoost).toInt().coerceIn(0, 190)
                    val r = minDim * 0.0050f * m.sizeScale
                    fillPaint.color = phoenixColors[m.colorIndex % phoenixColors.size]
                    fillPaint.alpha = (alpha * 0.32f).toInt()
                    canvas.drawCircle(px, py, r * 2.3f, fillPaint)
                    fillPaint.alpha = alpha
                    canvas.drawCircle(px, py, r, fillPaint)
                }
            }

            ExitEffectTheme.COSMIC_NOVA -> {
                if (ambientPulse > 0.02f) {
                    fillPaint.color = cosmicColors[2]
                    fillPaint.alpha = (ambientPulse * 20f).toInt().coerceIn(0, 35)
                    canvas.drawRect(boardRect, fillPaint)
                }
                val minDim = minOf(w, h)
                for (m in motes) {
                    val twinkle = (0.45f + 0.55f * sin(m.phase)).pow(1.8f)
                    val alpha = (twinkle * 115f * pulseBoost).toInt().coerceIn(0, 210)
                    if (alpha <= 4) continue
                    val px = boardRect.left + m.nx * w
                    val py = boardRect.top + m.ny * h
                    val r = minDim * 0.0045f * m.sizeScale
                    val col = cosmicColors[m.colorIndex % cosmicColors.size]
                    fillPaint.color = col
                    if (m.sizeScale > 1.2f) {
                        // Tiny 4-point star glint
                        fillPaint.alpha = alpha
                        buildMiniStarPath(px, py, r * 2.1f)
                        canvas.drawPath(reusablePath, fillPaint)
                    } else {
                        fillPaint.alpha = (alpha * 0.35f).toInt()
                        canvas.drawCircle(px, py, r * 2.1f, fillPaint)
                        fillPaint.alpha = alpha
                        canvas.drawCircle(px, py, r, fillPaint)
                    }
                }
                // Ambient shooting star
                if (ambientStreak.active) {
                    val p = (ambientStreak.ageMs / ambientStreak.lifetimeMs).coerceIn(0f, 1f)
                    val headT = p
                    val tailT = (p - 0.35f).coerceAtLeast(0f)
                    val sx1 = boardRect.left + (ambientStreak.x1 + (ambientStreak.x2 - ambientStreak.x1) * tailT) * w
                    val sy1 = boardRect.top + (ambientStreak.y1 + (ambientStreak.y2 - ambientStreak.y1) * tailT) * h
                    val sx2 = boardRect.left + (ambientStreak.x1 + (ambientStreak.x2 - ambientStreak.x1) * headT) * w
                    val sy2 = boardRect.top + (ambientStreak.y1 + (ambientStreak.y2 - ambientStreak.y1) * headT) * h
                    val alpha = ((1f - p) * 185f * pulseBoost).toInt().coerceIn(0, 240)
                    strokePaint.color = ambientStreak.color
                    strokePaint.alpha = alpha
                    strokePaint.strokeWidth = (minDim * 0.004f).coerceAtLeast(1.6f)
                    canvas.drawLine(sx1, sy1, sx2, sy2, strokePaint)
                    fillPaint.color = Color.WHITE
                    fillPaint.alpha = alpha
                    canvas.drawCircle(sx2, sy2, (minDim * 0.006f).coerceAtLeast(2f), fillPaint)
                }
            }

            ExitEffectTheme.ROYAL_PRISM -> {
                if (ambientPulse > 0.02f) {
                    fillPaint.color = prismColors[0]
                    fillPaint.alpha = (ambientPulse * 20f).toInt().coerceIn(0, 36)
                    canvas.drawRect(boardRect, fillPaint)
                }
                val minDim = minOf(w, h)
                for (i in 0 until 28) {
                    val m = motes[i]
                    val glint = (0.4f + 0.6f * sin(m.phase)).pow(2.4f)
                    val alpha = (glint * 110f * pulseBoost).toInt().coerceIn(0, 200)
                    if (alpha <= 4) continue
                    val px = boardRect.left + m.nx * w
                    val py = boardRect.top + m.ny * h
                    val r = minDim * 0.005f * m.sizeScale
                    fillPaint.color = prismColors[m.colorIndex % prismColors.size]
                    fillPaint.alpha = alpha
                    if (i % 3 == 0) {
                        buildMiniStarPath(px, py, r * 2.2f)
                        canvas.drawPath(reusablePath, fillPaint)
                    } else {
                        canvas.drawCircle(px, py, r, fillPaint)
                    }
                }
            }

            else -> Unit
        }

        fillPaint.alpha = 255
        strokePaint.alpha = 255
    }

    fun drawWorldOverlays(canvas: Canvas) {
        if (activeBurstCount <= 0) return

        for (b in burstOverlays) {
            if (!b.active) continue
            val p = (b.ageMs / b.lifetimeMs).coerceIn(0f, 1f)
            val easeOut = 1f - (1f - p).pow(2.5f)
            val fade = (1f - p).pow(1.4f)

            when (b.theme) {
                ExitEffectTheme.PHOENIX_BLAZE -> {
                    val glowR = b.baseSize * (0.6f + 1.8f * easeOut)
                    fillPaint.color = phoenixColors[1]
                    fillPaint.alpha = (fade * 80f).toInt().coerceIn(0, 255)
                    canvas.drawCircle(b.x, b.y, glowR, fillPaint)

                    fillPaint.color = phoenixColors[3]
                    fillPaint.alpha = (fade * 110f).toInt().coerceIn(0, 255)
                    canvas.drawCircle(b.x, b.y, glowR * 0.45f, fillPaint)
                }

                ExitEffectTheme.COSMIC_NOVA -> {
                    // Nebula core
                    val nebulaR = b.baseSize * (0.5f + 1.5f * easeOut)
                    fillPaint.color = cosmicColors[2]
                    fillPaint.alpha = (fade * 65f).toInt().coerceIn(0, 255)
                    canvas.drawCircle(b.x, b.y, nebulaR, fillPaint)

                    // 2 Tilted rotating elliptical orbital rings
                    val orbitR = b.baseSize * (0.55f + 2.05f * easeOut)
                    val ringAlpha = (fade * 180f).toInt().coerceIn(0, 255)
                    strokePaint.strokeWidth = (b.baseSize * 0.08f * (1f - p * 0.5f)).coerceAtLeast(1.8f)

                    canvas.save()
                    canvas.translate(b.x, b.y)
                    canvas.rotate(b.rotationDeg + 25f)
                    canvas.scale(1f, 0.38f)
                    strokePaint.color = cosmicColors[3]
                    strokePaint.alpha = ringAlpha
                    canvas.drawCircle(0f, 0f, orbitR, strokePaint)
                    canvas.restore()

                    canvas.save()
                    canvas.translate(b.x, b.y)
                    canvas.rotate(-b.rotationDeg - 35f)
                    canvas.scale(1f, 0.38f)
                    strokePaint.color = cosmicColors[4]
                    strokePaint.alpha = ringAlpha
                    canvas.drawCircle(0f, 0f, orbitR * 0.85f, strokePaint)
                    canvas.restore()
                }

                ExitEffectTheme.ROYAL_PRISM -> {
                    // Rotating prismatic god-rays (8 beams)
                    val rayLen = b.baseSize * (0.7f + 2.1f * easeOut)
                    val rayAlpha = (fade * 155f).toInt().coerceIn(0, 255)
                    strokePaint.strokeWidth = (b.baseSize * 0.14f * (1f - p * 0.4f)).coerceAtLeast(2.2f)

                    canvas.save()
                    canvas.translate(b.x, b.y)
                    canvas.rotate(b.rotationDeg)
                    for (i in 0 until 8) {
                        val ang = i * (PI / 4.0)
                        val ex = (cos(ang) * rayLen).toFloat()
                        val ey = (sin(ang) * rayLen).toFloat()
                        strokePaint.color = prismColors[i % 5]
                        strokePaint.alpha = rayAlpha
                        canvas.drawLine(0f, 0f, ex, ey, strokePaint)
                    }
                    // Bright central prism star
                    fillPaint.color = Color.WHITE
                    fillPaint.alpha = (fade * 210f).toInt().coerceIn(0, 255)
                    buildMiniStarPath(0f, 0f, b.baseSize * 0.48f * (1f - p * 0.4f))
                    canvas.drawPath(reusablePath, fillPaint)
                    canvas.restore()
                }

                else -> Unit
            }
        }

        fillPaint.alpha = 255
        strokePaint.alpha = 255
    }

    private fun buildMiniStarPath(cx: Float, cy: Float, r: Float) {
        val inner = r * 0.28f
        val d = inner * 0.70710677f
        reusablePath.reset()
        reusablePath.moveTo(cx, cy - r)
        reusablePath.lineTo(cx + d, cy - d)
        reusablePath.lineTo(cx + r, cy)
        reusablePath.lineTo(cx + d, cy + d)
        reusablePath.lineTo(cx, cy + r)
        reusablePath.lineTo(cx - d, cy + d)
        reusablePath.lineTo(cx - r, cy)
        reusablePath.lineTo(cx - d, cy - d)
        reusablePath.close()
    }

    fun clear() {
        for (b in burstOverlays) {
            b.active = false
        }
        activeBurstCount = 0
        nextBurstOverwriteIndex = 0
        ambientStreak.active = false
        ambientPulse = 0f
    }
}
