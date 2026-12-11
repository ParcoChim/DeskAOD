package com.deskaod.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

class WeatherRepository {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }
    private val hkZone = ZoneId.of("Asia/Hong_Kong")
    private val hhmm = DateTimeFormatter.ofPattern("HH:mm")

    private suspend fun fetchJson(dataType: String): JsonObject = withContext(Dispatchers.IO) {
        val url = "https://data.weather.gov.hk/weatherAPI/opendata/weather.php?dataType=$dataType&lang=tc"
        val req = Request.Builder().url(url).build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HKO HTTP ${resp.code}")
            val body = resp.body?.string() ?: throw IllegalStateException("Empty HKO response")
            json.parseToJsonElement(body).jsonObject
        }
    }

    suspend fun fetchWeather(preferredDistrict: String): WeatherState = coroutineScope {
        val rhrDeferred = async { fetchJson("rhrread") }
        val fndDeferred = async { runCatching { fetchJson("fnd") }.getOrNull() }

        val rhr = rhrDeferred.await()
        val fnd = fndDeferred.await()

        val tempList = rhr["temperature"]?.jsonObject?.get("data")?.jsonArray.orEmpty()
        val districtNames = tempList.mapNotNull { it.jsonObject["place"]?.jsonPrimitive?.contentOrNull }
            .ifEmpty { DEFAULT_HK_DISTRICTS }

        val selectedTempObj = tempList.firstOrNull {
            it.jsonObject["place"]?.jsonPrimitive?.contentOrNull == preferredDistrict
        } ?: tempList.firstOrNull {
            it.jsonObject["place"]?.jsonPrimitive?.contentOrNull == "香港天文台"
        } ?: tempList.firstOrNull()

        val resolvedDistrict = selectedTempObj?.jsonObject?.get("place")?.jsonPrimitive?.contentOrNull
            ?: preferredDistrict
        val currentTemp = selectedTempObj?.jsonObject?.get("value")?.jsonPrimitive?.intOrNull

        val humidity = rhr["humidity"]?.jsonObject?.get("data")?.jsonArray
            ?.firstOrNull()?.jsonObject?.get("value")?.jsonPrimitive?.intOrNull

        val iconCode = rhr["icon"]?.jsonArray?.firstOrNull()?.jsonPrimitive?.intOrNull ?: 60

        val warnings = mutableListOf<String>()
        val warnElem = rhr["warningMessage"]
        if (warnElem is JsonArray) {
            warnElem.forEach { w ->
                w.jsonPrimitive.contentOrNull?.takeIf { it.isNotBlank() }?.let { warnings.add(it) }
            }
        }

        val forecastRaw = fnd?.get("weatherForecast")?.jsonArray.orEmpty()
        val todayForecast = forecastRaw.firstOrNull()?.jsonObject

        val maxTemp = todayForecast?.get("forecastMaxtemp")?.jsonObject?.get("value")?.jsonPrimitive?.intOrNull
        val minTemp = todayForecast?.get("forecastMintemp")?.jsonObject?.get("value")?.jsonPrimitive?.intOrNull
        val maxRh = todayForecast?.get("forecastMaxrh")?.jsonObject?.get("value")?.jsonPrimitive?.intOrNull
        val minRh = todayForecast?.get("forecastMinrh")?.jsonObject?.get("value")?.jsonPrimitive?.intOrNull
        val psr = todayForecast?.get("PSR")?.jsonPrimitive?.contentOrNull.orEmpty()
        val windRaw = todayForecast?.get("forecastWind")?.jsonPrimitive?.contentOrNull.orEmpty()
        val windShort = windRaw.substringBefore("。").take(22)

        val forecastDays = forecastRaw.take(5).mapIndexed { index, elem ->
            val o = elem.jsonObject
            val weekRaw = o["week"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val shortWeek = when {
                index == 0 -> "今日"
                weekRaw.startsWith("星期") -> "週" + weekRaw.removePrefix("星期")
                else -> weekRaw
            }
            val dateStr = o["forecastDate"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val dateLabel = if (dateStr.length == 8) {
                "${dateStr.substring(4, 6).toIntOrNull() ?: ""}/${dateStr.substring(6, 8).toIntOrNull() ?: ""}"
            } else {
                ""
            }
            WeatherForecastDay(
                dayLabel = shortWeek,
                dateLabel = dateLabel,
                iconCode = o["ForecastIcon"]?.jsonPrimitive?.intOrNull ?: 60,
                maxTemp = o["forecastMaxtemp"]?.jsonObject?.get("value")?.jsonPrimitive?.intOrNull ?: 0,
                minTemp = o["forecastMintemp"]?.jsonObject?.get("value")?.jsonPrimitive?.intOrNull ?: 0,
                psr = o["PSR"]?.jsonPrimitive?.contentOrNull.orEmpty()
            )
        }

        WeatherState(
            district = resolvedDistrict,
            currentTemp = currentTemp,
            humidity = humidity,
            iconCode = iconCode,
            conditionText = hkoIconToDescription(iconCode),
            maxTemp = maxTemp,
            minTemp = minTemp,
            minRh = minRh,
            maxRh = maxRh,
            windSummary = windShort,
            rainProb = psr,
            warnings = warnings,
            forecastDays = forecastDays,
            availableDistricts = districtNames,
            isLoading = false,
            errorMessage = null,
            lastUpdatedText = LocalTime.now(hkZone).format(hhmm)
        )
    }

    companion object {
        fun hkoIconToEmoji(code: Int): String = when (code) {
            50 -> "☀️"
            51, 52 -> "⛅"
            53, 54 -> "🌦️"
            60, 61 -> "☁️"
            62, 63 -> "🌧️"
            64 -> "⛈️"
            65 -> "🌩️"
            70, 71, 72, 73, 74, 75 -> "🌙"
            76, 77 -> "☁️"
            80 -> "💨"
            81 -> "🌵"
            82 -> "💧"
            83, 84, 85 -> "🌫️"
            90, 91 -> "🔥"
            92, 93 -> "❄️"
            else -> "☁️"
        }

        fun hkoIconToDescription(code: Int): String = when (code) {
            50 -> "天色良好"
            51 -> "間有陽光"
            52 -> "短暫陽光"
            53 -> "間有陽光及驟雨"
            54 -> "短暫陽光有驟雨"
            60 -> "大致多雲"
            61 -> "密雲"
            62 -> "微雨"
            63 -> "有雨"
            64 -> "大雨"
            65 -> "雷暴"
            70, 71, 72, 73, 74, 75 -> "天色良好"
            76 -> "大致多雲"
            77 -> "天色大致良好"
            80 -> "大風"
            81 -> "乾燥"
            82 -> "潮濕"
            83, 84, 85 -> "有霧"
            90 -> "酷熱"
            91 -> "天氣炎熱"
            92 -> "天氣清涼"
            93 -> "天氣寒冷"
            else -> "大致多雲"
        }
    }
}
