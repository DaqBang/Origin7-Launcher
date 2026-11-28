package com.ketick.origin

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

// ---------- Cuaca (Open-Meteo, tanpa API key) ----------

data class Hour(val time: String, val temp: Int, val code: Int)

data class WxData(
    val temp: Int,
    val code: Int,
    val humidity: Int,
    val wind: Int,
    val max: Int,
    val min: Int,
    val hourly: List<Hour>,
)

object Weather {
    var data by mutableStateOf<WxData?>(null)
        private set

    suspend fun refresh() {
        val d = withContext(Dispatchers.IO) {
            runCatching {
                val url = URL(
                    "https://api.open-meteo.com/v1/forecast?latitude=${Store.lat}&longitude=${Store.lon}" +
                        "&current=temperature_2m,weather_code,relative_humidity_2m,wind_speed_10m" +
                        "&hourly=temperature_2m,weather_code&daily=temperature_2m_max,temperature_2m_min" +
                        "&forecast_days=1&forecast_hours=6&timezone=auto",
                )
                val conn = url.openConnection() as HttpURLConnection
                conn.connectTimeout = 8000
                conn.readTimeout = 8000
                try {
                    val o = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                    val cur = o.getJSONObject("current")
                    val daily = o.getJSONObject("daily")
                    val hourly = o.getJSONObject("hourly")
                    val times = hourly.getJSONArray("time")
                    val temps = hourly.getJSONArray("temperature_2m")
                    val codes = hourly.getJSONArray("weather_code")
                    WxData(
                        temp = cur.getDouble("temperature_2m").roundToInt(),
                        code = cur.getInt("weather_code"),
                        humidity = cur.optInt("relative_humidity_2m"),
                        wind = cur.optDouble("wind_speed_10m").roundToInt(),
                        max = daily.getJSONArray("temperature_2m_max").getDouble(0).roundToInt(),
                        min = daily.getJSONArray("temperature_2m_min").getDouble(0).roundToInt(),
                        hourly = (0 until times.length()).map {
                            Hour(times.getString(it).substring(11, 16), temps.getDouble(it).roundToInt(), codes.getInt(it))
                        },
                    )
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
        }
        if (d != null) data = d
    }
}

fun wxLabel(code: Int): String = when (code) {
    0 -> "Cerah"
    1, 2 -> "Separa berawan"
    3 -> "Berawan"
    45, 48 -> "Berkabus"
    in 51..57 -> "Gerimis"
    in 61..67, in 80..82 -> "Hujan"
    in 71..77, 85, 86 -> "Salji"
    in 95..99 -> "Ribut petir"
    else -> "-"
}

fun wxIcon(code: Int): String = when (code) {
    0 -> "☀️"
    1, 2 -> "⛅"
    3 -> "☁️"
    45, 48 -> "🌫️"
    in 51..57 -> "🌦️"
    in 61..67, in 80..82 -> "🌧️"
    in 71..77, 85, 86 -> "❄️"
    in 95..99 -> "⛈️"
    else -> "·"
}

// ---------- Bateri, storan, RAM ----------

object Power {
    var pct by mutableStateOf(100)
        private set
    var charging by mutableStateOf(false)
        private set

    /** Masa palam dicucuk (untuk Island). */
    var plugTime by mutableLongStateOf(0L)
        private set

    private var ready = false

    val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
            val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val ch = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            if (ready && ch && !charging) plugTime = System.currentTimeMillis()
            charging = ch
            ready = true
            if (level >= 0) pct = level * 100 / scale
        }
    }

    /** (guna, jumlah) dalam bait. */
    fun storage(): Pair<Long, Long> {
        val s = StatFs(Environment.getDataDirectory().path)
        return (s.totalBytes - s.availableBytes) to s.totalBytes
    }

    fun ram(ctx: Context): Pair<Long, Long> {
        val am = ctx.getSystemService(ActivityManager::class.java)
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        return (mi.totalMem - mi.availMem) to mi.totalMem
    }
}

fun gb(bytes: Long): String = "%.1f GB".format(bytes / 1_000_000_000.0)
