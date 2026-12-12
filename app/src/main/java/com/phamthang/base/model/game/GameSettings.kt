package com.phamthang.base.model.game

import kotlin.math.PI

enum class ArrowSpeed(
    val displayName: String,
    val exitDurationMs: Long,
    val blockedDurationMs: Long
) {
    NORMAL("Normal", 460L, 440L),
    FAST("Fast", 260L, 280L);

    companion object {
        fun fromName(name: String?): ArrowSpeed {
            return entries.firstOrNull { it.name == name } ?: NORMAL
        }
    }
}

enum class ArrowStyle(
    val displayName: String,
    val previewPrimaryHex: String,
    val previewSecondaryHex: String,
    val palette: List<String>
) {
    CLASSIC(
        displayName = "Classic",
        previewPrimaryHex = "#38BDF8",
        previewSecondaryHex = "#FB923C",
        palette = listOf("#38BDF8", "#60A5FA", "#2DD4BF", "#FB923C", "#F97316", "#FBBF24")
    ),
    NEON(
        displayName = "Neon",
        previewPrimaryHex = "#00F5FF",
        previewSecondaryHex = "#FF2E93",
        palette = listOf("#00F5FF", "#00E5FF", "#39FF14", "#FF2E93", "#B026FF", "#FF4D8D")
    ),
    SUNSET(
        displayName = "Sunset",
        previewPrimaryHex = "#FF5722",
        previewSecondaryHex = "#FFC107",
        palette = listOf("#FF5722", "#FF7043", "#FF4081", "#FFC107", "#FFCA28", "#FFB300")
    ),
    OCEAN(
        displayName = "Ocean",
        previewPrimaryHex = "#0284C7",
        previewSecondaryHex = "#14B8A6",
        palette = listOf("#0284C7", "#0EA5E9", "#38BDF8", "#22D3EE", "#14B8A6", "#2DD4BF")
    ),
    GOLD(
        displayName = "Gold",
        previewPrimaryHex = "#FACC15",
        previewSecondaryHex = "#F59E0B",
        palette = listOf("#FDE047", "#FACC15", "#EAB308", "#FBBF24", "#F59E0B", "#D97706")
    ),
    CYBERPUNK(
        displayName = "Cyberpunk",
        previewPrimaryHex = "#C084FC",
        previewSecondaryHex = "#22D3EE",
        palette = listOf("#C084FC", "#E879F9", "#A855F7", "#22D3EE", "#38BDF8", "#67E8F9")
    ),
    EMERALD(
        displayName = "Emerald",
        previewPrimaryHex = "#10B981",
        previewSecondaryHex = "#34D399",
        palette = listOf("#10B981", "#059669", "#22C55E", "#34D399", "#6EE7B7", "#4ADE80")
    ),
    SAKURA(
        displayName = "Sakura",
        previewPrimaryHex = "#F472B6",
        previewSecondaryHex = "#C084FC",
        palette = listOf("#F472B6", "#FB7185", "#F9A8D4", "#E879F9", "#C084FC", "#A78BFA")
    ),
    LAVA(
        displayName = "Lava",
        previewPrimaryHex = "#EF4444",
        previewSecondaryHex = "#F97316",
        palette = listOf("#EF4444", "#DC2626", "#F43F5E", "#F97316", "#FB923C", "#F59E0B")
    ),
    FROST(
        displayName = "Frost",
        previewPrimaryHex = "#E0F2FE",
        previewSecondaryHex = "#7DD3FC",
        palette = listOf("#E0F2FE", "#BAE6FD", "#7DD3FC", "#93C5FD", "#C7D2FE", "#38BDF8")
    );

    fun colorForAngle(angleRad: Double): String {
        val normAngle = (angleRad + PI) / (2.0 * PI)
        val idx = (normAngle * palette.size).toInt().coerceIn(0, palette.size - 1)
        return palette[idx]
    }

    companion object {
        fun fromName(name: String?): ArrowStyle {
            return entries.firstOrNull { it.name == name } ?: CLASSIC
        }
    }
}

enum class ExitEffectTheme(
    val displayName: String,
    val iconEmoji: String,
    val palette: List<String>,
    val useArrowColor: Boolean,
    val isSuper: Boolean = false
) {
    SPARKLE(
        displayName = "Sparkle",
        iconEmoji = "✨",
        palette = emptyList(),
        useArrowColor = true
    ),
    VALENTINE(
        displayName = "Valentine",
        iconEmoji = "❤️",
        palette = listOf("#FF2E63", "#FF4D8D", "#FF85A1", "#FFB3C6", "#FF1E56"),
        useArrowColor = false
    ),
    CHRISTMAS(
        displayName = "Noel",
        iconEmoji = "❄️",
        palette = listOf("#FFFFFF", "#E0F2FE", "#BAE6FD", "#7DD3FC", "#38BDF8"),
        useArrowColor = false
    ),
    NEW_YEAR(
        displayName = "New Year",
        iconEmoji = "🎆",
        palette = listOf("#FF3B30", "#FFCC00", "#34C759", "#00E5FF", "#BF5AF2", "#FF2D55", "#FFFFFF"),
        useArrowColor = false
    ),
    TET(
        displayName = "Tết",
        iconEmoji = "🌸",
        palette = listOf("#FACC15", "#FDE047", "#FF6B9D", "#FDA4AF", "#EF4444"),
        useArrowColor = false
    ),
    HALLOWEEN(
        displayName = "Halloween",
        iconEmoji = "🦇",
        palette = listOf("#A855F7", "#C084FC", "#F97316", "#FB923C", "#22C55E"),
        useArrowColor = false
    ),
    AUTUMN(
        displayName = "Autumn",
        iconEmoji = "🍁",
        palette = listOf("#F97316", "#EA580C", "#FACC15", "#EF4444", "#FBBF24"),
        useArrowColor = false
    ),
    SPRING(
        displayName = "Spring",
        iconEmoji = "🍀",
        palette = listOf("#22C55E", "#4ADE80", "#86EFAC", "#A3E635", "#FDE047"),
        useArrowColor = false
    ),
    PLASMA_STORM(
        displayName = "Plasma",
        iconEmoji = "⚡",
        palette = listOf("#00F5FF", "#38BDF8", "#A855F7", "#E879F9", "#FFFFFF"),
        useArrowColor = false,
        isSuper = true
    ),
    PHOENIX_BLAZE(
        displayName = "Phoenix",
        iconEmoji = "🔥",
        palette = listOf("#FF2D00", "#FF6B00", "#FF9E00", "#FFD60A", "#FFF3B0"),
        useArrowColor = false,
        isSuper = true
    ),
    COSMIC_NOVA(
        displayName = "Cosmic",
        iconEmoji = "🌌",
        palette = listOf("#7C3AED", "#A855F7", "#38BDF8", "#F472B6", "#FDE047", "#FFFFFF"),
        useArrowColor = false,
        isSuper = true
    ),
    ROYAL_PRISM(
        displayName = "Prism",
        iconEmoji = "💎",
        palette = listOf("#FFD700", "#FF4D8D", "#00F5FF", "#A855F7", "#34D399", "#FACC15", "#FFFFFF"),
        useArrowColor = false,
        isSuper = true
    );

    companion object {
        val standardThemes: List<ExitEffectTheme>
            get() = entries.filter { !it.isSuper }

        val superThemes: List<ExitEffectTheme>
            get() = entries.filter { it.isSuper }

        fun fromName(name: String?): ExitEffectTheme {
            return entries.firstOrNull { it.name == name } ?: SPARKLE
        }
    }
}
