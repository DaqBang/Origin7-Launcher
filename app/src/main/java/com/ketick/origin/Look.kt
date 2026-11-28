package com.ketick.origin

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Dehaze
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Umbrella
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// =====================================================================
// Rupa & gerakan (audit UI/UX Pro Max)
//  - Gerakan dikurangkan: ikut "Animation scale = off" sistem atau suis app.
//  - Gaya minimal (Minimalism & Swiss): monokrom + satu aksen, kaca rata.
// =====================================================================

object Look {
    /** Sistem matikan animasi (Developer options > Animator duration scale = 0). */
    var systemReduced by mutableStateOf(false)
        private set

    fun refresh(ctx: Context) {
        systemReduced = runCatching {
            Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }

    val reduced: Boolean get() = systemReduced || Store.reduceMotion
    val minimal: Boolean get() = Store.minimal

    // Kesan hiasan berkesan: semuanya dimatikan bila gerakan dikurangkan.
    val ripple: Boolean get() = Store.ripple && !reduced
    val parallax: Boolean get() = Store.parallax && !reduced
    val dynLight: Boolean get() = Store.dynLight && !reduced
    val depth3d: Boolean get() = Store.depth3d && !reduced
    val breathe: Boolean get() = Store.breathe && !reduced
    val dockMagnify: Boolean get() = Store.dockMagnify && !reduced
    val morph: Boolean get() = Store.morph && !reduced
    val pageFx: PageFx get() = if (reduced) PageFx.NONE else Store.pageFx
    val openAnim: OpenAnim get() = if (reduced) OpenAnim.SYSTEM else Store.openAnim

    /** Wallpaper hidup bergerak hanya bila gerakan dibenarkan. */
    val liveMotion: Boolean get() = !reduced

    /**
     * Pratetap gaya. Minimal: kaca rata, tiada hiasan bergerak, ikon monokrom.
     * Ekspresif: kembali ke nilai asal Origin7.
     */
    fun applyStyle(minimal: Boolean) = Store.edit {
        this.minimal = minimal
        if (minimal) {
            if (wallSource != WallSource.CUSTOM) wallSource = WallSource.AUTO
            refraction = 4
            glassBlur = 24
            parallax = false
            dynLight = false
            ripple = false
            depth3d = false
            dockMagnify = false
            breathe = false
            musicColor = false
            morph = false
            pageFx = PageFx.NONE
            themedIcons = true
        } else {
            refraction = 22
            glassBlur = 18
            parallax = true
            dynLight = true
            ripple = true
            depth3d = true
            dockMagnify = true
            musicColor = true
            morph = true
            pageFx = PageFx.DEPTH
            themedIcons = false
        }
        wallVersion++
    }
}

/** Token warna semantik: elakkan hex mentah dalam komponen. */
object Tok {
    val danger = Color(0xFFFF6B6B)
    val success = Color(0xFF30D158)
    val warning = Color(0xFFFF453A)
    val scrim = Color.Black
    val surfaceDark = Color(0xFF0E1016)
    val fallbackBg = Color(0xFF0B1026)
    val inkDark = Color(0xFF15161A)
    val accentDefault = Color(0xFF4F8BFF)

    // Minimal: zinc monokrom + satu aksen biru (kontras >= 4.5:1).
    val minLightBg = Color(0xFFF4F4F5)
    val minLightBg2 = Color(0xFFE4E4E7)
    val minDarkBg = Color(0xFF09090B)
    val minDarkBg2 = Color(0xFF18181B)
    val minAccentLight = Color(0xFF2563EB)
    val minAccentDark = Color(0xFF60A5FA)
    val minSurfaceLight = Color.White
    val minSurfaceDark = Color(0xFF18181B)
}

/** Ikon vektor seragam (ganti emoji). [desc] null = hiasan, disorok dari TalkBack. */
@Composable
fun Glyph(icon: ImageVector, desc: String?, size: Dp = 22.dp, tint: Color = Backdrop.on, modifier: Modifier = Modifier) {
    Icon(icon, contentDescription = desc, tint = tint, modifier = modifier.size(size))
}

/** Butang ikon dengan sasaran sentuh >= 48dp. */
@Composable
fun IconTap(icon: ImageVector, desc: String, size: Dp = 22.dp, tint: Color = Backdrop.on, onClick: () -> Unit) {
    Box(Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).elastic(onClick, label = desc), contentAlignment = Alignment.Center) {
        Glyph(icon, desc, size, tint)
    }
}

/** Ikon kecil + teks dalam satu baris. */
@Composable
fun IconText(icon: ImageVector?, text: String, style: TextStyle, iconSize: Dp = 16.dp, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Glyph(icon, null, iconSize, style.color)
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = style, maxLines = 1)
    }
}

fun wxVector(code: Int): ImageVector = when (code) {
    0 -> Icons.Rounded.WbSunny
    1, 2 -> Icons.Rounded.WbCloudy
    3 -> Icons.Rounded.Cloud
    45, 48 -> Icons.Rounded.Dehaze
    in 51..57 -> Icons.Rounded.Grain
    in 61..67, in 80..82 -> Icons.Rounded.Umbrella
    in 71..77, 85, 86 -> Icons.Rounded.AcUnit
    in 95..99 -> Icons.Rounded.FlashOn
    else -> Icons.Rounded.Cloud
}

fun Mood.vector(): ImageVector = when (this) {
    Mood.WORK -> Icons.Rounded.Work
    Mood.HOME -> Icons.Rounded.Home
    Mood.SLEEP -> Icons.Rounded.Bedtime
}

val IcoVolume: ImageVector get() = Icons.AutoMirrored.Rounded.VolumeUp
val IcoWalk: ImageVector get() = Icons.AutoMirrored.Rounded.DirectionsWalk
