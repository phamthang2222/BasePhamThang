# Room và Hilt đã có rule trong thư viện.

# Thời tiết: Gson đọc/ghi các lớp này bằng reflection (DTO của Open-Meteo và bản lưu đệm trong
# SharedPreferences). Giữ tên field để bản lưu từ phiên bản cũ vẫn đọc được sau khi cập nhật app.
-keep class com.phamthang.launcher.data.weather.** { *; }
-keep class com.phamthang.launcher.model.WeatherPlace { *; }
-keep class com.phamthang.launcher.model.WeatherReport { *; }
-keep class com.phamthang.launcher.model.HourlyWeather { *; }
-keep enum com.phamthang.launcher.model.WeatherCondition { *; }

# Theme từ server: Gson đọc JSON của API và bản lưu trên máy vào các lớp này bằng reflection.
-keep class com.phamthang.launcher.data.theme.** { *; }
