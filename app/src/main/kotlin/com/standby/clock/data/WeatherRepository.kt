package com.standby.clock.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.roundToInt

enum class WeatherConditionKind {
    CLEAR_DAY,
    CLEAR_NIGHT,
    PARTLY_CLOUDY,
    CLOUDY,
    FOG,
    RAIN,
    STORM
}

data class WeatherState(
    val cityName: String = "São Paulo",
    val temperatureC: Int? = null,
    val highC: Int? = null,
    val lowC: Int? = null,
    val conditionLabel: String = "Carregando clima...",
    val kind: WeatherConditionKind = WeatherConditionKind.PARTLY_CLOUDY,
    val isLoading: Boolean = false,
    val hasError: Boolean = false
)

data class WeatherCityPreset(
    val name: String,
    val lat: Double,
    val lon: Double
)

object WeatherCityPresets {
    val popular = listOf(
        WeatherCityPreset("São Paulo", -23.5505, -46.6333),
        WeatherCityPreset("Rio de Janeiro", -22.9068, -43.1729),
        WeatherCityPreset("Belo Horizonte", -19.9167, -43.9345),
        WeatherCityPreset("Curitiba", -25.4284, -49.2733),
        WeatherCityPreset("Brasília", -15.7975, -47.8919),
        WeatherCityPreset("Salvador", -12.9714, -38.5014),
        WeatherCityPreset("Porto Alegre", -30.0346, -51.2177),
        WeatherCityPreset("Fortaleza", -3.7319, -38.5267)
    )
}

/**
 * Lightweight, Play-Store-friendly live weather client powered by Open-Meteo (free, no API key).
 * Avoids sensitive background location permissions while supporting any city worldwide.
 */
class WeatherRepository {

    suspend fun fetchWeather(cityName: String, lat: Double, lon: Double): WeatherState =
        withContext(Dispatchers.IO) {
            runCatching {
                val urlStr =
                    "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                        "&current=temperature_2m,weather_code,is_day" +
                        "&daily=temperature_2m_max,temperature_2m_min" +
                        "&forecast_days=1&timezone=auto"
                val jsonText = httpGet(urlStr)
                parseWeatherJson(cityName, jsonText)
            }.getOrElse {
                WeatherState(
                    cityName = cityName,
                    conditionLabel = "Sem conexão",
                    hasError = true
                )
            }
        }

    suspend fun searchCity(query: String): WeatherCityPreset? = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext null
        runCatching {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            val urlStr = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=pt&format=json"
            val json = JSONObject(httpGet(urlStr))
            val results = json.optJSONArray("results") ?: return@runCatching null
            if (results.length() == 0) return@runCatching null
            val first = results.getJSONObject(0)
            val name = first.optString("name", trimmed)
            val admin = first.optString("admin1", "")
            val label = if (admin.isNotBlank() && !admin.equals(name, ignoreCase = true)) {
                "$name, ${admin.take(14)}"
            } else {
                name
            }
            WeatherCityPreset(
                name = label,
                lat = first.getDouble("latitude"),
                lon = first.getDouble("longitude")
            )
        }.getOrNull()
    }

    private fun httpGet(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("Accept", "application/json")
        }
        return try {
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        fun parseWeatherJson(cityName: String, jsonText: String): WeatherState {
            val root = JSONObject(jsonText)
            val current = root.getJSONObject("current")
            val temp = current.getDouble("temperature_2m").roundToInt()
            val code = current.optInt("weather_code", 0)
            val isDay = current.optInt("is_day", 1) == 1

            val daily = root.optJSONObject("daily")
            val high = daily?.optJSONArray("temperature_2m_max")?.optDouble(0)?.takeIf { !it.isNaN() }?.roundToInt()
            val low = daily?.optJSONArray("temperature_2m_min")?.optDouble(0)?.takeIf { !it.isNaN() }?.roundToInt()

            val (label, kind) = mapWmoWeatherCode(code, isDay)
            return WeatherState(
                cityName = cityName,
                temperatureC = temp,
                highC = high,
                lowC = low,
                conditionLabel = label,
                kind = kind,
                isLoading = false,
                hasError = false
            )
        }

        fun mapWmoWeatherCode(code: Int, isDay: Boolean): Pair<String, WeatherConditionKind> = when (code) {
            0 -> (if (isDay) "Céu limpo" else "Noite limpa") to
                (if (isDay) WeatherConditionKind.CLEAR_DAY else WeatherConditionKind.CLEAR_NIGHT)
            1, 2 -> "Parcialmente nublado" to WeatherConditionKind.PARTLY_CLOUDY
            3 -> "Nublado" to WeatherConditionKind.CLOUDY
            45, 48 -> "Neblina" to WeatherConditionKind.FOG
            51, 53, 55, 56, 57 -> "Garoa" to WeatherConditionKind.RAIN
            61, 63, 65, 66, 67, 80, 81, 82 -> "Chuva" to WeatherConditionKind.RAIN
            71, 73, 75, 77, 85, 86 -> "Neve" to WeatherConditionKind.CLOUDY
            95, 96, 99 -> "Tempestade" to WeatherConditionKind.STORM
            else -> "Variável" to WeatherConditionKind.PARTLY_CLOUDY
        }
    }
}
