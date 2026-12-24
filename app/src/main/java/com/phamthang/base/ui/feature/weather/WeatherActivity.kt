package com.phamthang.base.ui.feature.weather

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.drawable.Drawable
import android.net.Uri
import android.provider.Settings
import android.util.Log
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target
import com.phamthang.base.R
import com.phamthang.base.base.BaseActivity
import com.phamthang.base.databinding.ActivityWeatherBinding
import com.phamthang.base.databinding.IncludeWeatherAqiItemBinding
import com.phamthang.base.databinding.IncludeWeatherMetricCardBinding
import com.phamthang.base.extention.tap
import com.phamthang.launcher.domain.model.weather.AirQualityReport
import com.phamthang.launcher.domain.model.weather.WeatherCondition
import com.phamthang.launcher.domain.model.weather.WeatherDetailReport
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

@AndroidEntryPoint
class WeatherActivity : BaseActivity<WeatherVM, ActivityWeatherBinding>() {

    private val hourlyAdapter = WeatherHourlyAdapter()
    private val dailyAdapter = WeatherDailyAdapter()
    private var hasRequestedPermissionOnce = false
    private var loadedHeroBgUrl: String? = null

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        viewModel.onPermissionResult(granted)
    }

    override fun createViewModel(): Class<WeatherVM> = WeatherVM::class.java

    override fun getViewDataBinding(): ActivityWeatherBinding =
        ActivityWeatherBinding.inflate(layoutInflater)

    override fun initView() {
        applySystemBarInsets()
        setupRecyclerViews()
        setupListeners()
        if (!hasLocationPermission()) {
            requestLocationPermission()
        } else {
            viewModel.checkPermissionAndLoad()
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.checkPermissionAndLoad()
    }

    override fun bindViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    renderState(state)
                }
            }
        }
    }

    private fun applySystemBarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootLayout) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(top = systemBars.top, bottom = systemBars.bottom)
            insets
        }
    }

    private fun setupRecyclerViews() {
        binding.rvHourly.apply {
            layoutManager = LinearLayoutManager(this@WeatherActivity, LinearLayoutManager.HORIZONTAL, false)
            adapter = hourlyAdapter
        }
        binding.rvDaily.apply {
            layoutManager = LinearLayoutManager(this@WeatherActivity)
            adapter = dailyAdapter
        }
    }

    private fun setupListeners() {
        binding.swipeRefresh.setOnRefreshListener {
            if (hasLocationPermission()) {
                viewModel.refresh(force = true)
            } else {
                binding.swipeRefresh.isRefreshing = false
                handlePermissionRequestOrSettings()
            }
        }
        binding.layoutHeroLocation.tap {
            if (!hasLocationPermission()) {
                handlePermissionRequestOrSettings()
            }
        }
    }

    private fun hasLocationPermission(): Boolean {
        val fineGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fineGranted || coarseGranted
    }

    private fun requestLocationPermission() {
        hasRequestedPermissionOnce = true
        locationPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        )
    }

    private fun handlePermissionRequestOrSettings() {
        val shouldShowRationale =
            shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_COARSE_LOCATION) ||
                shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)
        if (!hasRequestedPermissionOnce || shouldShowRationale) {
            requestLocationPermission()
        } else {
            openAppSettings()
        }
    }

    private fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null)
        )
        startActivity(intent)
    }

    private fun renderState(state: WeatherUiState) {
        binding.swipeRefresh.isRefreshing = state.isLoading
        updateHeroBackground(state.heroBackgroundUrl)
        val placeholder = getString(R.string.weather_placeholder)
        val report = state.report

        if (!state.hasLocationPermission || report == null) {
            renderEmptyState(state.hasLocationPermission, placeholder)
            return
        }

        renderReport(report, placeholder)
    }

    private fun updateHeroBackground(url: String?) {
        Log.d(TAG_HERO_BG, "updateHeroBackground url=$url w=${binding.ivHeroBackground.width} h=${binding.ivHeroBackground.height} vis=${binding.ivHeroBackground.visibility}")
        if (url.isNullOrBlank()) {
            loadedHeroBgUrl = null
            Glide.with(this).clear(binding.ivHeroBackground)
            showFallbackHeroBackground()
            return
        }
        if (url == loadedHeroBgUrl && binding.ivHeroBackground.isVisible) {
            Log.d(TAG_HERO_BG, "skip already loaded url=$url")
            return
        }
        loadedHeroBgUrl = url
        Glide.with(this)
            .load(url)
            .centerCrop()
            .transition(DrawableTransitionOptions.withCrossFade())
            .listener(object : RequestListener<Drawable> {
                override fun onLoadFailed(
                    e: GlideException?,
                    model: Any?,
                    target: Target<Drawable>,
                    isFirstResource: Boolean,
                ): Boolean {
                    Log.e(TAG_HERO_BG, "Glide onLoadFailed url=$url", e)
                    e?.logRootCauses(TAG_HERO_BG)
                    showFallbackHeroBackground()
                    return false
                }

                override fun onResourceReady(
                    resource: Drawable,
                    model: Any,
                    target: Target<Drawable>?,
                    dataSource: DataSource,
                    isFirstResource: Boolean,
                ): Boolean {
                    Log.d(TAG_HERO_BG, "Glide onResourceReady url=$url source=$dataSource")
                    binding.ivHeroBackground.visibility = View.VISIBLE
                    return false
                }
            })
            .into(binding.ivHeroBackground)
    }

    private fun showFallbackHeroBackground() {
        binding.ivHeroBackground.visibility = View.INVISIBLE
    }

    private companion object {
        const val TAG_HERO_BG = "WeatherHeroBg"
    }

    private fun renderEmptyState(hasPermission: Boolean, placeholder: String) {
        binding.tvLocation.text = if (hasPermission) {
            getString(R.string.weather_location_unknown)
        } else {
            getString(R.string.weather_tap_enable_location)
        }
        binding.tvTemp.text = placeholder
        binding.ivHeroCondition.setImageResource(R.drawable.ic_weather_partly_cloudy)
        binding.tvCondition.text = placeholder
        binding.tvHighLow.text = getString(R.string.weather_high_low_format, placeholder, placeholder)
        binding.tvHourlySummary.text = if (hasPermission) {
            placeholder
        } else {
            getString(R.string.weather_hourly_summary_empty)
        }

        hourlyAdapter.submitList(emptyList())
        dailyAdapter.submitList(emptyList())

        renderAqi(null, placeholder)
        renderMetrics(null, placeholder)
    }

    private fun renderReport(report: WeatherDetailReport, placeholder: String) {
        binding.tvLocation.text = report.placeName ?: getString(R.string.weather_location_unknown)
        binding.tvTemp.text = getString(R.string.weather_temp_format, report.temperature)
        binding.ivHeroCondition.setImageResource(
            if (report.condition == WeatherCondition.CLEAR) R.drawable.ic_weather_sunny
            else R.drawable.ic_weather_partly_cloudy
        )
        binding.tvCondition.text = report.conditionLabel
        val highStr = getString(R.string.weather_temp_format, report.high)
        val lowStr = getString(R.string.weather_temp_format, report.low)
        binding.tvHighLow.text = getString(R.string.weather_high_low_format, highStr, lowStr)

        binding.tvHourlySummary.text = report.conditionLabel
        hourlyAdapter.utcOffsetSeconds = report.utcOffsetSeconds
        hourlyAdapter.submitList(report.hourly)
        dailyAdapter.submitList(report.daily)

        renderAqi(report.airQuality, placeholder)
        renderMetrics(report, placeholder)
    }

    private fun renderAqi(aqi: AirQualityReport?, placeholder: String) {
        val usAqi = aqi?.usAqi
        binding.tvAqiTitle.text = getString(
            R.string.weather_aqi_format,
            usAqi?.toString() ?: placeholder
        )
        if (usAqi != null) {
            binding.viewAqiDot.isVisible = true
            binding.layoutAqiBar.post {
                val maxTravel = (binding.layoutAqiBar.width - binding.viewAqiDot.width)
                    .coerceAtLeast(0)
                val fraction = (usAqi.coerceIn(0, 300) / 300f)
                binding.viewAqiDot.translationX = maxTravel * fraction
            }
        } else {
            binding.viewAqiDot.isVisible = false
        }

        bindAqiItem(binding.aqiPm25, R.string.weather_pm25, aqi?.pm25, 12.0, 35.4, 55.4, placeholder)
        bindAqiItem(binding.aqiPm10, R.string.weather_pm10, aqi?.pm10, 54.0, 154.0, 254.0, placeholder)
        bindAqiItem(binding.aqiO3, R.string.weather_o3, aqi?.ozone, 100.0, 160.0, 240.0, placeholder)
        bindAqiItem(binding.aqiSo2, R.string.weather_so2, aqi?.sulphurDioxide, 40.0, 80.0, 185.0, placeholder)
        bindAqiItem(binding.aqiCo, R.string.weather_co, aqi?.carbonMonoxide, 4400.0, 9400.0, 12400.0, placeholder)
        bindAqiItem(binding.aqiNo2, R.string.weather_no2, aqi?.nitrogenDioxide, 53.0, 100.0, 360.0, placeholder)
    }

    private fun bindAqiItem(
        itemBinding: IncludeWeatherAqiItemBinding,
        @StringRes labelRes: Int,
        value: Double?,
        goodThreshold: Double,
        moderateThreshold: Double,
        sensitiveThreshold: Double,
        placeholder: String
    ) {
        itemBinding.tvLabel.setText(labelRes)
        itemBinding.tvValue.text = value?.let { formatDecimal(it) } ?: placeholder
        @ColorRes val barColorRes = when {
            value == null -> R.color.color_E8E8E8
            value <= goodThreshold -> R.color.color_009966
            value <= moderateThreshold -> R.color.color_FFDE33
            value <= sensitiveThreshold -> R.color.color_FF9933
            else -> R.color.color_FA4838
        }
        itemBinding.viewBar.backgroundTintList = ColorStateList.valueOf(
            ContextCompat.getColor(this, barColorRes)
        )
    }

    private fun renderMetrics(report: WeatherDetailReport?, placeholder: String) {
        val uvValue = report?.uvIndex
        bindMetricCard(
            binding.metricUv,
            R.drawable.ic_weather_uv,
            R.string.weather_uv,
            uvValue?.roundToInt()?.toString() ?: placeholder,
            uvValue?.let { getUvLevelLabel(it) }
        )

        val pressureValue = report?.surfacePressureHpa?.let {
            getString(R.string.weather_unit_hpa, it.roundToInt())
        } ?: placeholder
        bindMetricCard(
            binding.metricPressure,
            R.drawable.ic_weather_pressure,
            R.string.weather_pressure,
            pressureValue
        )

        val humidityValue = report?.relativeHumidityPercent?.let {
            getString(R.string.weather_percent_format, it)
        } ?: placeholder
        bindMetricCard(
            binding.metricHumidity,
            R.drawable.ic_weather_humidity,
            R.string.weather_humidity,
            humidityValue
        )

        val rainRateValue = report?.rainMmPerHour?.let {
            getString(R.string.weather_unit_mm_h, formatDecimal(it))
        } ?: placeholder
        bindMetricCard(
            binding.metricRainRate,
            R.drawable.ic_weather_rain_rate,
            R.string.weather_rain_rate,
            rainRateValue
        )

        val visibilityValue = report?.visibilityMeters?.let { meters ->
            getString(R.string.weather_unit_km, formatDecimal(meters / 1000.0))
        } ?: placeholder
        bindMetricCard(
            binding.metricVisibility,
            R.drawable.ic_weather_visibility,
            R.string.weather_visibility,
            visibilityValue
        )

        val precipValue = report?.precipitationMm?.let {
            getString(R.string.weather_unit_mm, formatDecimal(it))
        } ?: placeholder
        bindMetricCard(
            binding.metricPrecipitation,
            R.drawable.ic_weather_precipitation,
            R.string.weather_precipitation,
            precipValue
        )

        binding.tvWindSpeed.text = report?.windSpeedKmh?.let {
            getString(R.string.weather_unit_kmh, formatDecimal(it))
        } ?: placeholder
        binding.tvWindGusts.text = report?.windGustsKmh?.let {
            getString(R.string.weather_unit_kmh, formatDecimal(it))
        } ?: placeholder
        binding.tvWindDirection.text = report?.windDirectionCompass ?: placeholder

        val realFeelValue = report?.apparentTemperature?.let {
            getString(R.string.weather_temp_format, it)
        } ?: placeholder
        bindMetricCard(
            binding.metricRealFeel,
            R.drawable.ic_weather_real_feel,
            R.string.weather_real_feel,
            realFeelValue
        )

        val sunsetValue = report?.sunsetMillis?.let {
            formatTime(it, report.utcOffsetSeconds)
        } ?: placeholder
        val sunriseText = report?.sunriseMillis?.let {
            getString(R.string.weather_sunrise_at, formatTime(it, report.utcOffsetSeconds))
        } ?: getString(R.string.weather_sunrise_at, placeholder)
        bindMetricCard(
            binding.metricSunset,
            R.drawable.ic_weather_sunset,
            R.string.weather_sunset,
            sunsetValue,
            sunriseText
        )

        val cloudCoverValue = report?.cloudCoverPercent?.let {
            getString(R.string.weather_percent_format, it)
        } ?: placeholder
        bindMetricCard(
            binding.metricCloudCover,
            R.drawable.ic_weather_cloud_cover,
            R.string.weather_cloud_cover,
            cloudCoverValue
        )

        val dewPointValue = report?.dewPointCelsius?.let {
            getString(R.string.weather_temp_format, it.roundToInt())
        } ?: placeholder
        bindMetricCard(
            binding.metricDewPoint,
            R.drawable.ic_weather_dew_point,
            R.string.weather_dew_point,
            dewPointValue
        )
    }

    private fun bindMetricCard(
        cardBinding: IncludeWeatherMetricCardBinding,
        @DrawableRes iconRes: Int,
        @StringRes titleRes: Int,
        valueText: String,
        subtitleText: String? = null
    ) {
        cardBinding.ivIcon.setImageResource(iconRes)
        cardBinding.tvTitle.setText(titleRes)
        cardBinding.tvValue.text = valueText
        if (subtitleText != null) {
            cardBinding.tvSubtitle.isVisible = true
            cardBinding.tvSubtitle.text = subtitleText
        } else {
            cardBinding.tvSubtitle.visibility = View.GONE
        }
    }

    private fun getUvLevelLabel(uv: Double): String {
        @StringRes val resId = when {
            uv < 3.0 -> R.string.weather_uv_low
            uv < 6.0 -> R.string.weather_uv_moderate
            uv < 8.0 -> R.string.weather_uv_high
            uv < 11.0 -> R.string.weather_uv_very_high
            else -> R.string.weather_uv_extreme
        }
        return getString(resId)
    }

    private fun formatTime(timeMillis: Long, utcOffsetSeconds: Int?): String {
        val formatter = SimpleDateFormat("HH:mm", Locale.getDefault()).apply {
            utcOffsetSeconds?.let { offset ->
                timeZone = TimeZone.getTimeZone("UTC").apply {
                    rawOffset = offset * 1000
                }
            }
        }
        return formatter.format(Date(timeMillis))
    }

    private fun formatDecimal(value: Double): String {
        val rounded = (value * 10.0).roundToInt() / 10.0
        return if (rounded % 1.0 == 0.0) {
            rounded.toInt().toString()
        } else {
            rounded.toString()
        }
    }
}
