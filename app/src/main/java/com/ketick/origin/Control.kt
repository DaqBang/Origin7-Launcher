package com.ketick.origin

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.contentDescription
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.media.AudioManager
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.format.DateTimeFormatter
import java.util.Locale

// =====================================================================
// #21 Panel kawalan (gaya Control Center)
// =====================================================================

object Sys {
    fun canWrite(ctx: Context) = Settings.System.canWrite(ctx)

    fun askWrite(ctx: Context) = open(
        ctx,
        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${ctx.packageName}")),
    )

    fun dndAccess(ctx: Context) = ctx.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted

    fun askDnd(ctx: Context) = open(ctx, Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))

    fun open(ctx: Context, i: Intent) {
        runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    /** Kecerahan maksimum peranti (sesetengah ROM guna julat > 255). */
    fun brightMax(): Int {
        val id = Resources.getSystem().getIdentifier("config_screenBrightnessSettingMaximum", "integer", "android")
        return if (id != 0) runCatching { Resources.getSystem().getInteger(id) }.getOrDefault(255).coerceAtLeast(1) else 255
    }
}

@Composable
fun ControlPanel() {
    val ctx = LocalContext.current
    val show = Ui.control
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(show, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { Ui.control = false },
            )
        }
        AnimatedVisibility(
            show,
            enter = slideInVertically(spring(dampingRatio = 0.78f, stiffness = 340f)) { -it },
            exit = slideOutVertically { -it },
        ) {
            GlassBox(
                Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(12.dp)
                    .blockTouches(),
                corner = 32.dp,
                tint = Color.Black.copy(alpha = 0.4f),
            ) { PanelBody(ctx) }
        }
    }
}

@Composable
private fun PanelBody(ctx: Context) {
    val am = remember { ctx.getSystemService(AudioManager::class.java) }
    val nm = remember { ctx.getSystemService(NotificationManager::class.java) }
    var tick by remember { mutableIntStateOf(0) }
    val now = rememberNow()

    // Baca semula keadaan sistem setiap kali panel dibuka / tindakan berlaku.
    val dnd = remember(tick) { nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL }
    val ringer = remember(tick) { am.ringerMode }
    val rotate = remember(tick) { Settings.System.getInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1 }
    val bmax = remember { Sys.brightMax() }
    var bright by remember(tick) {
        mutableFloatStateOf(Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, bmax / 2) / bmax.toFloat())
    }
    val mMax = remember { am.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }
    val rMax = remember { am.getStreamMaxVolume(AudioManager.STREAM_RING) }
    var media by remember(tick) { mutableFloatStateOf(am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()) }
    var ring by remember(tick) { mutableFloatStateOf(am.getStreamVolume(AudioManager.STREAM_RING).toFloat()) }
    LaunchedEffect(Ui.control) { tick++ }

    Column(Modifier.padding(16.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(now.format(DateTimeFormatter.ofPattern("HH:mm")), style = txt(40.sp, FontWeight.Light, Color.White))
            Spacer(Modifier.width(12.dp))
            Text(
                now.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.forLanguageTag("ms-MY"))),
                style = txt(14.sp, color = Color.White),
                modifier = Modifier.padding(bottom = 8.dp).weight(1f),
            )
            IconTap(Icons.Rounded.Settings, "Tetapan sistem", 22.dp, Color.White) { Sys.open(ctx, Intent(Settings.ACTION_SETTINGS)) }
        }
        Spacer(Modifier.height(12.dp))

        val tiles = listOf(
            Tile(Icons.Rounded.Wifi, "Internet", false) { Sys.open(ctx, Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)) },
            Tile(Icons.Rounded.Bluetooth, "Bluetooth", false) { Sys.open(ctx, Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) },
            Tile(Icons.Rounded.FlashlightOn, "Lampu", Torch.on) { Torch.toggle(ctx) },
            Tile(Icons.Rounded.DoNotDisturbOn, "Jangan Ganggu", dnd) {
                if (!Sys.dndAccess(ctx)) {
                    Sys.askDnd(ctx)
                } else {
                    nm.setInterruptionFilter(
                        if (dnd) NotificationManager.INTERRUPTION_FILTER_ALL else NotificationManager.INTERRUPTION_FILTER_PRIORITY,
                    )
                    tick++
                }
            },
            Tile(
                when (ringer) {
                    AudioManager.RINGER_MODE_NORMAL -> Icons.Rounded.Notifications
                    AudioManager.RINGER_MODE_VIBRATE -> Icons.Rounded.Vibration
                    else -> Icons.Rounded.NotificationsOff
                },
                when (ringer) {
                    AudioManager.RINGER_MODE_NORMAL -> "Bunyi"
                    AudioManager.RINGER_MODE_VIBRATE -> "Getar"
                    else -> "Senyap"
                },
                ringer != AudioManager.RINGER_MODE_NORMAL,
            ) {
                val next = when (ringer) {
                    AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
                    AudioManager.RINGER_MODE_VIBRATE -> AudioManager.RINGER_MODE_SILENT
                    else -> AudioManager.RINGER_MODE_NORMAL
                }
                try {
                    am.ringerMode = next
                } catch (_: SecurityException) {
                    Sys.askDnd(ctx)
                }
                tick++
            },
            Tile(Icons.Rounded.ScreenRotation, "Putaran auto", rotate) {
                if (!Sys.canWrite(ctx)) {
                    Sys.askWrite(ctx)
                } else {
                    Settings.System.putInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (rotate) 0 else 1)
                    tick++
                }
            },
            Tile(Icons.Rounded.PhotoCamera, "Kamera", false) {
                Ui.control = false
                Sys.open(ctx, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
            },
            Tile(Icons.Rounded.Lock, "Kunci", false) {
                Ui.control = false
                LockService.lock(ctx)
            },
        )
        tiles.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { t -> TileView(t, Modifier.weight(1f)) }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
            Spacer(Modifier.height(10.dp))
        }

        // Kecerahan
        if (Sys.canWrite(ctx)) {
            SliderRow(Icons.Rounded.LightMode, "Kecerahan", bright, 0.01f..1f) { v ->
                bright = v
                Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, (v * bmax).toInt().coerceIn(1, bmax))
            }
        } else {
            Text(
                "Benarkan kawalan kecerahan & putaran",
                style = txt(13.sp, FontWeight.Medium, accent()),
                modifier = Modifier.elastic({ Sys.askWrite(ctx) }).padding(vertical = 8.dp),
            )
        }
        SliderRow(Icons.Rounded.MusicNote, "Kelantangan media", media, 0f..mMax.toFloat()) { v ->
            media = v
            am.setStreamVolume(AudioManager.STREAM_MUSIC, v.toInt(), 0)
        }
        SliderRow(Icons.Rounded.Notifications, "Kelantangan dering", ring, 0f..rMax.toFloat()) { v ->
            ring = v
            runCatching { am.setStreamVolume(AudioManager.STREAM_RING, v.toInt(), 0) }
        }
    }
}

private data class Tile(val icon: ImageVector, val label: String, val on: Boolean, val onClick: () -> Unit)

@Composable
private fun TileView(t: Tile, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1.25f)
                .background(
                    if (t.on) accent() else Color.White.copy(alpha = 0.14f),
                    androidx.compose.foundation.shape.RoundedCornerShape(if (Look.minimal) 16.dp else 20.dp),
                )
                .elastic(t.onClick, label = t.label)
                .semantics { stateDescription = if (t.on) "Hidup" else "Mati" },
            contentAlignment = Alignment.Center,
        ) { Glyph(t.icon, t.label, 24.dp, Color.White) }
        Spacer(Modifier.height(6.dp))
        Text(t.label, style = txt(12.sp, color = Color.White), maxLines = 1, textAlign = TextAlign.Center)
    }
}

@Composable
private fun SliderRow(icon: ImageVector, label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(30.dp)) { Glyph(icon, null, 20.dp, Color.White) }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.weight(1f).semantics { contentDescription = label },
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = accent(),
                inactiveTrackColor = Color.White.copy(alpha = 0.2f),
            ),
        )
    }
}
