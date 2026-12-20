package com.example.data.remote

import com.example.data.model.HourlyWeatherPoint
import com.example.data.model.WeatherSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

class WeatherRepository {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    suspend fun fetchWeather(
        cityName: String,
        latitude: Double,
        longitude: Double,
    ): Result<WeatherSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val url = String.format(
                Locale.US,
                "https://api.open-meteo.com/v1/forecast" +
                    "?latitude=%.4f&longitude=%.4f" +
                    "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m" +
                    "&hourly=temperature_2m,precipitation_probability,weather_code" +
                    "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
                    "&timezone=auto&forecast_days=2",
                latitude,
                longitude,
            )

            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("天氣服務暫時無法回應（HTTP ${response.code}）")
                }
                val body = response.body?.string()
                    ?: throw IOException("天氣資料內容為空")
                parseOpenMeteoResponse(cityName, body)
            }
        }
    }

    private fun parseOpenMeteoResponse(cityName: String, jsonString: String): WeatherSnapshot {
        val root = JSONObject(jsonString)
        val current = root.getJSONObject("current")
        val daily = root.getJSONObject("daily")
        val hourly = root.getJSONObject("hourly")

        val currentTemp = current.optDouble("temperature_2m", 0.0)
        val apparentTemp = current.optDouble("apparent_temperature", currentTemp)
        val humidity = current.optInt("relative_humidity_2m", 0)
        val windSpeed = current.optDouble("wind_speed_10m", 0.0)
        val weatherCode = current.optInt("weather_code", 0)

        val maxArr = daily.optJSONArray("temperature_2m_max")
        val minArr = daily.optJSONArray("temperature_2m_min")
        val rainArr = daily.optJSONArray("precipitation_probability_max")

        val highTemp = if (maxArr != null && maxArr.length() > 0) maxArr.optDouble(0, currentTemp) else currentTemp
        val lowTemp = if (minArr != null && minArr.length() > 0) minArr.optDouble(0, currentTemp) else currentTemp
        val rainProb = if (rainArr != null && rainArr.length() > 0) rainArr.optInt(0, 0) else 0

        val currentHourIso = current.optString("time", "")
        val hourlyTimes = hourly.optJSONArray("time")
        val hourlyTemps = hourly.optJSONArray("temperature_2m")
        val hourlyRain = hourly.optJSONArray("precipitation_probability")
        val hourlyCodes = hourly.optJSONArray("weather_code")

        val hourlyList = mutableListOf<HourlyWeatherPoint>()
        if (hourlyTimes != null && hourlyTemps != null && hourlyRain != null && hourlyCodes != null) {
            val currentHourPrefix = if (currentHourIso.length >= 13) currentHourIso.substring(0, 13) else ""
            var startIndex = 0
            if (currentHourPrefix.isNotEmpty()) {
                for (i in 0 until hourlyTimes.length()) {
                    if (hourlyTimes.optString(i).startsWith(currentHourPrefix)) {
                        startIndex = i
                        break
                    }
                }
            } else {
                startIndex = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            }

            val endIndex = (startIndex + 8).coerceAtMost(hourlyTimes.length())
            for (i in startIndex until endIndex) {
                val rawTime = hourlyTimes.optString(i)
                val label = if (i == startIndex) {
                    "現在"
                } else if (rawTime.length >= 16) {
                    rawTime.substring(11, 16)
                } else {
                    rawTime
                }
                hourlyList.add(
                    HourlyWeatherPoint(
                        timeLabel = label,
                        temperatureC = hourlyTemps.optDouble(i, currentTemp),
                        rainProbability = hourlyRain.optInt(i, 0),
                        weatherCode = hourlyCodes.optInt(i, weatherCode),
                    ),
                )
            }
        }

        val condition = mapWeatherCodeToZh(weatherCode)
        val tip = buildFriendlyTip(currentTemp, lowTemp, highTemp, rainProb, windSpeed, weatherCode)

        return WeatherSnapshot(
            cityName = cityName,
            currentTempC = currentTemp,
            apparentTempC = apparentTemp,
            highTempC = highTemp,
            lowTempC = lowTemp,
            humidityPercent = humidity,
            windSpeedKmh = windSpeed,
            rainProbabilityPercent = rainProb,
            weatherCode = weatherCode,
            conditionLabel = condition,
            friendlyTip = tip,
            hourlyForecast = hourlyList,
            updatedAtMillis = System.currentTimeMillis(),
        )
    }

    private fun buildFriendlyTip(
        current: Double,
        low: Double,
        high: Double,
        rainProb: Int,
        windKmh: Double,
        code: Int,
    ): String {
        val tips = mutableListOf<String>()
        when {
            code in 95..99 -> tips.add("今天可能有雷陣雨，出門記得帶堅固的傘，也留意路面濕滑。")
            rainProb >= 60 || code in 51..67 || code in 80..82 -> tips.add("降雨機率偏高，包包裡放一把折傘會安心很多喔。")
            rainProb in 30..59 -> tips.add("晚點可能飄點小雨，順手帶把輕便雨傘吧。")
        }

        val tempSwing = high - low
        when {
            high >= 30 -> tips.add("白天偏熱，記得多補充水分、做好防曬！")
            low <= 15 || current <= 16 -> tips.add("早晚涼涼的，多穿一件溫暖的外套或圍巾喔。")
            tempSwing >= 7 -> tips.add("今天溫差比較大，建議洋蔥式穿搭最舒服。")
            else -> tips.add("氣溫很舒適，是很適合好好享受早晨的天氣呢。")
        }

        if (windKmh >= 25) {
            tips.add("風勢稍大，騎車或散步時留意保暖。")
        }
        return tips.joinToString(" ")
    }

    companion object {
        fun mapWeatherCodeToZh(code: Int): String = when (code) {
            0 -> "晴朗無雲"
            1 -> "大致晴朗"
            2 -> "晴時多雲"
            3 -> "陰天"
            45, 48 -> "有霧"
            51, 53, 55 -> "毛毛細雨"
            56, 57 -> "凍雨"
            61 -> "小雨"
            63 -> "中雨"
            65 -> "大雨"
            66, 67 -> "冰雨"
            71, 73, 75, 77 -> "降雪"
            80, 81 -> "局部陣雨"
            82 -> "強陣雨"
            85, 86 -> "陣雪"
            95 -> "雷陣雨"
            96, 99 -> "強雷陣雨"
            else -> "多雲"
        }
    }
}
