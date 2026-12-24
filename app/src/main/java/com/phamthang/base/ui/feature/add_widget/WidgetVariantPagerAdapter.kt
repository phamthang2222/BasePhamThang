package com.phamthang.base.ui.feature.add_widget

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.recyclerview.widget.RecyclerView
import com.phamthang.base.databinding.ItemWidgetVariantBinding
import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.domain.model.home.WidgetSize
import com.phamthang.launcher.presentation.home.homewidget.HomeWidgetViews
import com.phamthang.launcher.presentation.home.homewidget.WidgetSnapshot
import kotlin.math.roundToInt

class WidgetVariantPagerAdapter : RecyclerView.Adapter<WidgetVariantPagerAdapter.VariantViewHolder>() {

    private var kind: WidgetKind = WidgetKind.WEATHER
    private var sizes: List<WidgetSize> = emptyList()
    private var snapshot: WidgetSnapshot = WidgetSnapshot()

    fun submit(kind: WidgetKind, sizes: List<WidgetSize>, snapshot: WidgetSnapshot) {
        this.kind = kind
        this.sizes = sizes
        this.snapshot = snapshot
        notifyDataSetChanged()
    }

    fun getSizeAt(position: Int): WidgetSize? = sizes.getOrNull(position)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VariantViewHolder {
        val binding = ItemWidgetVariantBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false,
        )
        return VariantViewHolder(binding)
    }

    override fun onBindViewHolder(holder: VariantViewHolder, position: Int) {
        holder.bind(kind, sizes[position], snapshot)
    }

    override fun getItemCount(): Int = sizes.size

    class VariantViewHolder(
        private val binding: ItemWidgetVariantBinding,
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(kind: WidgetKind, size: WidgetSize, snapshot: WidgetSnapshot) {
            val context = binding.root.context
            val (widthDp, heightDp) = previewDimensionsDp(size)
            val params = binding.previewContainer.layoutParams
            params.width = dpToPx(context, widthDp)
            params.height = dpToPx(context, heightDp)
            binding.previewContainer.layoutParams = params

            binding.previewContainer.removeAllViews()
            val card = HomeWidgetViews.createPreviewCard(context, kind, size, snapshot)
            binding.previewContainer.addView(
                card,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT,
                ),
            )
        }

        private fun previewDimensionsDp(size: WidgetSize): Pair<Int, Int> = when (size) {
            WidgetSize.SMALL -> SMALL_SIZE_DP to SMALL_SIZE_DP
            WidgetSize.MEDIUM -> MEDIUM_WIDTH_DP to MEDIUM_HEIGHT_DP
            WidgetSize.LARGE -> LARGE_WIDTH_DP to LARGE_HEIGHT_DP
        }

        private fun dpToPx(context: Context, dp: Int): Int =
            (dp * context.resources.displayMetrics.density).roundToInt()

        private companion object {
            const val SMALL_SIZE_DP = 156
            const val MEDIUM_WIDTH_DP = 280
            const val MEDIUM_HEIGHT_DP = 133
            const val LARGE_WIDTH_DP = 228
            const val LARGE_HEIGHT_DP = 237
        }
    }
}
