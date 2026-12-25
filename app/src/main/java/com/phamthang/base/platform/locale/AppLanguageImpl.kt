package com.phamthang.base.platform.locale

import android.content.Context
import android.content.SharedPreferences
import com.phamthang.launcher.common.ApplicationScope
import com.phamthang.launcher.common.IoDispatcher
import com.phamthang.launcher.domain.repository.AppLanguage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Đọc ngôn ngữ do [LocaleHelper] lưu và báo cho launcher ngay khi người dùng đổi. */
class AppLanguageImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:ApplicationScope private val scope: CoroutineScope,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : AppLanguage {

    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val _code = MutableStateFlow("")
    override val code: StateFlow<String> = _code.asStateFlow()

    /** Phải giữ trong một biến, vì SharedPreferences chỉ giữ tham chiếu yếu tới listener. */
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == KEY_LANGUAGE) {
            _code.value = prefs.getString(KEY_LANGUAGE, "").orEmpty()
        }
    }

    init {
        scope.launch(ioDispatcher) {
            _code.value = prefs.getString(KEY_LANGUAGE, "").orEmpty()
            prefs.registerOnSharedPreferenceChangeListener(listener)
        }
    }

    private companion object {
        const val PREFS_NAME = "MY_PRE"
        const val KEY_LANGUAGE = "KEY_LANGUAGE"
    }
}
