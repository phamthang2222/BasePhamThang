package com.phamthang.base.ui.feature.home.framgent_home.model

import com.phamthang.base.model.game.LevelItem

data class SagaSegment(
    val segmentIndex: Int,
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
            SagaSegment(
                segmentIndex = index,
                levels = chunk,
                isFirstSegment = index == 0,
                isLastSegment = index == total - 1
            )
        }
    }
}
