package com.ketick.origin

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class CellType { APP, FOLDER, WIDGET }

enum class WidgetType(val label: String, val sizes: List<Pair<Int, Int>>) {
    STACK("Smart Stack", listOf(4 to 2, 2 to 2)),
    CLOCK("Jam", listOf(2 to 2, 4 to 2)),
    WEATHER("Cuaca", listOf(2 to 2, 4 to 2)),
    BATTERY("Bateri", listOf(2 to 2, 4 to 2)),
    FLIP_TIME("Flip: Jam / Kalendar", listOf(2 to 2, 4 to 2)),
    FLIP_POWER("Flip: Bateri / Storan", listOf(2 to 2, 4 to 2)),
    SUGGEST("Cadangan app", listOf(4 to 1, 4 to 2)),
}

enum class PageFx(val label: String) {
    NONE("Biasa"), DEPTH("Kedalaman"), CUBE("Kubus"), FLIP("Lipat"), CAROUSEL("Karusel")
}

enum class OpenAnim(val label: String) {
    SCALE("Membesar dari ikon"), REVEAL("Dedah dari ikon"), SYSTEM("Ikut sistem")
}

val FOLDER_SIZES = listOf(1 to 1, 2 to 2, 4 to 2)

/** Warna folder (0 = kaca biasa). */
val FOLDER_COLORS: List<Pair<String, Int>> = listOf(
    "Kaca" to 0,
    "Merah" to 0xFFFF453A.toInt(),
    "Oren" to 0xFFFF9F0A.toInt(),
    "Kuning" to 0xFFFFD60A.toInt(),
    "Hijau" to 0xFF30D158.toInt(),
    "Biru muda" to 0xFF64D2FF.toInt(),
    "Biru" to 0xFF0A84FF.toInt(),
    "Ungu" to 0xFFBF5AF2.toInt(),
    "Merah jambu" to 0xFFFF375F.toInt(),
)

val ACCENTS: List<Pair<String, Int>> = listOf(
    "AUTO" to 0,
    "BIRU" to 0xFF0A84FF.toInt(),
    "UNGU" to 0xFFBF5AF2.toInt(),
    "HIJAU" to 0xFF30D158.toInt(),
    "OREN" to 0xFFFF9F0A.toInt(),
    "JAMBU" to 0xFFFF375F.toInt(),
)

enum class DarkMode(val label: String) { SYSTEM("Ikut sistem"), LIGHT("Cerah"), DARK("Gelap") }

enum class HomeStyle(val label: String) { STANDARD("Standard"), MAGAZINE("Majalah") }

enum class WallSource(val label: String) {
    AUTO("AUTO SIANG/MALAM"), DAY("SIANG"), NIGHT("MALAM"), LIVE("HIDUP (AURORA)"), CUSTOM("GAMBAR SENDIRI")
}

/** Satu item di home: app, folder atau widget, dengan kedudukan grid. */
data class Cell(
    val id: String,
    val type: CellType,
    val page: Int,
    val x: Int,
    val y: Int,
    val w: Int = 1,
    val h: Int = 1,
    val app: String? = null,
    val name: String = "",
    val color: Int = 0,
    val apps: List<String> = emptyList(),
    val widget: WidgetType? = null,
)

fun newId(): String = UUID.randomUUID().toString().take(8)

object Store {
    private lateinit var sp: SharedPreferences

    val cells = mutableStateListOf<Cell>()
    val dock = mutableStateListOf<String>()
    const val MAX_DOCK = 5

    var pages by mutableStateOf(2)
    var cols by mutableStateOf(4)
    var rows by mutableStateOf(7)
    var iconSize by mutableStateOf(56)
    var labels by mutableStateOf(true)

    var wallSource by mutableStateOf(WallSource.AUTO)
    var wallVersion by mutableStateOf(0)
    var parallax by mutableStateOf(true)
    var dynLight by mutableStateOf(true)
    var refraction by mutableStateOf(22)
    var glassBlur by mutableStateOf(18)
    var accent by mutableStateOf(0)

    var island by mutableStateOf(true)
    var pullNotif by mutableStateOf(true)
    var haptics by mutableStateOf(true)

    var lat by mutableStateOf(3.139)
    var lon by mutableStateOf(101.6869)
    var place by mutableStateOf("Kuala Lumpur")

    var firstRun by mutableStateOf(true)

    // Fasa 2
    var pageFx by mutableStateOf(PageFx.DEPTH)
    var openAnim by mutableStateOf(OpenAnim.SCALE)
    var breathe by mutableStateOf(false)
    var minusOne by mutableStateOf(true)
    val vault = mutableStateListOf<String>()
    var vaultPin by mutableStateOf("")
    var guest by mutableStateOf(false)
    val guestApps = mutableStateListOf<String>()
    var notes by mutableStateOf("")
    var stepDay by mutableStateOf("")
    var stepBase by mutableStateOf(0)

    // Fasa 3
    val corners = mutableStateMapOf<Corner, String>()
    var dblTap by mutableStateOf(GestureAct.LOCK)
    var swipeDown by mutableStateOf(GestureAct.NOTIF)
    var iconPack by mutableStateOf("")
    var iconShape by mutableStateOf(IconShape.SQUIRCLE)
    var themedIcons by mutableStateOf(false)
    var darkMode by mutableStateOf(DarkMode.SYSTEM)

    // Gaya fresh
    var ripple by mutableStateOf(true)
    var depth3d by mutableStateOf(true)
    var dockMagnify by mutableStateOf(true)
    var homeStyle by mutableStateOf(HomeStyle.STANDARD)
    var musicColor by mutableStateOf(true)
    var morph by mutableStateOf(true)
    var contexts by mutableStateOf(false)
    var sleepDark by mutableStateOf(true)
    val moodPage = mutableStateMapOf<Mood, Int>()
    val moodDock = mutableStateMapOf<Mood, List<String>>()

    // Rupa (audit UI/UX)
    var minimal by mutableStateOf(true)
    var reduceMotion by mutableStateOf(false)

    fun init(ctx: Context) {
        if (::sp.isInitialized) return
        sp = ctx.getSharedPreferences("origin", Context.MODE_PRIVATE)
        firstRun = sp.getBoolean("firstRun", true)
        pages = sp.getInt("pages", 2)
        cols = sp.getInt("cols", 4)
        rows = sp.getInt("rows", 7)
        iconSize = sp.getInt("iconSize", 56)
        labels = sp.getBoolean("labels", true)
        wallSource = sp.getString("wallSource", null)
            ?.let { v -> WallSource.entries.firstOrNull { it.name == v } } ?: WallSource.AUTO
        parallax = sp.getBoolean("parallax", true)
        dynLight = sp.getBoolean("dynLight", true)
        refraction = sp.getInt("refraction", 22)
        glassBlur = sp.getInt("glassBlur", 18)
        accent = sp.getInt("accent", 0)
        island = sp.getBoolean("island", true)
        pullNotif = sp.getBoolean("pullNotif", true)
        haptics = sp.getBoolean("haptics", true)
        lat = sp.getString("lat", null)?.toDoubleOrNull() ?: 3.139
        lon = sp.getString("lon", null)?.toDoubleOrNull() ?: 101.6869
        place = sp.getString("place", null) ?: "Kuala Lumpur"

        pageFx = sp.getString("pageFx", null)?.let { v -> PageFx.entries.firstOrNull { it.name == v } } ?: PageFx.DEPTH
        openAnim = sp.getString("openAnim", null)?.let { v -> OpenAnim.entries.firstOrNull { it.name == v } } ?: OpenAnim.SCALE
        breathe = sp.getBoolean("breathe", false)
        minusOne = sp.getBoolean("minusOne", true)
        vault.addAll(lines("vault"))
        vaultPin = sp.getString("vaultPin", "") ?: ""
        guest = sp.getBoolean("guest", false)
        guestApps.addAll(lines("guestApps"))
        notes = sp.getString("notes", "") ?: ""
        stepDay = sp.getString("stepDay", "") ?: ""
        stepBase = sp.getInt("stepBase", 0)
        Corner.entries.forEach { c -> sp.getString("corner_${c.name}", null)?.takeIf { it.isNotEmpty() }?.let { corners[c] = it } }
        dblTap = sp.getString("dblTap", null)?.let { v -> GestureAct.entries.firstOrNull { it.name == v } } ?: GestureAct.LOCK
        swipeDown = sp.getString("swipeDown", null)?.let { v -> GestureAct.entries.firstOrNull { it.name == v } }
            ?: if (sp.getBoolean("pullNotif", true)) GestureAct.NOTIF else GestureAct.NONE
        iconPack = sp.getString("iconPack", "") ?: ""
        iconShape = sp.getString("iconShape", null)?.let { v -> IconShape.entries.firstOrNull { it.name == v } } ?: IconShape.SQUIRCLE
        themedIcons = sp.getBoolean("themedIcons", false)
        ripple = sp.getBoolean("ripple", true)
        depth3d = sp.getBoolean("depth3d", true)
        dockMagnify = sp.getBoolean("dockMagnify", true)
        homeStyle = sp.getString("homeStyle", null)?.let { v -> HomeStyle.entries.firstOrNull { it.name == v } } ?: HomeStyle.STANDARD
        musicColor = sp.getBoolean("musicColor", true)
        morph = sp.getBoolean("morph", true)
        contexts = sp.getBoolean("contexts", false)
        sleepDark = sp.getBoolean("sleepDark", true)
        Mood.entries.forEach { m ->
            moodPage[m] = sp.getInt("mood_page_${m.name}", 0)
            moodDock[m] = lines("mood_dock_${m.name}")
        }
        darkMode = sp.getString("darkMode", null)?.let { v -> DarkMode.entries.firstOrNull { it.name == v } } ?: DarkMode.SYSTEM
        minimal = sp.getBoolean("minimal", true)
        reduceMotion = sp.getBoolean("reduceMotion", false)

        runCatching {
            val arr = JSONArray(sp.getString("cells", "[]"))
            for (i in 0 until arr.length()) cellOf(arr.getJSONObject(i))?.let { cells.add(it) }
        }
        dock.addAll((sp.getString("dock", "") ?: "").split("\n").filter { it.isNotBlank() })

        // Sekali sahaja: tukar ke gaya minimal (v7.2).
        if (sp.getInt("styleVer", 0) < 2) {
            sp.edit().putInt("styleVer", 2).apply()
            Look.applyStyle(true)
        }

        if (firstRun && cells.isEmpty()) {
            cells.add(Cell(newId(), CellType.WIDGET, 0, 0, 0, 4, 2, widget = WidgetType.STACK))
            cells.add(Cell(newId(), CellType.WIDGET, 0, 0, 2, 2, 2, widget = WidgetType.FLIP_TIME))
            cells.add(Cell(newId(), CellType.WIDGET, 0, 2, 2, 2, 2, widget = WidgetType.WEATHER))
        }
    }

    private fun lines(k: String) = (sp.getString(k, "") ?: "").split("\n").filter { it.isNotBlank() }

    fun edit(block: Store.() -> Unit) {
        block()
        save()
    }

    fun save() {
        val arr = JSONArray()
        cells.forEach { arr.put(it.toJson()) }
        sp.edit()
            .putBoolean("firstRun", firstRun)
            .putString("cells", arr.toString())
            .putString("dock", dock.joinToString("\n"))
            .putInt("pages", pages)
            .putInt("cols", cols)
            .putInt("rows", rows)
            .putInt("iconSize", iconSize)
            .putBoolean("labels", labels)
            .putString("wallSource", wallSource.name)
            .putBoolean("parallax", parallax)
            .putBoolean("dynLight", dynLight)
            .putInt("refraction", refraction)
            .putInt("glassBlur", glassBlur)
            .putInt("accent", accent)
            .putBoolean("island", island)
            .putBoolean("pullNotif", pullNotif)
            .putBoolean("haptics", haptics)
            .putString("lat", lat.toString())
            .putString("lon", lon.toString())
            .putString("place", place)
            .putString("pageFx", pageFx.name)
            .putString("openAnim", openAnim.name)
            .putBoolean("breathe", breathe)
            .putBoolean("minusOne", minusOne)
            .putString("vault", vault.joinToString("\n"))
            .putString("vaultPin", vaultPin)
            .putBoolean("guest", guest)
            .putString("guestApps", guestApps.joinToString("\n"))
            .putString("notes", notes)
            .putString("stepDay", stepDay)
            .putInt("stepBase", stepBase)
            .putString("dblTap", dblTap.name)
            .putString("swipeDown", swipeDown.name)
            .putString("iconPack", iconPack)
            .putString("iconShape", iconShape.name)
            .putBoolean("themedIcons", themedIcons)
            .putString("darkMode", darkMode.name)
            .putBoolean("ripple", ripple)
            .putBoolean("depth3d", depth3d)
            .putBoolean("dockMagnify", dockMagnify)
            .putString("homeStyle", homeStyle.name)
            .putBoolean("musicColor", musicColor)
            .putBoolean("morph", morph)
            .putBoolean("contexts", contexts)
            .putBoolean("sleepDark", sleepDark)
            .putBoolean("minimal", minimal)
            .putBoolean("reduceMotion", reduceMotion)
            .also { e ->
                Mood.entries.forEach { m ->
                    e.putInt("mood_page_${m.name}", moodPage[m] ?: 0)
                    e.putString("mood_dock_${m.name}", (moodDock[m] ?: emptyList()).joinToString("\n"))
                }
            }
            .also { e -> Corner.entries.forEach { c -> e.putString("corner_${c.name}", corners[c] ?: "") } }
            .apply()
    }

    private fun Cell.toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("t", type.name)
        put("p", page)
        put("x", x)
        put("y", y)
        put("w", w)
        put("h", h)
        app?.let { put("a", it) }
        put("n", name)
        put("c", color)
        put("as", JSONArray(apps))
        widget?.let { put("wg", it.name) }
    }

    private fun cellOf(o: JSONObject): Cell? = runCatching {
        val asArr = o.optJSONArray("as")
        Cell(
            id = o.getString("id"),
            type = CellType.valueOf(o.getString("t")),
            page = o.getInt("p"),
            x = o.getInt("x"),
            y = o.getInt("y"),
            w = o.optInt("w", 1),
            h = o.optInt("h", 1),
            app = o.optString("a").ifEmpty { null },
            name = o.optString("n"),
            color = o.optInt("c", 0),
            apps = if (asArr == null) emptyList() else (0 until asArr.length()).map { asArr.getString(it) },
            widget = o.optString("wg").ifEmpty { null }?.let { WidgetType.valueOf(it) },
        )
    }.getOrNull()
}

/** Logik grid: muat, cari ruang, alih, saiz, folder, dock. */
object Layout {

    fun get(id: String): Cell? = Store.cells.firstOrNull { it.id == id }

    fun fits(page: Int, x: Int, y: Int, w: Int, h: Int, exclude: String? = null): Boolean {
        if (x < 0 || y < 0 || x + w > Store.cols || y + h > Store.rows) return false
        return Store.cells.none { c ->
            c.id != exclude && c.page == page &&
                x < c.x + c.w && c.x < x + w && y < c.y + c.h && c.y < y + h
        }
    }

    private fun freeOn(page: Int, w: Int, h: Int, exclude: String? = null): Pair<Int, Int>? {
        for (y in 0 until Store.rows) for (x in 0 until Store.cols) {
            if (fits(page, x, y, w, h, exclude)) return x to y
        }
        return null
    }

    /** Cari ruang kosong bermula dari [from]; tambah halaman jika penuh. */
    fun findFree(w: Int, h: Int, from: Int = 0): Triple<Int, Int, Int> {
        for (p in from until Store.pages) freeOn(p, w, h)?.let { return Triple(p, it.first, it.second) }
        for (p in 0 until from) freeOn(p, w, h)?.let { return Triple(p, it.first, it.second) }
        Store.pages += 1
        return Triple(Store.pages - 1, 0, 0)
    }

    private fun update(c: Cell) {
        val i = Store.cells.indexOfFirst { it.id == c.id }
        if (i >= 0) Store.cells[i] = c
        Store.save()
    }

    fun isOnHome(key: String) = Store.cells.any { it.type == CellType.APP && it.app == key }

    fun addApp(key: String, from: Int = 0): Boolean {
        if (isOnHome(key)) return false
        val (p, x, y) = findFree(1, 1, from)
        Store.cells.add(Cell(newId(), CellType.APP, p, x, y, app = key))
        Store.save()
        return true
    }

    fun addWidget(type: WidgetType, from: Int) {
        val (w, h) = type.sizes.first()
        val (p, x, y) = findFree(w, h, from)
        Store.cells.add(Cell(newId(), CellType.WIDGET, p, x, y, w, h, widget = type))
        Store.save()
    }

    fun newFolder(name: String, apps: List<String>, from: Int, at: Cell? = null): String {
        val id = newId()
        if (at != null) {
            Store.cells.removeAll { it.id == at.id }
            Store.cells.add(Cell(id, CellType.FOLDER, at.page, at.x, at.y, name = name, apps = apps))
        } else {
            val (p, x, y) = findFree(1, 1, from)
            Store.cells.add(Cell(id, CellType.FOLDER, p, x, y, name = name, apps = apps))
        }
        Store.save()
        return id
    }

    fun addToFolder(folderId: String, key: String) {
        val f = get(folderId) ?: return
        if (key in f.apps) return
        Store.cells.removeAll { it.type == CellType.APP && it.app == key }
        update(f.copy(apps = f.apps + key))
    }

    fun removeFromFolder(folderId: String, key: String) {
        val f = get(folderId) ?: return
        update(f.copy(apps = f.apps - key))
        addApp(key, f.page)
    }

    fun ungroup(folderId: String) {
        val f = get(folderId) ?: return
        Store.cells.removeAll { it.id == folderId }
        f.apps.forEach { addApp(it, f.page) }
        Store.save()
    }

    fun rename(id: String, name: String) = get(id)?.let { update(it.copy(name = name)) }
    fun recolor(id: String, color: Int) = get(id)?.let { update(it.copy(color = color)) }

    fun move(id: String, page: Int, x: Int, y: Int): Boolean {
        val c = get(id) ?: return false
        if (!fits(page, x, y, c.w, c.h, id)) return false
        update(c.copy(page = page, x = x, y = y))
        trim()
        return true
    }

    /** Tukar saiz; jika tak muat di tempat asal, cari tempat lain di halaman sama. */
    fun resize(id: String, w: Int, h: Int): Boolean {
        val c = get(id) ?: return false
        if (fits(c.page, c.x, c.y, w, h, id)) {
            update(c.copy(w = w, h = h))
            return true
        }
        val spot = freeOn(c.page, w, h, id) ?: return false
        update(c.copy(x = spot.first, y = spot.second, w = w, h = h))
        return true
    }

    fun remove(id: String) {
        Store.cells.removeAll { it.id == id }
        Store.save()
        trim()
    }

    fun addDock(key: String): Boolean {
        if (key in Store.dock || Store.dock.size >= Store.MAX_DOCK) return false
        Store.edit { dock.add(key) }
        return true
    }

    fun removeDock(key: String) = Store.edit { dock.remove(key) }

    /** Buang halaman kosong di hujung (minimum 1). */
    fun trim() {
        var p = Store.pages
        while (p > 1 && Store.cells.none { it.page == p - 1 }) p--
        if (p != Store.pages) Store.edit { pages = p }
    }

    /** Selepas grid ditukar: letak semula item yang terkeluar. */
    fun reflow() {
        val out = Store.cells.filter { it.x + it.w > Store.cols || it.y + it.h > Store.rows }
        out.forEach { c ->
            Store.cells.removeAll { it.id == c.id }
            val w = c.w.coerceAtMost(Store.cols)
            val h = c.h.coerceAtMost(Store.rows)
            val (p, x, y) = findFree(w, h, c.page)
            Store.cells.add(c.copy(page = p, x = x, y = y, w = w, h = h))
        }
        Store.save()
    }

    /** Buang app dari home, folder & dock (bila masuk vault). */
    fun purge(key: String) {
        Store.cells.removeAll { it.type == CellType.APP && it.app == key }
        Store.cells.toList().filter { it.type == CellType.FOLDER && key in it.apps }.forEach { f ->
            val i = Store.cells.indexOfFirst { it.id == f.id }
            if (i >= 0) Store.cells[i] = f.copy(apps = f.apps - key)
        }
        Store.dock.remove(key)
        Store.save()
        trim()
    }

    /** Buang app yang sudah dinyahpasang. */
    fun prune(keys: Set<String>) {
        var changed = false
        val dead = Store.cells.filter { it.type == CellType.APP && it.app !in keys }
        if (dead.isNotEmpty()) {
            Store.cells.removeAll(dead)
            changed = true
        }
        Store.cells.toList().filter { it.type == CellType.FOLDER }.forEach { f ->
            val alive = f.apps.filter { it in keys }
            if (alive.size != f.apps.size) {
                val i = Store.cells.indexOfFirst { it.id == f.id }
                if (i >= 0) Store.cells[i] = f.copy(apps = alive)
                changed = true
            }
        }
        if (Store.dock.removeAll { it !in keys }) changed = true
        if (changed) Store.save()
    }
}
