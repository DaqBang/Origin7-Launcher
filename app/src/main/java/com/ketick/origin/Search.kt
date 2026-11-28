package com.ketick.origin

import android.content.Context
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow

// =====================================================================
// #14 Carian sejagat: kalkulator, unit, tetapan, kenalan, web
// =====================================================================

object Calc {
    fun eval(src: String): Double? {
        val s = src.replace('×', '*').replace('÷', '/').replace('x', '*').replace(',', '.').replace(" ", "")
        if (s.isEmpty() || s.none { it.isDigit() } || s.none { it in "+-*/^%()" }) return null
        if (!s.all { it.isDigit() || it in "+-*/^%()." }) return null
        return runCatching { P(s).parse() }.getOrNull()?.takeIf { it.isFinite() }
    }

    fun fmt(d: Double): String =
        if (d == floor(d) && abs(d) < 1e15) d.toLong().toString()
        else String.format(Locale.US, "%.6f", d).trimEnd('0').trimEnd('.')

    /** Penghurai rekursi menurun: + - * / % ^ ( ). */
    private class P(val s: String) {
        var i = 0
        fun parse(): Double {
            val v = expr()
            if (i != s.length) error("baki")
            return v
        }

        fun expr(): Double {
            var v = term()
            while (i < s.length && s[i] in "+-") {
                val op = s[i++]
                val r = term()
                v = if (op == '+') v + r else v - r
            }
            return v
        }

        fun term(): Double {
            var v = power()
            while (i < s.length && s[i] in "*/%") {
                val op = s[i++]
                val r = power()
                v = when (op) {
                    '*' -> v * r
                    '/' -> v / r
                    else -> v % r
                }
            }
            return v
        }

        fun power(): Double {
            val b = unary()
            if (i < s.length && s[i] == '^') {
                i++
                return b.pow(power())
            }
            return b
        }

        fun unary(): Double {
            if (i < s.length && s[i] == '-') {
                i++
                return -unary()
            }
            if (i < s.length && s[i] == '+') {
                i++
                return unary()
            }
            return atom()
        }

        fun atom(): Double {
            if (i >= s.length) error("akhir")
            if (s[i] == '(') {
                i++
                val v = expr()
                if (i >= s.length || s[i] != ')') error("kurungan")
                i++
                return v
            }
            val st = i
            while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
            if (st == i) error("nombor")
            return s.substring(st, i).toDouble()
        }
    }
}

object Units {
    private data class U(val dim: String, val f: Double)

    private val table = mapOf(
        "mm" to U("len", 0.001), "cm" to U("len", 0.01), "m" to U("len", 1.0), "km" to U("len", 1000.0),
        "in" to U("len", 0.0254), "ft" to U("len", 0.3048), "yd" to U("len", 0.9144), "mi" to U("len", 1609.344),
        "mg" to U("mass", 1e-6), "g" to U("mass", 0.001), "kg" to U("mass", 1.0), "t" to U("mass", 1000.0),
        "lb" to U("mass", 0.45359237), "oz" to U("mass", 0.028349523125),
        "ml" to U("vol", 0.001), "l" to U("vol", 1.0), "gal" to U("vol", 3.785411784),
        "kmh" to U("spd", 1 / 3.6), "mph" to U("spd", 0.44704), "ms" to U("spd", 1.0),
    )

    private val alias = mapOf(
        "km/h" to "kmh", "km/j" to "kmh", "m/s" to "ms", "inci" to "in", "kaki" to "ft", "batu" to "mi",
        "liter" to "l", "litre" to "l", "gram" to "g", "tan" to "t", "paun" to "lb",
        "°c" to "c", "°f" to "f", "celsius" to "c", "fahrenheit" to "f", "kelvin" to "k",
    )

    private val rx = Regex("""^\s*(-?[\d.,]+)\s*([a-z°/]+)\s*(?:to|ke|in|=|>)?\s*([a-z°/]+)\s*$""")

    private fun norm(u: String) = alias[u] ?: u

    fun convert(q: String): String? {
        val m = rx.matchEntire(q.lowercase()) ?: return null
        val v = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        val a = norm(m.groupValues[2])
        val b = norm(m.groupValues[3])
        val temps = setOf("c", "f", "k")
        if (a in temps && b in temps) {
            val c = when (a) {
                "c" -> v
                "f" -> (v - 32) * 5 / 9
                else -> v - 273.15
            }
            val r = when (b) {
                "c" -> c
                "f" -> c * 9 / 5 + 32
                else -> c + 273.15
            }
            return "${Calc.fmt(v)} °${a.uppercase()} = ${Calc.fmt(round4(r))} °${b.uppercase()}"
        }
        val ua = table[a] ?: return null
        val ub = table[b] ?: return null
        if (ua.dim != ub.dim) return null
        return "${Calc.fmt(v)} $a = ${Calc.fmt(round4(v * ua.f / ub.f))} $b"
    }

    private fun round4(d: Double) = Math.round(d * 10000.0) / 10000.0
}

data class SetShortcut(val label: String, val keys: String, val action: String)

val SETTING_SHORTCUTS = listOf(
    SetShortcut("Wi-Fi", "wifi wi-fi internet rangkaian", Settings.ACTION_WIFI_SETTINGS),
    SetShortcut("Bluetooth", "bluetooth bt", Settings.ACTION_BLUETOOTH_SETTINGS),
    SetShortcut("Rangkaian & data", "data mobile sim rangkaian network", Settings.ACTION_WIRELESS_SETTINGS),
    SetShortcut("Paparan", "paparan display skrin kecerahan brightness", Settings.ACTION_DISPLAY_SETTINGS),
    SetShortcut("Bunyi", "bunyi sound volume nada ringtone", Settings.ACTION_SOUND_SETTINGS),
    SetShortcut("Bateri", "bateri battery kuasa power", android.content.Intent.ACTION_POWER_USAGE_SUMMARY),
    SetShortcut("Storan", "storan storage memori", Settings.ACTION_INTERNAL_STORAGE_SETTINGS),
    SetShortcut("Aplikasi", "aplikasi apps app", Settings.ACTION_APPLICATION_SETTINGS),
    SetShortcut("Lokasi", "lokasi location gps", Settings.ACTION_LOCATION_SOURCE_SETTINGS),
    SetShortcut("Keselamatan", "keselamatan security kunci lock cap jari", Settings.ACTION_SECURITY_SETTINGS),
    SetShortcut("Privasi", "privasi privacy", Settings.ACTION_PRIVACY_SETTINGS),
    SetShortcut("Tarikh & masa", "tarikh masa date time", Settings.ACTION_DATE_SETTINGS),
    SetShortcut("Bahasa", "bahasa language papan kekunci keyboard", Settings.ACTION_LOCALE_SETTINGS),
    SetShortcut("Akaun", "akaun account google sync", Settings.ACTION_SYNC_SETTINGS),
    SetShortcut("Kebolehcapaian", "kebolehcapaian accessibility", Settings.ACTION_ACCESSIBILITY_SETTINGS),
    SetShortcut("Pilihan pembangun", "pembangun developer usb debugging adb", Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
    SetShortcut("NFC", "nfc", Settings.ACTION_NFC_SETTINGS),
    SetShortcut("Tentang telefon", "tentang about versi telefon", Settings.ACTION_DEVICE_INFO_SETTINGS),
    SetShortcut("Tetapan", "tetapan settings", Settings.ACTION_SETTINGS),
)

fun matchSettings(q: String): List<SetShortcut> {
    val s = q.trim().lowercase()
    if (s.length < 2) return emptyList()
    return SETTING_SHORTCUTS.filter { sc ->
        sc.label.lowercase().contains(s) || sc.keys.split(' ').any { it.startsWith(s) }
    }.take(4)
}

data class Contact(val name: String, val number: String)

suspend fun searchContacts(ctx: Context, q: String): List<Contact> = withContext(Dispatchers.IO) {
    if (q.trim().length < 2) return@withContext emptyList()
    runCatching {
        ctx.contentResolver.query(
            Phone.CONTENT_URI,
            arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER),
            "${Phone.DISPLAY_NAME} LIKE ? OR ${Phone.NUMBER} LIKE ?",
            arrayOf("%${q.trim()}%", "%${q.trim()}%"),
            "${Phone.DISPLAY_NAME} ASC",
        )?.use { c ->
            val out = mutableListOf<Contact>()
            while (c.moveToNext() && out.size < 12) out.add(Contact(c.getString(0) ?: "", c.getString(1) ?: ""))
            out.distinctBy { it.number.filter(Char::isDigit) }.take(5)
        } ?: emptyList()
    }.getOrDefault(emptyList())
}
