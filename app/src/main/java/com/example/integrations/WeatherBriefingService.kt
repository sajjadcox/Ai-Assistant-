package com.example.integrations

import com.example.core.DeviceInspector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class WeatherSnapshot(
    val cityName: String,
    val temperatureC: Double,
    val feelsLikeC: Double,
    val humidityPercent: Int,
    val windKmh: Double,
    val conditionEn: String,
    val conditionBn: String,
    val sourceUrl: String,
    val fetchedAtMillis: Long = System.currentTimeMillis()
) {
    fun shortLabel(isBengali: Boolean): String {
        val cond = if (isBengali) conditionBn else conditionEn
        return "${String.format("%.0f", temperatureC)}°C • $cond"
    }
}

/**
 * Fetches live local weather using Open-Meteo (free, open-source, zero API key required).
 */
class WeatherBriefingService(
    private val deviceInspector: DeviceInspector
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun fetchCurrentWeather(
        cityName: String,
        lat: Double,
        lon: Double
    ): Result<WeatherSnapshot> = withContext(Dispatchers.IO) {
        if (!deviceInspector.checkNetworkOnline()) {
            return@withContext Result.failure(IllegalStateException("Device is offline."))
        }
        val url = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m" +
            "&timezone=auto"
        try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "ZARA-Android-Assistant/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Weather service HTTP ${resp.code}"))
                }
                val body = resp.body?.string().orEmpty()
                val json = JSONObject(body)
                val current = json.getJSONObject("current")
                val temp = current.optDouble("temperature_2m", 0.0)
                val feels = current.optDouble("apparent_temperature", temp)
                val humidity = current.optInt("relative_humidity_2m", 0)
                val wind = current.optDouble("wind_speed_10m", 0.0)
                val code = current.optInt("weather_code", 0)
                val (condEn, condBn) = decodeWmoCode(code)

                Result.success(
                    WeatherSnapshot(
                        cityName = cityName,
                        temperatureC = temp,
                        feelsLikeC = feels,
                        humidityPercent = humidity,
                        windKmh = wind,
                        conditionEn = condEn,
                        conditionBn = condBn,
                        sourceUrl = "https://open-meteo.com/"
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun decodeWmoCode(code: Int): Pair<String, String> = when (code) {
        0 -> "Clear sky" to "পরিষ্কার আকাশ"
        1, 2 -> "Partly cloudy" to "আংশিক মেঘলা"
        3 -> "Overcast" to "মেঘলা আকাশ"
        45, 48 -> "Foggy" to "কুয়াশাচ্ছন্ন"
        51, 53, 55, 56, 57 -> "Drizzle" to "গুঁড়ি গুঁড়ি বৃষ্টি"
        61, 63, 65, 66, 67 -> "Rain" to "বৃষ্টি"
        71, 73, 75, 77 -> "Snow" to "তুষারপাত"
        80, 81, 82 -> "Rain showers" to "বর্ষণ"
        95, 96, 99 -> "Thunderstorm" to "বজ্রবৃষ্টি"
        else -> "Variable weather" to "পরিবর্তনশীল আবহাওয়া"
    }
}
