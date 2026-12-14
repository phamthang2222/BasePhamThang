package com.phamthang.base.ui.feature.home

import android.util.TypedValue
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.navigation.fragment.NavHostFragment
import com.phamthang.base.R
import com.phamthang.base.ads.AdsHelper
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.databinding.ActivityHomeBinding
import com.phamthang.base.extention.clickVibrate
import com.phamthang.base.utils.Constants
import dagger.hilt.android.AndroidEntryPoint
import kotlin.math.roundToInt

@AndroidEntryPoint
class HomeActivity : BaseActivity<HomeVM, ActivityHomeBinding>() {

    private data class NavTabUi(
        val destinationId: Int,
        val iconView: ImageView,
        val labelView: TextView
    )

    private val navTabs: List<NavTabUi> by lazy {
        listOf(
            NavTabUi(R.id.homeFragment, binding.ivNavMap, binding.tvNavMap),
            NavTabUi(R.id.dailyChallengeFragment, binding.ivNavDaily, binding.tvNavDaily),
            NavTabUi(R.id.statisticFragment, binding.ivNavStats, binding.tvNavStats)
        )
    }

    override fun createViewModel(): Class<HomeVM> = HomeVM::class.java

    override fun getViewDataBinding(): ActivityHomeBinding = ActivityHomeBinding.inflate(layoutInflater)

    override fun initView() {
        enableEdgeToEdge()
        onBottomClick()

        sharePrefApp.increaseCountRatingAppear()
        if (sharePrefApp.isFirstOpenApp) sharePrefApp.isFirstOpenApp = false

        AdsHelper.loadCollapseBanner(
            this,
            this,
            Constants.AdsKey.collapse_banner,
            Constants.RemoteKeys.collapse_banner,
            binding.collapsibleBannerContainerView
        )
    }

    override fun bindViewModel() {
        val navHostFragment = supportFragmentManager.findFragmentById(R.id.fcvHome) as NavHostFragment
        val navController = navHostFragment.navController

        navController.addOnDestinationChangedListener { _, destination, _ ->
            updateBottomNavState(destination.id)
            viewModel.setNavigation(destination.id)
        }
        viewModel.selectedNav.observe(this) { destinationId ->
            if (navController.currentDestination?.id != destinationId) {
                navController.navigate(destinationId)
            }
        }
    }

    private fun updateBottomNavState(currentDestinationId: Int) {
        val isMainTab = navTabs.any { it.destinationId == currentDestinationId }
        binding.bottomNavContainer.isVisible = isMainTab
        if (!isMainTab) return

        val activeIconSizePx = dpToPx(64)
        val inactiveIconSizePx = dpToPx(24)

        navTabs.forEach { tab ->
            val isActive = tab.destinationId == currentDestinationId
            val targetSize = if (isActive) activeIconSizePx else inactiveIconSizePx
            tab.iconView.updateLayoutParams {
                width = targetSize
                height = targetSize
            }
            tab.labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, if (isActive) 16f else 12f)
            tab.labelView.alpha = if (isActive) 1f else 0.8f
        }
    }

    private fun onBottomClick() {
        binding.tabMap.clickVibrate {
            viewModel.setNavigation(R.id.homeFragment)
        }
        binding.tabDailyChallenge.clickVibrate {
            viewModel.setNavigation(R.id.dailyChallengeFragment)
        }
        binding.tabStats.clickVibrate {
            viewModel.setNavigation(R.id.statisticFragment)
        }
    }

    private fun dpToPx(dp: Int): Int =
        (dp * resources.displayMetrics.density).roundToInt()
}
