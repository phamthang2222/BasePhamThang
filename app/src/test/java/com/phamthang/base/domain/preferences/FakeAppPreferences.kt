package com.phamthang.base.domain.preferences

class FakeAppPreferences(
    override var isFirstOpenApp: Boolean = true,
    override var countRatingAppear: Int = 1,
    override var isRated: Boolean = false,
    override var listThemeFree: Set<String> = emptySet()
) : AppPreferences {

    override fun increaseCountRatingAppear() {
        countRatingAppear++
    }
}
