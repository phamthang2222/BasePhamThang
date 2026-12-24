package com.phamthang.base.locale

import android.content.Context
import android.content.SharedPreferences
import com.phamthang.base.utils.SystemUtil
import com.phamthang.launcher.domain.repository.AppLanguage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

/** Đọc ngôn ngữ do [SystemUtil] lưu và báo cho launcher ngay khi người dùng đổi. */
class AppLanguageImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : AppLanguage {

    private val _code = MutableStateFlow(SystemUtil.getPreLanguage(context))
    override val code: StateFlow<String> = _code.asStateFlow()

    /** Phải giữ trong một biến, vì SharedPreferences chỉ giữ tham chiếu yếu tới listener. */
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        _code.value = SystemUtil.getPreLanguage(context)
    }

    init {
        context.getSharedPreferences("MY_PRE", Context.MODE_PRIVATE).registerOnSharedPreferenceChangeListener(listener)
    }
}
