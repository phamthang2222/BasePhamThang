package com.phamthang.base.ui.feature.home.framgent_home.model

import android.graphics.Color
import androidx.annotation.DrawableRes
import com.phamthang.base.R
import com.phamthang.base.ui.feature.game.model.LevelItem

enum class SagaBiome(
    @get:DrawableRes val bgResId: Int,
    val glowColor: Int,
    val dashColor: Int
) {
    MYSTIC_FOREST(
        bgResId = R.drawable.bg_saga_biome_1,
        glowColor = Color.argb(95, 0, 229, 255),
        dashColor = Color.argb(200, 224, 247, 250)
    ),
    CRYSTAL_VALLEY(
        bgResId = R.drawable.bg_saga_biome_2,
        glowColor = Color.argb(95, 192, 132, 252),
        dashColor = Color.argb(200, 243, 232, 255)
    ),
    INFERNO_ABYSS(
        bgResId = R.drawable.bg_saga_biome_3,
        glowColor = Color.argb(105, 255, 82, 82),
        dashColor = Color.argb(205, 254, 240, 138)
    )
}

data class SagaSegment(
    val segmentIndex: Int,
    val biome: SagaBiome,
    @get:DrawableRes val bgResId: Int,
    val bottomGlowColor: Int,
    val topGlowColor: Int,
    val bottomDashColor: Int,
    val topDashColor: Int,
    val levels: List<LevelItem>,
    val isFirstSegment: Boolean,
    val isLastSegment: Boolean
)

object SagaMapBuilder {
    const val LEVELS_PER_SEGMENT = 5

    fun buildSegments(levels: List<LevelItem>): List<SagaSegment> {
        val chunks = levels.chunked(LEVELS_PER_SEGMENT)
        val total = chunks.size
        return chunks.mapIndexed { index, chunk ->
            val biome: SagaBiome
            val bgResId: Int
            val lowerBiome: SagaBiome
            val upperBiome: SagaBiome

            when {
                index <= 7 -> {
                    biome = SagaBiome.MYSTIC_FOREST
                    bgResId = SagaBiome.MYSTIC_FOREST.bgResId
                    lowerBiome = SagaBiome.MYSTIC_FOREST
                    upperBiome = SagaBiome.MYSTIC_FOREST
                }
                index == 8 -> {
                    biome = SagaBiome.CRYSTAL_VALLEY
                    bgResId = R.drawable.bg_saga_transition_1_2
                    lowerBiome = SagaBiome.MYSTIC_FOREST
                    upperBiome = SagaBiome.CRYSTAL_VALLEY
                }
                index <= 15 -> {
                    biome = SagaBiome.CRYSTAL_VALLEY
                    bgResId = SagaBiome.CRYSTAL_VALLEY.bgResId
                    lowerBiome = SagaBiome.CRYSTAL_VALLEY
                    upperBiome = SagaBiome.CRYSTAL_VALLEY
                }
                index == 16 -> {
                    biome = SagaBiome.INFERNO_ABYSS
                    bgResId = R.drawable.bg_saga_transition_2_3
                    lowerBiome = SagaBiome.CRYSTAL_VALLEY
                    upperBiome = SagaBiome.INFERNO_ABYSS
                }
                else -> {
                    biome = SagaBiome.INFERNO_ABYSS
                    bgResId = SagaBiome.INFERNO_ABYSS.bgResId
                    lowerBiome = SagaBiome.INFERNO_ABYSS
                    upperBiome = SagaBiome.INFERNO_ABYSS
                }
            }

            SagaSegment(
                segmentIndex = index,
                biome = biome,
                bgResId = bgResId,
                bottomGlowColor = lowerBiome.glowColor,
                topGlowColor = upperBiome.glowColor,
                bottomDashColor = lowerBiome.dashColor,
                topDashColor = upperBiome.dashColor,
                levels = chunk,
                isFirstSegment = index == 0,
                isLastSegment = index == total - 1
            )
        }
    }
}
