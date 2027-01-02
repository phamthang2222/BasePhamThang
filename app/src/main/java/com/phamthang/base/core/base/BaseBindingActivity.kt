package com.phamthang.base.core.base

import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.viewbinding.ViewBinding
import com.phamthang.base.R
import com.phamthang.base.core.extension.hideNavigation
import com.phamthang.base.core.navigation.AppNavigator
import com.phamthang.base.core.network.NetworkReceiver
import com.phamthang.base.core.ui.component.LoadingView
import com.phamthang.base.core.util.Constants
import com.phamthang.base.core.util.SystemUtil
import com.phamthang.base.domain.preferences.AppPreferences
import com.vifarmer.ads.lib.admob.Admob
import com.vifarmer.ads.lib.ads.app_open_ads.AppOpenManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

abstract class BaseBindingActivity<VB : ViewBinding> : AppCompatActivity() {

    lateinit var binding: VB

    private var currentApiVersion = 0
    private var networkReceiver: NetworkReceiver? = null
    private lateinit var loadingDialog: Dialog

    @Inject
    lateinit var appPreferences: AppPreferences

    @Inject
    lateinit var appNavigator: AppNavigator

    /** False on screens that must not show an app open ad when the user comes back. */
    open val enableAppOpenResume: Boolean = true

    abstract fun inflateBinding(): VB
    abstract fun initView()
    protected open fun onBeforeInitView() = Unit
    protected open fun bindViewModel() = Unit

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

    override fun onCreate(savedInstanceState: Bundle?) {
        SystemUtil.setLocale(this)
        hideNavigationBar()

        super.onCreate(savedInstanceState)
        binding = inflateBinding()
        setContentView(binding.root)
        onBeforeInitView()
        setupNetworkReceiver()
        initView()
        bindViewModel()
        baseView()
    }

    private fun setupNetworkReceiver() {
        networkReceiver = NetworkReceiver { isConnected ->
            onNetworkChanged(isConnected)
        }
        val intentFilter = IntentFilter("android.net.conn.CONNECTIVITY_CHANGE")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(networkReceiver, intentFilter, RECEIVER_EXPORTED)
        } else {
            registerReceiver(networkReceiver, intentFilter)
        }
    }

    open fun onNetworkChanged(isConnected: Boolean) {
        if (!isConnected) {
            appNavigator.openNoInternet(this)
        }
    }

    open fun showLoading() {
        if (::loadingDialog.isInitialized.not()) {
            loadingDialog = LoadingView.Companion.createDialogLoading(this)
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
        super.onDestroy()
        networkReceiver?.let {
            try {
                unregisterReceiver(it)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch {
            delay(250.milliseconds)
            if (enableAppOpenResume &&
                Admob.getInstance().checkCondition(this@BaseBindingActivity, Constants.RemoteKeys.resume_wb)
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
        window.setFlags(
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

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (currentApiVersion >= Build.VERSION_CODES.KITKAT && hasFocus) {
            window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY)
        }
    }

    override fun attachBaseContext(newBase: Context?) {
        super.attachBaseContext(newBase?.let {
            SystemUtil.setLocale(it)
        })
    }
}
