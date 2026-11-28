package com.ketick.origin

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Bolt
import android.text.format.DateFormat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val MS = Locale.forLanguageTag("ms-MY")

@Composable
fun rememberNow(): LocalDateTime {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1000L - System.currentTimeMillis() % 1000L)
        }
    }
    return now
}

/** Pintu masuk semua widget. */
@Composable
fun WidgetView(c: Cell, onLong: () -> Unit) {
    val wide = c.w >= 4
    when (c.widget) {
        WidgetType.STACK -> SmartStack(wide, onLong)
        WidgetType.CLOCK -> GlassCard(onLong = onLong) { ClockFace(wide) }
        WidgetType.WEATHER -> GlassCard(onLong = onLong) { WeatherFace(wide) }
        WidgetType.BATTERY -> GlassCard(onLong = onLong) { BatteryFace(wide) }
        WidgetType.FLIP_TIME -> FlipCard(onLong, front = { ClockFace(wide) }, back = { CalendarFace() })
        WidgetType.FLIP_POWER -> FlipCard(onLong, front = { BatteryFace(wide) }, back = { StorageFace() })
        WidgetType.SUGGEST -> GlassCard(onLong = onLong) { SuggestFace(c.h >= 2) }
        null -> Unit
    }
}

@Composable
fun BoxScope.SuggestFace(labels: Boolean) {
    val ctx = LocalContext.current
    val apps = Suggest.list.take(5)
    if (apps.isEmpty()) {
        Text("Cadangan akan muncul selepas anda guna beberapa app.", style = txt(12.sp), modifier = Modifier.align(Alignment.CenterStart))
        return
    }
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        apps.forEach { a ->
            Box(Modifier.weight(1f).fillMaxHeight()) {
                AppIconCell(a, onClick = { Apps.launch(ctx, a.key) }, onLong = { drawerSheet(ctx, a) }, label = labels, size = 46.dp)
            }
        }
    }
}

@Composable
fun GlassCard(onClick: () -> Unit = {}, onLong: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    GlassBox(Modifier.fillMaxSize().elastic(onClick, onLong), corner = 26.dp, elevation = 12.dp) {
        Box(Modifier.fillMaxSize().padding(14.dp), content = content)
    }
}

// ---------- #8 Flip Card ----------

@Composable
fun FlipCard(onLong: () -> Unit, front: @Composable BoxScope.() -> Unit, back: @Composable BoxScope.() -> Unit) {
    var flipped by remember { mutableStateOf(false) }
    val rot by animateFloatAsState(
        if (flipped) 180f else 0f,
        spring(dampingRatio = 0.62f, stiffness = 140f),
        label = "flip",
    )
    val density = LocalDensity.current.density
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                rotationY = rot
                cameraDistance = 14f * density
            },
    ) {
        if (rot <= 90f) {
            GlassCard(onClick = { flipped = !flipped }, onLong = onLong, content = front)
        } else {
            Box(Modifier.fillMaxSize().graphicsLayer { rotationY = 180f }) {
                GlassCard(onClick = { flipped = !flipped }, onLong = onLong, content = back)
            }
        }
    }
}

// ---------- #7 Smart Stack ----------

/** Halaman stack ikut waktu: pagi cuaca, tengah hari kalendar, petang bateri, malam jam. */
private fun autoPage(): Int = when (LocalTime.now().hour) {
    in 6..11 -> 0
    in 12..17 -> 3
    in 18..22 -> 2
    else -> 1
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SmartStack(wide: Boolean, onLong: () -> Unit) {
    // #8 Bila muzik/pemasa aktif, muncul halaman "Langsung" dan stack berubah bentuk.
    val live = Look.morph && (Island.media?.playing == true || Island.timer != null)
    val count = if (live) 5 else 4
    val state = rememberPagerState(initialPage = autoPage()) { count }
    LaunchedEffect(live) {
        if (live) state.animateScrollToPage(4) else if (state.currentPage >= 4) state.animateScrollToPage(autoPage())
    }
    val corner by animateDpAsState(if (live) 40.dp else 26.dp, spring(dampingRatio = 0.5f, stiffness = 200f), label = "corner")
    val pop by animateFloatAsState(if (live) 1.035f else 1f, spring(dampingRatio = 0.45f, stiffness = 220f), label = "pop")
    var lastTouch by remember { mutableLongStateOf(0L) }
    LaunchedEffect(state.isScrollInProgress) {
        if (state.isScrollInProgress) lastTouch = System.currentTimeMillis()
    }
    // Putar sendiri ikut waktu jika pengguna tak sentuh 5 minit.
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            if (System.currentTimeMillis() - lastTouch > 5 * 60_000) {
                val t = autoPage()
                if (t != state.currentPage) {
                    if (Look.reduced) state.scrollToPage(t) else state.animateScrollToPage(t)
                }
            }
        }
    }
    GlassBox(
        Modifier.fillMaxSize().graphicsLayer {
            scaleX = pop
            scaleY = pop
        },
        corner = corner,
        tint = if (live) accent().copy(alpha = 0.28f) else null,
        elevation = 12.dp,
    ) {
        VerticalPager(state, Modifier.fillMaxSize()) { i ->
            Box(
                Modifier
                    .fillMaxSize()
                    .combinedClickable(onClick = {}, onLongClick = onLong)
                    .padding(start = 14.dp, top = 14.dp, bottom = 14.dp, end = 24.dp),
            ) {
                when (i) {
                    0 -> WeatherFace(wide)
                    1 -> ClockFace(wide)
                    2 -> BatteryFace(wide)
                    3 -> CalendarFace()
                    else -> LiveFace(wide)
                }
            }
        }
        Column(
            Modifier.align(Alignment.CenterEnd).padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            repeat(count) { i ->
                Box(
                    Modifier
                        .size(width = 4.dp, height = if (i == state.currentPage) 12.dp else 4.dp)
                        .clip(CircleShape)
                        .background(Backdrop.on.copy(alpha = if (i == state.currentPage) 0.9f else 0.35f)),
                )
            }
        }
    }
}

// ---------- Muka widget ----------

/** Halaman "Langsung": muzik atau pemasa. */
@Composable
fun LiveFace(wide: Boolean) {
    val m = Island.media
    val t = Island.timer
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(t) {
        while (t != null) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        if (m != null) {
            Text("SEDANG DIMAINKAN", style = txt(10.sp, FontWeight.Bold, accent()))
            Text(m.title, style = txt(if (wide) 20.sp else 15.sp, FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (m.artist.isNotBlank()) Text(m.artist, style = txt(12.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconTap(Icons.Rounded.SkipPrevious, "Lagu sebelum", 24.dp) { Island.prev() }
                IconTap(if (m.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (m.playing) "Jeda" else "Main", 26.dp) { Island.toggle() }
                IconTap(Icons.Rounded.SkipNext, "Lagu seterusnya", 24.dp) { Island.next() }
            }
        } else if (t != null) {
            val ms = (if (t.countDown) t.base - now else now - t.base).coerceAtLeast(0) / 1000
            IconText(Icons.Rounded.Timer, t.app.uppercase(), txt(12.sp, FontWeight.Bold, accent()), 14.dp)
            Text("%02d:%02d".format(ms / 60, ms % 60), style = txt(if (wide) 48.sp else 36.sp, FontWeight.Light))
            if (t.title.isNotBlank()) Text(t.title, style = txt(12.sp), maxLines = 1)
        }
    }
}

@Composable
fun ClockFace(wide: Boolean) {
    val ctx = LocalContext.current
    val now = rememberNow()
    val time = now.format(DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(ctx)) "HH:mm" else "h:mm"))
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        Text(time, style = txt(if (wide) 64.sp else 44.sp, FontWeight.Light))
        Text(
            now.format(DateTimeFormatter.ofPattern(if (wide) "EEEE, d MMMM yyyy" else "EEEE, d MMM", MS)),
            style = txt(13.sp, FontWeight.Medium),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun WeatherFace(wide: Boolean) {
    val d = Weather.data
    Row(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Text(Store.place, style = txt(13.sp, FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(d?.let { "${it.temp}°" } ?: "--°", style = txt(42.sp, FontWeight.Light))
            Spacer(Modifier.weight(1f))
            IconText(d?.let { wxVector(it.code) }, d?.let { wxLabel(it.code) } ?: "Memuat…", txt(12.sp, FontWeight.Medium))
            if (d != null) Text("T:${d.max}°  R:${d.min}°", style = txt(11.sp))
        }
        if (wide && d != null) {
            Row(Modifier.weight(1.4f).fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
                d.hourly.take(5).forEach { h ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(h.time, style = txt(10.sp))
                        Spacer(Modifier.height(4.dp))
                        Glyph(wxVector(h.code), null, 18.dp)
                        Spacer(Modifier.height(4.dp))
                        Text("${h.temp}°", style = txt(12.sp, FontWeight.Medium))
                    }
                }
            }
        }
    }
}

@Composable
private fun Ring(pct: Int, color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val sw = 9.dp.toPx()
        val inset = sw / 2
        val s = Size(size.width - sw, size.height - sw)
        drawArc(Color.White.copy(alpha = 0.2f), 0f, 360f, false, Offset(inset, inset), s, style = Stroke(sw))
        drawArc(color, -90f, 360f * pct / 100f, false, Offset(inset, inset), s, style = Stroke(sw, cap = StrokeCap.Round))
    }
}

@Composable
fun BatteryFace(wide: Boolean) {
    val ctx = LocalContext.current
    val pct = Power.pct
    val col = when {
        Power.charging -> Tok.success
        pct <= 20 -> Tok.warning
        else -> accent()
    }
    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.fillMaxHeight().aspectRatio(1f), contentAlignment = Alignment.Center) {
            Ring(pct, col, Modifier.fillMaxSize())
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$pct%", style = txt(20.sp, FontWeight.SemiBold))
                if (Power.charging) {
                    IconText(Icons.Rounded.Bolt, "Cas", txt(12.sp), 14.dp)
                } else {
                    Text("Bateri", style = txt(12.sp))
                }
            }
        }
        if (wide) {
            Spacer(Modifier.width(16.dp))
            val (su, st) = remember { Power.storage() }
            val (ru, rt) = remember { Power.ram(ctx) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Bar("Storan", su.toFloat() / st, "${gb(su)} / ${gb(st)}")
                Bar("RAM", ru.toFloat() / rt, "${gb(ru)} / ${gb(rt)}")
            }
        }
    }
}

@Composable
private fun Bar(label: String, frac: Float, value: String) {
    Column {
        Row {
            Text(label, style = txt(11.sp, FontWeight.Medium), modifier = Modifier.weight(1f))
            Text(value, style = txt(10.sp))
        }
        Spacer(Modifier.height(4.dp))
        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.2f))) {
            Box(Modifier.fillMaxWidth(frac.coerceIn(0f, 1f)).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(accent()))
        }
    }
}

@Composable
fun StorageFace() {
    val ctx = LocalContext.current
    val (su, st) = remember { Power.storage() }
    val (ru, rt) = remember { Power.ram(ctx) }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
        Bar("Storan", su.toFloat() / st, gb(st - su) + " kosong")
        Bar("RAM", ru.toFloat() / rt, gb(rt - ru) + " bebas")
    }
}

@Composable
fun CalendarFace() {
    val today = LocalDate.now()
    // Minggu bermula Isnin.
    val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
    val names = listOf("I", "S", "R", "K", "J", "S", "A")
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
        Column {
            Text(
                today.format(DateTimeFormatter.ofPattern("EEEE", MS)).uppercase(),
                style = txt(12.sp, FontWeight.SemiBold, accent()).copy(letterSpacing = 1.5.sp),
                maxLines = 1,
            )
            Text("${today.dayOfMonth}", style = txt(40.sp, FontWeight.Light).copy(lineHeight = 42.sp))
            Text(today.format(DateTimeFormatter.ofPattern("MMMM yyyy", MS)), style = txt(12.sp), maxLines = 1)
        }
        Row(Modifier.fillMaxWidth()) {
            (0 until 7).forEach { i ->
                val d = monday.plusDays(i.toLong())
                val isToday = d == today
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(names[i], style = txt(12.sp, FontWeight.Medium, Backdrop.on.copy(alpha = 0.6f)))
                    Box(
                        Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(if (isToday) accent() else Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "${d.dayOfMonth}",
                            style = txt(12.sp, if (isToday) FontWeight.Bold else FontWeight.Normal, if (isToday) Color.White else Backdrop.on),
                        )
                    }
                }
            }
        }
    }
}
