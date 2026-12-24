package com.phamthang.launcher.presentation.home.homewidget

import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Drawable
import android.util.LruCache
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.content.res.AppCompatResources
import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.WidgetLauncherAppSuggestionsBinding
import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.domain.model.home.WidgetSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Widget Gợi ý ứng dụng: nền trắng bo góc 24dp, tối đa 4 ứng dụng.
 * Cỡ Nhỏ (2x2): lưới 2x2 chỉ icon; cỡ Vừa (4x2): hàng ngang 1x4 kèm tên ứng dụng.
 */
internal class AppSuggestionsWidgetView(context: Context) : BaseWidgetContent(context) {

    private val binding = WidgetLauncherAppSuggestionsBinding.inflate(LayoutInflater.from(context), this, true)
    private val slots = listOf(
        AppSlot(binding.slot0, binding.ivApp0, binding.tvApp0),
        AppSlot(binding.slot1, binding.ivApp1, binding.tvApp1),
        AppSlot(binding.slot2, binding.ivApp2, binding.tvApp2),
        AppSlot(binding.slot3, binding.ivApp3, binding.tvApp3),
    )
    private val iconJobs = arrayOfNulls<Job>(MAX_APPS)
    private var scope: CoroutineScope? = null

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (scope == null) {
            scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
        }
    }

    override fun onDetachedFromWindow() {
        iconJobs.forEach { it?.cancel() }
        scope?.cancel()
        scope = null
        super.onDetachedFromWindow()
    }

    override fun onRender(snapshot: WidgetSnapshot, size: WidgetSize, sizeChanged: Boolean) {
        contentDescription = context.getString(R.string.launcher_widget_app_suggestions)
        val medium = size != WidgetSize.SMALL
        if (sizeChanged || (binding.suggestionsRowBottom.visibility == View.VISIBLE) == medium) {
            applyArrangement(medium)
        }

        val apps = snapshot.suggestedApps.take(MAX_APPS)
        val onLaunch = snapshot.onLaunchApp
        slots.forEachIndexed { index, slot ->
            val app = apps.getOrNull(index)
            if (app == null) {
                iconJobs[index]?.cancel()
                slot.container.visibility = View.INVISIBLE
                slot.container.setOnClickListener(null)
                slot.container.isClickable = false
                slot.icon.setImageDrawable(null)
                slot.icon.tag = null
                return@forEachIndexed
            }

            slot.container.visibility = View.VISIBLE
            slot.label.text = app.label
            slot.label.visibility = if (medium) View.VISIBLE else View.GONE
            slot.icon.contentDescription = app.label

            if (onLaunch != null) {
                slot.container.isClickable = true
                slot.container.setOnClickListener { onLaunch(app, slot.icon) }
            } else {
                slot.container.setOnClickListener(null)
                slot.container.isClickable = false
            }

            val bindIcon = snapshot.bindIcon
            if (snapshot.hasIconPack && bindIcon != null) {
                // Bỏ tag để khi quay về icon gốc thì icon được gắn lại.
                iconJobs[index]?.cancel()
                slot.icon.tag = null
                bindIcon(slot.icon, app)
            } else {
                bindAppIcon(index, slot.icon, app)
            }
        }
    }

    private fun applyArrangement(medium: Boolean) {
        val topRow = binding.suggestionsRowTop
        val bottomRow = binding.suggestionsRowBottom
        val slot2 = binding.slot2
        val slot3 = binding.slot3
        if (medium) {
            (slot2.parent as? ViewGroup)?.removeView(slot2)
            (slot3.parent as? ViewGroup)?.removeView(slot3)
            if (slot2.parent == null) topRow.addView(slot2)
            if (slot3.parent == null) topRow.addView(slot3)
            bottomRow.visibility = View.GONE
        } else {
            (slot2.parent as? ViewGroup)?.removeView(slot2)
            (slot3.parent as? ViewGroup)?.removeView(slot3)
            if (slot2.parent == null) bottomRow.addView(slot2)
            if (slot3.parent == null) bottomRow.addView(slot3)
            bottomRow.visibility = View.VISIBLE
        }
    }

    private fun bindAppIcon(index: Int, imageView: ImageView, app: LauncherApp) {
        val cached = iconCache.get(app.key)
        if (cached != null) {
            imageView.tag = app.key
            imageView.setImageDrawable(cached)
            return
        }
        if (imageView.tag == app.key && imageView.drawable != null) return
        imageView.tag = app.key
        iconJobs[index]?.cancel()
        val activeScope = scope ?: CoroutineScope(Dispatchers.Main + SupervisorJob()).also { scope = it }
        iconJobs[index] = activeScope.launch {
            val drawable = withContext(Dispatchers.IO) { loadIconDrawable(app) }
            if (imageView.tag == app.key) {
                imageView.setImageDrawable(drawable)
            }
        }
    }

    private fun loadIconDrawable(app: LauncherApp): Drawable? {
        val pm = context.packageManager
        val drawable = runCatching {
            pm.getActivityIcon(ComponentName(app.packageName, app.activityName))
        }.getOrElse {
            runCatching { pm.getApplicationIcon(app.packageName) }.getOrNull()
        } ?: AppCompatResources.getDrawable(context, android.R.drawable.sym_def_app_icon)
        if (drawable != null) iconCache.put(app.key, drawable)
        return drawable
    }

    private data class AppSlot(
        val container: LinearLayout,
        val icon: ImageView,
        val label: TextView,
    )

    private companion object {
        const val MAX_APPS = 4
        val iconCache = LruCache<String, Drawable>(32)
    }
}
