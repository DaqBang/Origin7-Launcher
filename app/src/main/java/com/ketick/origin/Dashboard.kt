package com.ketick.origin

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.sizeIn
import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.provider.CalendarContract
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// =====================================================================
// #20 Skrin kiri (-1): papan pemuka
// =====================================================================

private val MS = Locale.forLanguageTag("ms-MY")

fun hasPerm(ctx: Context, p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED

/** Langkah hari ini dari pengira langkah sistem. */
object Steps : SensorEventListener {
    var today by mutableIntStateOf(-1)
        private set
    private var running = false

    fun start(ctx: Context) {
        if (running || !hasPerm(ctx, Manifest.permission.ACTIVITY_RECOGNITION)) return
        val sm = ctx.getSystemService(SensorManager::class.java) ?: return
        val s = sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) ?: return
        sm.registerListener(this, s, SensorManager.SENSOR_DELAY_UI)
        running = true
    }

    fun stop(ctx: Context) {
        if (!running) return
        ctx.getSystemService(SensorManager::class.java)?.unregisterListener(this)
        running = false
    }

    override fun onSensorChanged(e: SensorEvent) {
        val total = e.values[0].toInt()
        val day = LocalDate.now().toString()
        if (Store.stepDay != day || total < Store.stepBase) Store.edit {
            stepDay = day
            stepBase = total
        }
        today = total - Store.stepBase
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}

object Torch {
    var on by mutableStateOf(false)
        private set
    private var registered = false

    fun toggle(ctx: Context) {
        val cm = ctx.getSystemService(CameraManager::class.java) ?: return
        val id = cm.cameraIdList.firstOrNull {
            cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return
        if (!registered) {
            cm.registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    if (cameraId == id) on = enabled
                }
            }, null)
            registered = true
        }
        runCatching { cm.setTorchMode(id, !on) }
    }
}

data class CalEvent(val title: String, val time: String)

@Composable
fun Dashboard() {
    val ctx = LocalContext.current
    val now = rememberNow()
    val greet = when (now.hour) {
        in 5..11 -> "Selamat pagi"
        in 12..14 -> "Selamat tengah hari"
        in 15..18 -> "Selamat petang"
        else -> "Selamat malam"
    }
    var calOk by remember { mutableStateOf(hasPerm(ctx, Manifest.permission.READ_CALENDAR)) }
    var stepOk by remember { mutableStateOf(hasPerm(ctx, Manifest.permission.ACTIVITY_RECOGNITION)) }
    val calReq = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { calOk = it }
    val stepReq = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        stepOk = it
        if (it) Steps.start(ctx)
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(Modifier.height(4.dp))
        Text(greet, style = txt(28.sp, FontWeight.SemiBold))
        Text(now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", MS)), style = txt(14.sp))

        // Panel pantas
        Card {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Quick(Icons.Rounded.Wifi, "Internet") { open(ctx, Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)) }
                Quick(IcoVolume, "Bunyi") { open(ctx, Intent(Settings.Panel.ACTION_VOLUME)) }
                Quick(Icons.Rounded.Bluetooth, "Bluetooth") { open(ctx, Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
                Quick(if (Torch.on) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff, if (Torch.on) "Lampu: ON" else "Lampu") { Torch.toggle(ctx) }
                Quick(Icons.Rounded.Tune, "Panel") { Ui.control = true }
            }
        }

        // Cuaca ikut jam
        Weather.data?.let { d ->
            Card {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Glyph(wxVector(d.code), wxLabel(d.code), 30.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("${d.temp}°", style = txt(30.sp, FontWeight.Light))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("${Store.place} · ${wxLabel(d.code)}", style = txt(13.sp, FontWeight.Medium))
                            Text("Lembap ${d.humidity}% · Angin ${d.wind} km/j · T:${d.max}° R:${d.min}°", style = txt(11.sp))
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth()) {
                        d.hourly.forEach { h ->
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(h.time, style = txt(10.sp))
                                Glyph(wxVector(h.code), null, 18.dp, modifier = Modifier.padding(vertical = 2.dp))
                                Text("${h.temp}°", style = txt(12.sp, FontWeight.Medium))
                            }
                        }
                    }
                }
            }
        }

        // Media
        Island.media?.let { m ->
            Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(m.title, style = txt(15.sp, FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (m.artist.isNotBlank()) Text(m.artist, style = txt(12.sp), maxLines = 1)
                    }
                    IconTap(Icons.Rounded.SkipPrevious, "Lagu sebelum", 24.dp) { Island.prev() }
                    IconTap(if (m.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (m.playing) "Jeda" else "Main", 26.dp) { Island.toggle() }
                    IconTap(Icons.Rounded.SkipNext, "Lagu seterusnya", 24.dp) { Island.next() }
                }
            }
        }

        // Langkah
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Glyph(IcoWalk, null, 26.dp)
                Spacer(Modifier.width(12.dp))
                if (stepOk) {
                    Column {
                        Text(if (Steps.today >= 0) "${Steps.today} langkah" else "Mengira…", style = txt(20.sp, FontWeight.SemiBold))
                        Text("hari ini", style = txt(12.sp))
                    }
                } else {
                    Text(
                        "Benarkan pengiraan langkah",
                        style = txt(14.sp, FontWeight.Medium, accent()),
                        modifier = Modifier.elastic({ stepReq.launch(Manifest.permission.ACTIVITY_RECOGNITION) }),
                    )
                }
            }
        }

        // Kalendar hari ini
        Card {
            Column {
                Text("Hari ini", style = txt(13.sp, FontWeight.SemiBold, accent()))
                Spacer(Modifier.height(6.dp))
                if (!calOk) {
                    Text(
                        "Benarkan akses kalendar",
                        style = txt(14.sp, FontWeight.Medium, accent()),
                        modifier = Modifier.elastic({ calReq.launch(Manifest.permission.READ_CALENDAR) }),
                    )
                } else {
                    val events by produceState(emptyList<CalEvent>(), calOk, now.hour) { value = todayEvents(ctx) }
                    if (events.isEmpty()) Text("Tiada acara", style = txt(13.sp))
                    events.forEach { e ->
                        Row(Modifier.padding(vertical = 3.dp)) {
                            Text(e.time, style = txt(13.sp, FontWeight.Medium), modifier = Modifier.width(64.dp))
                            Text(e.title, style = txt(13.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Nota pantas
        Card {
            Column {
                Text("Nota pantas", style = txt(13.sp, FontWeight.SemiBold, accent()))
                Spacer(Modifier.height(6.dp))
                var note by remember { mutableStateOf(Store.notes) }
                LaunchedEffect(note) {
                    delay(600)
                    if (note != Store.notes) Store.edit { notes = note }
                }
                BasicTextField(
                    value = note,
                    onValueChange = { note = it },
                    textStyle = txt(14.sp),
                    cursorBrush = SolidColor(accent()),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 90.dp)
                        .background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    decorationBox = { inner ->
                        Box {
                            if (note.isEmpty()) Text("Tulis sesuatu…", style = txt(14.sp, color = Backdrop.on.copy(alpha = 0.5f)))
                            inner()
                        }
                    },
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    GlassBox(Modifier.fillMaxWidth(), corner = 24.dp) {
        Box(Modifier.padding(16.dp)) { content() }
    }
}

@Composable
private fun Quick(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(
        Modifier.sizeIn(minWidth = 56.dp, minHeight = 56.dp).elastic(onClick, label = label).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Glyph(icon, null, 22.dp)
        Spacer(Modifier.height(6.dp))
        Text(label, style = txt(12.sp), maxLines = 1)
    }
}

private fun open(ctx: Context, i: Intent) {
    runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

private suspend fun todayEvents(ctx: Context): List<CalEvent> = withContext(Dispatchers.IO) {
    runCatching {
        val zone = ZoneId.systemDefault()
        val start = LocalDate.now().atStartOfDay(zone).toInstant().toEpochMilli()
        val end = start + 24 * 3600 * 1000L
        val b = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(b, start)
        ContentUris.appendId(b, end)
        ctx.contentResolver.query(
            b.build(),
            arrayOf(CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN, CalendarContract.Instances.ALL_DAY),
            null, null, "${CalendarContract.Instances.BEGIN} ASC",
        )?.use { c ->
            val out = mutableListOf<CalEvent>()
            val fmt = DateTimeFormatter.ofPattern("HH:mm")
            while (c.moveToNext() && out.size < 6) {
                val allDay = c.getInt(2) == 1
                val t = if (allDay) "Sehari" else Instant.ofEpochMilli(c.getLong(1)).atZone(zone).format(fmt)
                out.add(CalEvent(c.getString(0) ?: "(tiada tajuk)", t))
            }
            out
        } ?: emptyList()
    }.getOrDefault(emptyList())
}
