package com.ketick.origin

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.toBitmap
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

// =====================================================================
// #24 Pek ikon (format ADW / Nova / GO) + bentuk ikon
// =====================================================================

enum class IconShape(val label: String) {
    SQUIRCLE("Squircle"), CIRCLE("Bulat"), SQUARE("Segi empat lembut"), TEAR("Titisan"), NONE("Asal")
}

fun IconShape.shape(): Shape = when (this) {
    IconShape.SQUIRCLE -> RoundedCornerShape(percent = 28)
    IconShape.CIRCLE -> CircleShape
    IconShape.SQUARE -> RoundedCornerShape(percent = 16)
    IconShape.TEAR -> RoundedCornerShape(topStartPercent = 50, topEndPercent = 50, bottomEndPercent = 14, bottomStartPercent = 50)
    IconShape.NONE -> RectangleShape
}

data class PackInfo(val pkg: String, val label: String)

object IconPack {
    private val actions = listOf(
        "org.adw.launcher.THEMES",
        "com.novalauncher.THEME",
        "com.teslacoilsw.launcher.THEME",
        "com.gau.go.launcherex.theme",
        "com.anddoes.launcher.THEME",
    )

    private var loaded = ""
    private var res: Resources? = null
    private var map: Map<String, String> = emptyMap()

    fun available(ctx: Context): List<PackInfo> {
        val pm = ctx.packageManager
        return actions.flatMap { a ->
            pm.queryIntentActivities(Intent(a), PackageManager.ResolveInfoFlags.of(0)).map { it.activityInfo.packageName }
        }.distinct().mapNotNull { p ->
            runCatching {
                PackInfo(p, pm.getApplicationLabel(pm.getApplicationInfo(p, PackageManager.ApplicationInfoFlags.of(0))).toString())
            }.getOrNull()
        }.sortedBy { it.label.lowercase() }
    }

    /** Baca appfilter.xml pek (dari res/xml atau assets). Dipanggil di thread IO. */
    @Synchronized
    fun ensure(ctx: Context, pkg: String) {
        if (pkg == loaded) return
        loaded = pkg
        res = null
        map = emptyMap()
        if (pkg.isEmpty()) return
        runCatching {
            val r = ctx.packageManager.getResourcesForApplication(pkg)
            val id = r.getIdentifier("appfilter", "xml", pkg)
            val parser: XmlPullParser = if (id != 0) {
                r.getXml(id)
            } else {
                XmlPullParserFactory.newInstance().newPullParser().apply {
                    setInput(r.assets.open("appfilter.xml"), "UTF-8")
                }
            }
            val m = HashMap<String, String>()
            var ev = parser.eventType
            while (ev != XmlPullParser.END_DOCUMENT) {
                if (ev == XmlPullParser.START_TAG && parser.name == "item") {
                    val comp = parser.getAttributeValue(null, "component")
                    val dr = parser.getAttributeValue(null, "drawable")
                    if (comp != null && dr != null) {
                        m[comp.removePrefix("ComponentInfo{").removeSuffix("}")] = dr
                    }
                }
                ev = parser.next()
            }
            map = m
            res = r
        }
    }

    fun drawable(app: AppEntry): Drawable? {
        val r = res ?: return null
        val short = if (app.cls.startsWith(app.pkg)) app.cls.removePrefix(app.pkg) else app.cls
        val name = map["${app.pkg}/${app.cls}"] ?: map["${app.pkg}/$short"] ?: return null
        val id = r.getIdentifier(name, "drawable", loaded)
        if (id == 0) return null
        return runCatching { r.getDrawable(id, null) }.getOrNull()
    }
}

/** Ikon asas: pek ikon dahulu, kemudian ikon sistem. */
fun baseIcon(ctx: Context, app: AppEntry): Drawable? {
    if (Store.iconPack.isNotEmpty()) {
        IconPack.ensure(ctx, Store.iconPack)
        IconPack.drawable(app)?.let { return it }
    }
    return runCatching { ctx.packageManager.getActivityIcon(ComponentName(app.pkg, app.cls)) }.getOrNull()
}

// =====================================================================
// #25 Ikon bertema ikut warna wallpaper
// =====================================================================

fun themedIcon(d: Drawable, px: Int, accent: Int): Bitmap {
    val bg = ColorUtils.blendARGB(accent, android.graphics.Color.BLACK, 0.62f)
    val fg = ColorUtils.blendARGB(accent, android.graphics.Color.WHITE, 0.72f)
    val b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    val c = Canvas(b)
    c.drawColor(bg)
    val mono = (d as? AdaptiveIconDrawable)?.monochrome
    if (mono != null) {
        val m = mono.mutate()
        m.setTint(fg)
        val pad = (px * 0.25f).toInt()
        m.setBounds(-pad, -pad, px + pad, px + pad)
        m.draw(c)
    } else {
        // Tiada ikon monokrom: kelabu + warna aksen lembut.
        val inner = d.toBitmap(px, px)
        val p = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        p.colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
        val ins = px * 0.16f
        c.drawBitmap(inner, null, RectF(ins, ins, px - ins, px - ins), p)
        val tint = Paint().apply { color = ColorUtils.setAlphaComponent(accent, 70) }
        c.drawRect(0f, 0f, px.toFloat(), px.toFloat(), tint)
    }
    return b
}
