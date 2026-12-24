package com.phamthang.launcher.presentation.home.controller

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.core.content.ContextCompat
import com.phamthang.launcher.presentation.home.homewidget.BatteryInfo
import java.util.Calendar

/**
 * Lắng nghe các thay đổi của hệ thống mà màn Home cần vẽ theo: ngày, giờ, múi giờ và pin.
 * Chỉ đăng ký khi launcher đang hiện ([start] ở onStart, [stop] ở onStop) để không tốn pin khi ở app khác.
 */
internal class SystemEventMonitor(
    private val context: Context,
    private val listener: Listener,
) {

    /** Màn Home nhận thay đổi qua đây; mọi hàm chạy trên luồng chính. */
    interface Listener {
        /** Sang ngày mới, hoặc người dùng chỉnh giờ/múi giờ: icon Lịch có thể phải vẽ lại. */
        fun onDateChanged()

        /**
         * Sang phút mới, hoặc vừa chỉnh giờ/múi giờ: vẽ lại đồng hồ.
         * [shouldReloadData] = true khi cũng nên tải lại lịch và thời tiết.
         */
        fun onTimeChanged(shouldReloadData: Boolean)

        /** Phần trăm pin hoặc trạng thái sạc thay đổi. */
        fun onBatteryChanged(battery: BatteryInfo)
    }

    private val dateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = listener.onDateChanged()
    }

    private val timeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val minute = Calendar.getInstance().get(Calendar.MINUTE)
            val clockAdjusted = intent.action != Intent.ACTION_TIME_TICK
            listener.onTimeChanged(shouldReloadData = clockAdjusted || minute % DATA_REFRESH_MINUTES == 0)
        }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = listener.onBatteryChanged(readBattery(intent))
    }

    /** Bắt đầu lắng nghe; mức pin hiện tại được báo ngay. */
    fun start() {
        register(dateReceiver, Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED)
        register(timeReceiver, Intent.ACTION_TIME_TICK, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED)
        // ACTION_BATTERY_CHANGED là broadcast "dính": đăng ký xong nhận ngay giá trị hiện tại.
        register(batteryReceiver, Intent.ACTION_BATTERY_CHANGED)?.let { listener.onBatteryChanged(readBattery(it)) }
    }

    /** Ngừng lắng nghe. */
    fun stop() {
        listOf(dateReceiver, timeReceiver, batteryReceiver).forEach { receiver ->
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    private fun register(receiver: BroadcastReceiver, vararg actions: String): Intent? {
        val filter = IntentFilter().apply { actions.forEach { addAction(it) } }
        return ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    /** Đổi intent pin của hệ thống sang phần trăm (0–100, -1 nếu không rõ) và trạng thái sạc. */
    private fun readBattery(intent: Intent): BatteryInfo {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        return BatteryInfo(
            level = if (level >= 0 && scale > 0) level * PERCENT / scale else -1,
            charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL,
            isFull = status == BatteryManager.BATTERY_STATUS_FULL,
        )
    }

    private companion object {
        /** Tải lại lịch (và thời tiết nếu đã cũ) mỗi 15 phút khi đang ở màn Home. */
        const val DATA_REFRESH_MINUTES = 15
        const val PERCENT = 100
    }
}
