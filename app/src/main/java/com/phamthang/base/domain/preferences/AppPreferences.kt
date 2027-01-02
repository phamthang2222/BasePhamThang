package com.phamthang.base.domain.preferences

interface AppPreferences {
    var listThemeFree: Set<String>
    var isFirstOpenApp: Boolean
    var countRatingAppear: Int
    var isRated: Boolean
    fun increaseCountRatingAppear()
}
