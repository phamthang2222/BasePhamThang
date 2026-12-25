package com.phamthang.base.domain.repository

interface LanguagePreferencesRepository {
    fun getLanguageCode(): String
    fun getLanguageName(): String
    fun saveLanguage(code: String?, name: String?)
    fun markLanguageOpened()
    fun isLanguageOpened(): Boolean
}
