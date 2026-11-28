package com.ketick.origin

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.SharedPreferences
import android.os.Process
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.min

/**
 * #15 Cadangan app ikut waktu & tabiat.
 * Sumber: log pelancaran launcher sendiri + Usage Access (jika dibenarkan).
 */
object Suggest {
    private lateinit var sp: SharedPreferences
    private val log = mutableMapOf<String, IntArray>()

    var list by mutableStateOf<List<AppEntry>>(emptyList())
        private set

    fun init(ctx: Context) {
        if (::sp.isInitialized) return
        sp = ctx.getSharedPreferences("origin_log", Context.MODE_PRIVATE)
        runCatching {
            val o = JSONObject(sp.getString("log", "{}") ?: "{}")
            o.keys().forEach { k ->
                val a = o.getJSONArray(k)
                log[k] = IntArray(24) { a.optInt(it) }
            }
        }
    }

    fun record(key: String) {
        if (!::sp.isInitialized) return
        log.getOrPut(key) { IntArray(24) }[LocalTime.now().hour]++
        val o = JSONObject()
        log.forEach { (k, v) -> o.put(k, JSONArray(v.toList())) }
        sp.edit().putString("log", o.toString()).apply()
    }

    fun forget(key: String) {
        log.remove(key)
    }

    fun hasUsageAccess(ctx: Context): Boolean {
        val aom = ctx.getSystemService(AppOpsManager::class.java)
        val mode = aom.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    suspend fun refresh(ctx: Context, apps: List<AppEntry>) {
        val result = withContext(Dispatchers.IO) {
            val h = LocalTime.now().hour
            val scores = HashMap<String, Double>()
            log.forEach { (k, arr) ->
                var s = 0.0
                for (d in -1..1) s += arr[(h + d + 24) % 24] * (if (d == 0) 1.0 else 0.5)
                s += arr.sum() * 0.05
                if (s > 0) scores[k] = s
            }
            if (hasUsageAccess(ctx)) {
                runCatching {
                    val usm = ctx.getSystemService(UsageStatsManager::class.java)
                    val end = System.currentTimeMillis()
                    val ev = usm.queryEvents(end - 14L * 24 * 3600 * 1000, end)
                    val e = UsageEvents.Event()
                    val pkg = HashMap<String, Double>()
                    val zone = ZoneId.systemDefault()
                    while (ev.hasNextEvent()) {
                        ev.getNextEvent(e)
                        if (e.eventType != UsageEvents.Event.ACTIVITY_RESUMED) continue
                        val eh = Instant.ofEpochMilli(e.timeStamp).atZone(zone).hour
                        val dist = min(abs(eh - h), 24 - abs(eh - h))
                        val w = when (dist) {
                            0 -> 1.0
                            1 -> 0.5
                            else -> 0.04
                        }
                        pkg[e.packageName] = (pkg[e.packageName] ?: 0.0) + w
                    }
                    apps.forEach { a -> pkg[a.pkg]?.let { scores[a.key] = (scores[a.key] ?: 0.0) + it * 0.3 } }
                }
            }
            val visible = apps.filter { it.key !in Store.vault && it.pkg != ctx.packageName }.associateBy { it.key }
            scores.entries.sortedByDescending { it.value }.mapNotNull { visible[it.key] }.take(8)
        }
        list = result
    }
}
