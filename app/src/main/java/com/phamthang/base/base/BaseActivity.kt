package com.phamthang.base.base

import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.viewbinding.ViewBinding
import com.phamthang.base.R
import com.phamthang.base.ads.AppOpenResumePolicy
import com.phamthang.base.common.Constants
import com.phamthang.base.common.extension.hideNavigation
import com.phamthang.base.custom_view.LoadingView
import com.phamthang.base.domain.repository.AppPreferencesRepository
import com.phamthang.base.domain.repository.AppRouter
import com.phamthang.base.domain.repository.NetworkMonitor
import com.phamthang.base.platform.locale.LocaleHelper
import com.vifarmer.ads.lib.admob.Admob
import com.vifarmer.ads.lib.ads.app_open_ads.AppOpenManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

abstract class BaseActivity<VB : ViewBinding> : AppCompatActivity(), AppOpenResumePolicy {

    abstract fun getViewBinding(): VB
    abstract fun initView()
    open fun bindViewModel() = Unit

    open fun onBackPressCustom() {
        onBackPressedCallback.isEnabled = false
        onBackPressedDispatcher.onBackPressed()
        onBackPressedCallback.isEnabled = true
    }

    open fun shouldAllowBackWithoutId(): Boolean {
        return false
    }

    private val onBackPressedCallback = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
            val icBack = findViewById<View>(R.id.icBack)
            if (icBack != null || shouldAllowBackWithoutId()) {
                onBackPressCustom()
            }
        }
    }

    lateinit var binding: VB

    private lateinit var loadingDialog: Dialog

    @Inject
    lateinit var appPreferences: AppPreferencesRepository

    @Inject
    lateinit var networkMonitor: NetworkMonitor

    @Inject
    lateinit var appRouter: AppRouter

    override fun onCreate(savedInstanceState: Bundle?) {
        LocaleHelper.setLocale(this)
        hideNavigationBar()

        super.onCreate(savedInstanceState)
        binding = getViewBinding()
        setContentView(binding.root)
        observeNetworkState()
        initView()
        bindViewModel()
        baseView()
    }

    private fun observeNetworkState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                networkMonitor.isConnected.collect { isConnected ->
                    onNetworkChanged(isConnected)
                }
            }
        }
    }

    open fun onNetworkChanged(isConnected: Boolean) {
        if (!isConnected) {
            appRouter.openNoInternet(this)
        }
    }

    open fun showLoading() {
        if (::loadingDialog.isInitialized.not()) {
            loadingDialog = LoadingView.createDialogLoading(this)
        }
        if (loadingDialog.isShowing.not()) {
            loadingDialog.show()
        }
    }

    open fun hideLoading() {
        if (::loadingDialog.isInitialized && loadingDialog.isShowing) {
            loadingDialog.dismiss()
        }
    }

    override fun onDestroy() {
        if (::loadingDialog.isInitialized && loadingDialog.isShowing) {
            loadingDialog.dismiss()
        }
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch {
            delay(250.milliseconds)
            if (Admob.getInstance().checkCondition(this@BaseActivity, Constants.RemoteKeys.resume_wb) &&
                allowAppOpenResume
            ) {
                AppOpenManager.getInstance().enableAppResumeWithActivity(javaClass)
            }
        }
    }

    fun showActivity(activity: Class<*>, bundle: Bundle?) {
        val intent = Intent(this, activity)
        intent.putExtras(bundle ?: Bundle())
        startActivity(intent)
    }

    fun showActivityCustom(activity: Class<*>, bundle: Bundle?) {
        val intent = Intent(this, activity)
        intent.putExtras(bundle ?: Bundle())
        intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(intent)
    }

    private fun hideNavigationBar() {
        enableEdgeToEdge()
        window.hideNavigation()
        supportRequestWindowFeature(Window.FEATURE_NO_TITLE)
        this@BaseActivity.window.setFlags(
            WindowManager.LayoutParams.FLAG_FULLSCREEN,
            WindowManager.LayoutParams.FLAG_FULLSCREEN
        )
    }

    private fun baseView() {
        onBackPressedDispatcher.addCallback(this, onBackPressedCallback)
        val icBack = findViewById<View>(R.id.icBack)
        icBack?.setOnClickListener {
            onBackPressCustom()
        }
    }

    override fun attachBaseContext(newBase: Context?) {
        super.attachBaseContext(newBase?.let(LocaleHelper::setLocale))
    }
}