# Room và Hilt đã có rule trong thư viện.

# Thời tiết: Gson đọc/ghi các lớp DTO này bằng reflection (DTO của Open-Meteo và bản lưu đệm trong
# SharedPreferences). Giữ tên field để bản lưu từ phiên bản cũ vẫn đọc được sau khi cập nhật app.
-keep class com.phamthang.launcher.data.remote.weather.** { *; }
-keep enum com.phamthang.launcher.domain.model.weather.WeatherCondition { *; }

# Theme từ server: Gson đọc JSON của API và bản lưu trên máy vào các lớp này bằng reflection.
-keep class com.phamthang.launcher.data.remote.theme.** { *; }

# SharedPreferences DTOs (Weather cache, WidgetThemeRefDto, App Library & Badge configs).
-keep class com.phamthang.launcher.data.local.prefs.** { *; }
-keep enum com.phamthang.launcher.domain.model.badge.NotificationBucket { *; }
