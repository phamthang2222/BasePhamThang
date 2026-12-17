package com.phamthang.launcher.ui.wallpaper

import android.graphics.Outline
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.ItemLauncherWallpaperTileBinding
import com.phamthang.launcher.databinding.ViewLauncherWallpaperPickerBinding
import com.phamthang.launcher.glass.HomeBlurController
import com.phamthang.launcher.wallpaper.WallpaperPreset
import com.phamthang.launcher.wallpaper.WallpaperPresets

/**
 * Bảng chọn hình nền dạng kính trượt lên từ dưới: ô đầu là "Chọn ảnh" (Photo Picker),
 * sau đó là các hình nền dải màu có sẵn của launcher.
 */
class WallpaperPickerPanel(
    private val root: FrameLayout,
    private val blurController: HomeBlurController,
) {
    private var binding: ViewLauncherWallpaperPickerBinding? = null

    val isShowing: Boolean get() = binding != null

    fun show(bottomInset: Int, onPreset: (WallpaperPreset) -> Unit, onPickPhoto: () -> Unit) {
        if (isShowing) return
        val context = root.context
        val view = ViewLauncherWallpaperPickerBinding.inflate(LayoutInflater.from(context), root, false)
        val flat = !blurController.blursWallpaper
        view.pickerBackdrop.tintColor = ContextCompat.getColor(
            context,
            if (flat) R.color.launcher_overlay_scrim_flat else R.color.launcher_overlay_scrim,
        )
        view.pickerBackdrop.backdropAlpha = if (flat) FLAT_BACKDROP_ALPHA else 0f
        view.pickerCard.backdropAlpha = if (flat) 1f else 0f
        (view.pickerCard.layoutParams as ViewGroup.MarginLayoutParams).bottomMargin += bottomInset
        view.root.setOnClickListener { dismiss() }

        addTile(view, nameRes = R.string.launcher_wallpaper_photo, preset = null) {
            dismiss()
            onPickPhoto()
        }
        WallpaperPresets.ALL.forEach { preset ->
            addTile(view, preset.nameRes, preset) {
                dismiss()
                onPreset(preset)
            }
        }

        root.addView(view.root)
        binding = view
        blurController.setBlurred(this, true)

        view.root.alpha = 0f
        view.root.animate().alpha(1f).setDuration(FADE_MS).start()
        view.pickerCard.translationY = root.height / SLIDE_FRACTION
        view.pickerCard.animate().translationY(0f).setDuration(SLIDE_MS)
            .setInterpolator(DecelerateInterpolator()).start()
    }

    fun dismiss() {
        val view = binding ?: return
        binding = null
        blurController.setBlurred(this, false)
        view.root.isClickable = false
        view.root.animate().alpha(0f).setDuration(FADE_MS).withEndAction { root.removeView(view.root) }.start()
    }

    private fun addTile(
        picker: ViewLauncherWallpaperPickerBinding,
        nameRes: Int,
        preset: WallpaperPreset?,
        onClick: () -> Unit,
    ) {
        val context = root.context
        val tile = ItemLauncherWallpaperTileBinding.inflate(LayoutInflater.from(context), picker.pickerItems, false)
        val radius = context.resources.getDimension(R.dimen.launcher_wallpaper_tile_radius)
        tile.tilePreview.background = if (preset != null) {
            GradientDrawable(GradientDrawable.Orientation.TL_BR, preset.colors.toIntArray()).apply {
                cornerRadius = radius
            }
        } else {
            GradientDrawable().apply {
                cornerRadius = radius
                setColor(ContextCompat.getColor(context, R.color.launcher_glass_fill))
                setStroke(
                    context.resources.getDimensionPixelSize(R.dimen.launcher_glass_stroke_width).coerceAtLeast(1),
                    ContextCompat.getColor(context, R.color.launcher_glass_stroke),
                )
            }
        }
        tile.tilePreview.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, radius)
            }
        }
        tile.tilePreview.clipToOutline = true
        tile.tileIcon.visibility = if (preset == null) View.VISIBLE else View.GONE
        tile.tileName.setText(nameRes)
        tile.root.contentDescription = context.getString(nameRes)
        tile.root.setOnClickListener { onClick() }
        picker.pickerItems.addView(tile.root)
    }

    private companion object {
        const val FADE_MS = 160L
        const val SLIDE_MS = 260L
        const val SLIDE_FRACTION = 3f
        const val FLAT_BACKDROP_ALPHA = 0.9f
    }
}
