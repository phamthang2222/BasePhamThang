package com.phamthang.launcher.platform.locale

import android.content.Context
import android.content.res.Configuration
import com.phamthang.launcher.domain.repository.AppLanguage
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.Locale

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface AppLanguageEntryPoint {
    fun appLanguage(): AppLanguage
}

/** Lấy [AppLanguage] ở nơi Hilt chưa inject được, như Activity.attachBaseContext. */
fun appLanguageFrom(context: Context): AppLanguage =
    EntryPointAccessors.fromApplication(context, AppLanguageEntryPoint::class.java).appLanguage()

/** Locale ứng với mã ngôn ngữ (chấp nhận cả "pt_BR" lẫn "pt-BR"), hoặc null nếu chưa chọn ngôn ngữ. */
fun localeOf(languageCode: String): Locale? =
    languageCode.takeIf { it.isNotBlank() }?.let { Locale.forLanguageTag(it.replace('_', '-')) }

/** Context đọc chuỗi theo [languageCode]; trả về chính nó nếu chưa chọn ngôn ngữ. */
fun Context.withLanguage(languageCode: String): Context {
    val locale = localeOf(languageCode) ?: return this
    return createConfigurationContext(Configuration().apply { setLocale(locale) })
}
