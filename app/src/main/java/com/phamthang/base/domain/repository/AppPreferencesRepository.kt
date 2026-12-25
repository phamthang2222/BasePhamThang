package com.phamthang.base.domain.repository

interface AppPreferencesRepository {
    var isFirstOpenApp: Boolean
    var countRatingAppear: Int
    fun increaseCountRatingAppear()
    var isLauncherSetupDone: Boolean
    var isRated: Boolean
}
