package com.phamthang.base.ui.feature.theme

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import com.phamthang.base.R
import com.phamthang.base.databinding.ViewThemeAppliedToastBinding

/** Shows a floating blue-gradient "Applied" banner inside an [Activity] root view. */
class ThemeToastHelper(private val activity: Activity) {

    private val handler = Handler(Looper.getMainLooper())
    private var currentBanner: View? = null
    private val dismissRunnable = Runnable { dismiss() }

    fun showApplied(message: String = activity.getString(R.string.theme_applied)) {
        dismiss()
        val decorRoot = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        val toastBinding = ViewThemeAppliedToastBinding.inflate(
            LayoutInflater.from(activity),
            decorRoot,
            false
        )
        toastBinding.tvToastMessage.text = message
        toastBinding.ivToastClose.setOnClickListener { dismiss() }

        val bottomMargin = (80f * activity.resources.displayMetrics.density).toInt()
        val params = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        ).apply {
            this.bottomMargin = bottomMargin
        }

        val bannerView = toastBinding.root
        bannerView.alpha = 0f
        bannerView.translationY = -24f
        decorRoot.addView(bannerView, params)
        currentBanner = bannerView

        bannerView.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(220L)
            .start()

        handler.postDelayed(dismissRunnable, AUTO_DISMISS_MS)
    }

    fun dismiss() {
        handler.removeCallbacks(dismissRunnable)
        val banner = currentBanner ?: return
        currentBanner = null
        banner.animate().cancel()
        (banner.parent as? ViewGroup)?.removeView(banner)
    }

    companion object {
        private const val AUTO_DISMISS_MS = 2500L
    }
}
