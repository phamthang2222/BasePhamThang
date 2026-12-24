package com.phamthang.launcher.locale

import android.content.Context
import android.content.res.Configuration
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

/** Ngôn ngữ người dùng chọn trong app. Module :app cài đặt, vì màn chọn và nơi lưu ngôn ngữ nằm ở đó. */
interface AppLanguage {

    /** Mã ngôn ngữ đang chọn, ví dụ "vi"; chuỗi rỗng là chưa chọn và dùng theo ngôn ngữ máy. */
    val code: StateFlow<String>

    companion object {
        /** Lấy [AppLanguage] ở nơi Hilt chưa inject được, như Activity.attachBaseContext. */
        fun from(context: Context): AppLanguage =
            EntryPointAccessors.fromApplication(context, AppLanguageEntryPoint::class.java).appLanguage()
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface AppLanguageEntryPoint {
    fun appLanguage(): AppLanguage
}

/** Locale ứng với mã ngôn ngữ (chấp nhận cả "pt_BR" lẫn "pt-BR"), hoặc null nếu chưa chọn ngôn ngữ. */
internal fun localeOf(languageCode: String): Locale? =
    languageCode.takeIf { it.isNotBlank() }?.let { Locale.forLanguageTag(it.replace('_', '-')) }

/** Context đọc chuỗi theo [languageCode]; trả về chính nó nếu chưa chọn ngôn ngữ. */
internal fun Context.withLanguage(languageCode: String): Context {
    val locale = localeOf(languageCode) ?: return this
    return createConfigurationContext(Configuration().apply { setLocale(locale) })
}
