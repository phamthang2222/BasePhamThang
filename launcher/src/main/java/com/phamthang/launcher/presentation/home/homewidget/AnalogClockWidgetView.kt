package com.phamthang.launcher.presentation.home.homewidget

import android.content.Context
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.WidgetLauncherAnalogBinding
import com.phamthang.launcher.domain.model.home.WidgetSize

/**
 * Đồng hồ kim theo Figma:
 * - Nhỏ (2x2): mặt đồng hồ kim đầy khung.
 * - Vừa (4x2): mặt đồng hồ trong khung bo bên trái, giờ số lớn + ngày gọn bên phải.
 * - Lớn (4x4): mặt đồng hồ trong khung bo ở trên, ngày gọn căn giữa phía dưới.
 */
internal class AnalogClockWidgetView(context: Context) : BaseWidgetContent(context) {

    private val binding = WidgetLauncherAnalogBinding.inflate(LayoutInflater.from(context), this, true)

    override fun onRender(snapshot: WidgetSnapshot, size: WidgetSize, sizeChanged: Boolean) {
        val now = System.currentTimeMillis()
        binding.analogFace.timeMillis = now
        binding.analogFace.contentDescription = WidgetFormat.time(context, now)

        if (sizeChanged || binding.analogRoot.tag != size) {
            binding.analogRoot.tag = size
            applyArrangement(size)
        }

        val shortDate = WidgetFormat.shortDate(now)
        when (size) {
            WidgetSize.SMALL -> Unit
            WidgetSize.MEDIUM -> {
                binding.tvAnalogTime.text = WidgetFormat.time(context, now)
                binding.tvAnalogDateMedium.text = shortDate
            }

            WidgetSize.LARGE -> {
                binding.tvAnalogDateLarge.text = shortDate
            }
        }
    }

    private fun applyArrangement(size: WidgetSize) {
        val isLarge = size == WidgetSize.LARGE
        val isMedium = size == WidgetSize.MEDIUM
        binding.analogRoot.orientation = if (isLarge) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL

        val rootPad = dp(if (size == WidgetSize.SMALL) SMALL_ROOT_PAD_DP else EXPANDED_ROOT_PAD_DP)
        binding.analogRoot.setPadding(rootPad, rootPad, rootPad, rootPad)

        val faceParams = binding.analogFaceContainer.layoutParams as LinearLayout.LayoutParams
        when (size) {
            WidgetSize.SMALL -> {
                faceParams.width = LinearLayout.LayoutParams.MATCH_PARENT
                faceParams.height = LinearLayout.LayoutParams.MATCH_PARENT
                faceParams.weight = 1f
                binding.analogFaceContainer.background = null
                binding.analogFaceContainer.setPadding(0, 0, 0, 0)
            }

            WidgetSize.MEDIUM -> {
                faceParams.width = 0
                faceParams.height = LinearLayout.LayoutParams.MATCH_PARENT
                faceParams.weight = 1f
                binding.analogFaceContainer.setBackgroundResource(R.drawable.bg_widget_analog_inner_frame)
                val innerPad = dp(INNER_FRAME_PAD_DP)
                binding.analogFaceContainer.setPadding(innerPad, innerPad, innerPad, innerPad)
            }

            WidgetSize.LARGE -> {
                faceParams.width = LinearLayout.LayoutParams.MATCH_PARENT
                faceParams.height = 0
                faceParams.weight = 1f
                binding.analogFaceContainer.setBackgroundResource(R.drawable.bg_widget_analog_inner_frame)
                val innerPad = dp(LARGE_INNER_FRAME_PAD_DP)
                binding.analogFaceContainer.setPadding(innerPad, innerPad, innerPad, innerPad)
            }
        }
        binding.analogFaceContainer.layoutParams = faceParams

        binding.analogMediumInfo.visibility = if (isMedium) View.VISIBLE else View.GONE
        binding.tvAnalogDateLarge.visibility = if (isLarge) View.VISIBLE else View.GONE
    }

    private fun dp(value: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics).toInt()

    private companion object {
        const val SMALL_ROOT_PAD_DP = 6f
        const val EXPANDED_ROOT_PAD_DP = 12f
        const val INNER_FRAME_PAD_DP = 5f
        const val LARGE_INNER_FRAME_PAD_DP = 10f
    }
}
