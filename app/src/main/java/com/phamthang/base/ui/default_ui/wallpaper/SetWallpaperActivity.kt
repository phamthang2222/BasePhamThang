package com.phamthang.base.ui.default_ui.wallpaper

import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Toast
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.phamthang.base.R
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.databinding.ActivitySetWallpaperBinding
import com.phamthang.base.databinding.ItemSetupWallpaperBinding
import com.phamthang.base.extention.collectLifecycleFlow
import com.phamthang.base.extention.tap
import com.phamthang.base.ui.default_ui.setup.SetupActivity
import com.phamthang.launcher.wallpaper.WallpaperPreset
import dagger.hilt.android.AndroidEntryPoint
import kotlin.math.abs
import kotlin.math.min

/**
 * Màn "Select wallpaper" trong luồng cài đặt lần đầu (sau Permission, trước Setup "Hello"),
 * theo Figma APP92: carousel thẻ hình nền, thẻ giữa có viền xanh, chấm chỉ trang, nút "Set Wallpaper".
 * Không có nút bỏ qua; hình nền được đặt cho cả Màn hình chính và màn khóa.
 */
@AndroidEntryPoint
class SetWallpaperActivity : BaseActivity<SetWallpaperViewModel, ActivitySetWallpaperBinding>() {

    private val dots = mutableListOf<View>()

    override fun createViewModel(): Class<SetWallpaperViewModel> = SetWallpaperViewModel::class.java

    override fun getViewDataBinding(): ActivitySetWallpaperBinding =
        ActivitySetWallpaperBinding.inflate(layoutInflater)

    override fun initView() {
        val presets = viewModel.uiState.value.presets
        setupCarousel(presets)
        setupDots(presets.size)
        binding.btnSetWallpaper.tap {
            viewModel.apply(binding.root.width, binding.root.height)
        }
    }

    override fun bindViewModel() {
        collectLifecycleFlow(viewModel.uiState) { render(it) }
        collectLifecycleFlow(viewModel.events) { event ->
            when (event) {
                SetWallpaperEvent.Applied -> {
                    showActivity(SetupActivity::class.java, null)
                    finishAffinity()
                }
                SetWallpaperEvent.Failed ->
                    Toast.makeText(this, R.string.setup_wallpaper_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun setupCarousel(presets: List<WallpaperPreset>) {
        val res = resources
        val cardWidth = res.getDimension(R.dimen.setup_card_width)
        val inset = res.getDimension(R.dimen.setup_card_inset)
        val gap = res.getDimension(R.dimen.setup_card_gap)
        val imageWidth = cardWidth - 2 * inset
        // Thẻ bên cạnh: ảnh 174.5dp (Figma) trên ảnh 200dp của thẻ giữa.
        val sideScale = SIDE_IMAGE_WIDTH_DP * res.displayMetrics.density / imageWidth
        // Khoảng cách tâm giữa thẻ giữa và thẻ bên: nửa thẻ giữa + 8dp + nửa ảnh thẻ bên.
        val centerDistance = cardWidth / 2 + gap + imageWidth * sideScale / 2
        val pull = cardWidth - centerDistance

        binding.vpWallpapers.apply {
            adapter = WallpaperCardAdapter(presets) { position -> currentItem = position }
            offscreenPageLimit = 2
            (getChildAt(0) as? RecyclerView)?.apply {
                clipToPadding = false
                overScrollMode = View.OVER_SCROLL_NEVER
            }
            // ViewPager2 bắt trang phải match_parent: đệm hai bên để mỗi trang rộng đúng 213dp
            // và thẻ bên cạnh lộ ra trong phần đệm.
            post {
                val side = ((width - cardWidth) / 2).toInt().coerceAtLeast(0)
                (getChildAt(0) as? RecyclerView)?.setPadding(side, 0, side, 0)
            }
            setPageTransformer { page, position ->
                val distance = min(1f, abs(position))
                val scale = 1f - (1f - sideScale) * distance
                page.scaleX = scale
                page.scaleY = scale
                page.translationX = -pull * position
                page.findViewById<View>(R.id.cardSelection)?.alpha = 1f - distance
                page.findViewById<View>(R.id.cardOverlay)?.alpha = distance
            }
            registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
                override fun onPageSelected(position: Int) = viewModel.select(position)
            })
        }
    }

    private fun setupDots(count: Int) {
        val res = resources
        val size = res.getDimensionPixelSize(R.dimen.setup_dot_size)
        val gap = res.getDimensionPixelSize(R.dimen.setup_dot_gap)
        repeat(count) { index ->
            val dot = View(this)
            dot.layoutParams = LinearLayout.LayoutParams(size, size).apply {
                if (index > 0) marginStart = gap
            }
            binding.layoutDots.addView(dot)
            dots += dot
        }
    }

    private fun render(state: SetWallpaperUiState) {
        if (binding.vpWallpapers.currentItem != state.selectedIndex) {
            binding.vpWallpapers.setCurrentItem(state.selectedIndex, false)
        }
        val size = resources.getDimensionPixelSize(R.dimen.setup_dot_size)
        val activeWidth = resources.getDimensionPixelSize(R.dimen.setup_dot_active_width)
        dots.forEachIndexed { index, dot ->
            val active = index == state.selectedIndex
            dot.setBackgroundResource(if (active) R.drawable.bg_setup_dot_active else R.drawable.bg_setup_dot_inactive)
            val params = dot.layoutParams
            val width = if (active) activeWidth else size
            if (params.width != width) {
                params.width = width
                dot.layoutParams = params
            }
        }
        binding.btnSetWallpaper.isEnabled = !state.isApplying
        binding.btnSetWallpaper.alpha = if (state.isApplying) APPLYING_ALPHA else 1f
        binding.btnSetWallpaper.setText(
            if (state.isApplying) R.string.setup_wallpaper_applying else R.string.setup_wallpaper_apply
        )
    }

    /** Thẻ hình nền trong carousel; bấm vào thẻ bên cạnh thì cuộn tới thẻ đó. */
    private class WallpaperCardAdapter(
        private val presets: List<WallpaperPreset>,
        private val onClick: (Int) -> Unit,
    ) : RecyclerView.Adapter<WallpaperCardAdapter.Holder>() {

        class Holder(val binding: ItemSetupWallpaperBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val binding = ItemSetupWallpaperBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            binding.cardImageFrame.clipToOutline = true
            return Holder(binding)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val preset = presets[position]
            holder.binding.cardImage.setImageDrawable(
                GradientDrawable(GradientDrawable.Orientation.TL_BR, preset.colors.toIntArray())
            )
            holder.binding.root.contentDescription = holder.itemView.context.getString(preset.nameRes)
            holder.binding.root.setOnClickListener {
                val index = holder.bindingAdapterPosition
                if (index != RecyclerView.NO_POSITION) onClick(index)
            }
        }

        override fun getItemCount(): Int = presets.size
    }

    private companion object {
        const val APPLYING_ALPHA = 0.6f
        const val SIDE_IMAGE_WIDTH_DP = 174.5f
    }
}
