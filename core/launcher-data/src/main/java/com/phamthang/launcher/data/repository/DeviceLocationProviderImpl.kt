package com.phamthang.launcher.data.repository

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import javax.inject.Inject
import kotlin.coroutines.resume
import com.phamthang.launcher.domain.repository.DeviceLocationProvider

/**
 * Lấy vị trí bằng LocationManager của hệ thống (không cần Google Play Services):
 * ưu tiên vị trí đã biết gần nhất; Android 11+ nếu chưa có thì xin một lần vị trí mạng.
 * Chỉ cần quyền vị trí gần đúng (ACCESS_COARSE_LOCATION), đủ cho thời tiết theo thành phố.
 */
internal class DeviceLocationProviderImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : DeviceLocationProvider {

    private val locationManager: LocationManager?
        get() = context.getSystemService(LocationManager::class.java)

    override fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    override suspend fun currentLocation(): Pair<Double, Double>? {
        if (!hasPermission()) return null
        val manager = locationManager ?: return null
        val known = withContext(Dispatchers.IO) {
            runCatching {
                manager.getProviders(true)
                    .mapNotNull { provider -> runCatching { manager.getLastKnownLocation(provider) }.getOrNull() }
                    .maxByOrNull { it.time }
            }.getOrNull()
        }
        val location = known ?: requestFresh(manager)
        return location?.let { it.latitude to it.longitude }
    }

    /** Xin vị trí mới một lần; null nếu máy cũ, tắt vị trí hoặc chờ quá lâu. */
    @SuppressLint("MissingPermission")
    private suspend fun requestFresh(manager: LocationManager): Location? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val provider = when {
            manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                manager.isProviderEnabled(LocationManager.FUSED_PROVIDER) -> LocationManager.FUSED_PROVIDER
            else -> return null
        }
        return withTimeoutOrNull(FRESH_LOCATION_TIMEOUT_MS) {
            suspendCancellableCoroutine<Location?> { continuation ->
                val signal = CancellationSignal()
                continuation.invokeOnCancellation { signal.cancel() }
                runCatching {
                    manager.getCurrentLocation(provider, signal, ContextCompat.getMainExecutor(context)) { location ->
                        if (continuation.isActive) continuation.resume(location)
                    }
                }.onFailure { if (continuation.isActive) continuation.resume(null) }
            }
        }
    }

    override suspend fun placeName(latitude: Double, longitude: Double): String? = withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) return@withContext null
        runCatching {
            @Suppress("DEPRECATION")
            val address = Geocoder(context, Locale.getDefault()).getFromLocation(latitude, longitude, 1)?.firstOrNull()
            address?.locality ?: address?.subAdminArea ?: address?.adminArea
        }.getOrNull()
    }

    private companion object {
        const val FRESH_LOCATION_TIMEOUT_MS = 10_000L
    }
}
