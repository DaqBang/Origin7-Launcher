package com.ketick.origin

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.ui.graphics.vector.ImageVector
import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.exp
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.zIndex
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import kotlin.math.roundToInt

@Composable
fun HomeScreen(apps: List<AppEntry>, active: Boolean) {
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val byKey = remember(apps) { apps.associateBy { it.key } }
    // #20 halaman 0 = skrin -1 bila aktif.
    val off = if (Store.minusOne) 1 else 0
    val pager = key(off) { rememberPagerState(initialPage = off) { Store.pages + off } }
    val activeU by rememberUpdatedState(active)
    val pageU by rememberUpdatedState(pager.currentPage - off)
    val swipePx = with(density) { 80.dp.toPx() }

    // #7 Mod konteks bertukar: lompat ke halaman konteks.
    LaunchedEffect(Ui.moodTick) {
        if (Ui.moodTick > 0 && Store.contexts) {
            val gp = (Store.moodPage[Ui.mood] ?: 0).coerceIn(0, Store.pages - 1)
            pager.animateScrollToPage(off + gp)
        }
    }

    // Alternatif bukan-leret ke skrin -1 (dari menu home).
    LaunchedEffect(Ui.dashTick) {
        if (Ui.dashTick > 0 && off == 1) pager.animateScrollToPage(0)
    }

    // Butang Home semasa di home: balik ke halaman pertama.
    LaunchedEffect(Ui.homeTick) {
        if (Ui.homeTick > 0) {
            val gp = if (Store.contexts) (Store.moodPage[Ui.mood] ?: 0).coerceIn(0, Store.pages - 1) else 0
            pager.animateScrollToPage(off + gp)
        }
    }

    val zonePx = with(density) { 84.dp.toPx() }
    val firePx = with(density) { 110.dp.toPx() }
    val tapSlop = with(density) { 48.dp.toPx() }
    var drag by remember { mutableStateOf<CornerDrag?>(null) }
    val editScale by animateFloatAsState(if (Ui.edit) 0.84f else 1f, spring(dampingRatio = 0.7f, stiffness = 300f), label = "edit")

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var lastTap = 0L
                var lastPos = Offset.Zero
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (!activeU) return@awaitEachGesture
                    Ripples.add(down.position)
                    val start = down.position
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()

                    // #23 Gestur bucu: tangkap awal supaya pager tak bergerak.
                    val corner = if (Ui.edit || Ui.moving != null) null
                    else cornerAt(start, w, h, zonePx)?.takeIf { !Store.corners[it].isNullOrEmpty() }
                    if (corner != null) {
                        down.consume()
                        var armed = false
                        while (true) {
                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            ch.consume()
                            val dist = (ch.position - start).getDistance()
                            val nowArmed = dist > firePx
                            if (nowArmed && !armed && Store.haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            armed = nowArmed
                            drag = if (dist > viewConfiguration.touchSlop) CornerDrag(corner, cornerOrigin(corner, w, h), dist, armed) else null
                            if (!ch.pressed) break
                        }
                        drag = null
                        if (armed) Gestures.runCorner(ctx, corner)
                        return@awaitEachGesture
                    }

                    var pos = start
                    var consumed = false
                    var upTime = down.uptimeMillis
                    var pinch0 = 0f
                    var pinch = 1f
                    while (true) {
                        val ev = awaitPointerEvent()
                        val pressed = ev.changes.filter { it.pressed }
                        if (pressed.size >= 2) {
                            val d = (pressed[0].position - pressed[1].position).getDistance()
                            if (pinch0 == 0f) pinch0 = d else if (pinch0 > 0f) pinch = d / pinch0
                        }
                        ev.changes.firstOrNull { it.id == down.id }?.let { ch ->
                            pos = ch.position
                            upTime = ch.uptimeMillis
                            if (ch.isConsumed) consumed = true
                        }
                        if (pressed.isEmpty()) break
                    }
                    // Cubit masuk = mod edit, cubit keluar = keluar.
                    if (pinch0 > 0f) {
                        if (pinch < 0.75f) Ui.edit = true else if (pinch > 1.3f) Ui.edit = false
                        return@awaitEachGesture
                    }
                    if (consumed || Ui.moving != null) return@awaitEachGesture
                    val d = pos - start
                    val still = d.getDistance() < viewConfiguration.touchSlop
                    val dur = upTime - down.uptimeMillis
                    when {
                        still && dur > 500 && pageU >= 0 -> {
                            if (Store.haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            homeSheet(ctx, pageU)
                        }
                        still && dur < 260 -> {
                            // #22 Ketuk dua kali.
                            if (upTime - lastTap < 330 && (pos - lastPos).getDistance() < tapSlop) {
                                lastTap = 0L
                                if (!Ui.edit) Gestures.perform(ctx, Store.dblTap)
                            } else {
                                lastTap = upTime
                                lastPos = pos
                            }
                        }
                        Ui.edit -> Unit
                        abs(d.y) > swipePx && abs(d.y) > abs(d.x) * 1.4f -> {
                            if (d.y < 0) Ui.screen = Screen.DRAWER else Gestures.perform(ctx, Store.swipeDown)
                        }
                    }
                }
            },
    ) {
        // Halang gestur "back" sistem di bucu yang ada tindakan.
        Corner.entries.forEach { c ->
            if (!Store.corners[c].isNullOrEmpty()) Box(Modifier.align(c.alignment()).size(84.dp).systemGestureExclusion())
        }

        Column(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = editScale
                    scaleY = editScale
                }
                .systemBarsPadding(),
        ) {
            if (Store.island) Spacer(Modifier.height(52.dp))
            HorizontalPager(
                state = pager,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                beyondViewportPageCount = 1,
            ) { page ->
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val o = (pager.currentPage - page) + pager.currentPageOffsetFraction
                            pageFx(o)
                        }
                        .then(
                            if (Ui.edit) {
                                Modifier
                                    .padding(4.dp)
                                    .border(1.5.dp, Backdrop.on.copy(alpha = 0.45f), RoundedCornerShape(28.dp))
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    if (page < off) {
                        Dashboard()
                    } else {
                        Column(Modifier.fillMaxSize()) {
                            // #5 Gaya majalah: tipografi besar di halaman pertama.
                            if (Store.homeStyle == HomeStyle.MAGAZINE && page - off == 0) MagazineHeader()
                            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 10.dp)) {
                                val cw = constraints.maxWidth / Store.cols.toFloat()
                                val ch = constraints.maxHeight / Store.rows.toFloat()
                                PageGrid(page - off, cw, ch, byKey)
                            }
                        }
                    }
                }
            }
            PageDots(pager)
            DockBar(byKey)
        }
        Box(Modifier.statusBarsPadding()) { IslandView() }
        MoveBanner()
        if (Ui.edit) EditBar(ctx, pageU)

        drag?.let { dr ->
            val col = if (dr.armed) accent() else Backdrop.on
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(col.copy(alpha = 0.12f), radius = dr.dist, center = dr.origin)
                drawCircle(col, radius = dr.dist, center = dr.origin, style = Stroke(2.dp.toPx()))
                drawCircle(
                    col.copy(alpha = 0.5f),
                    radius = firePx,
                    center = dr.origin,
                    style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))),
                )
            }
            GlassBox(Modifier.align(Alignment.Center), corner = 22.dp, tint = Color.Black.copy(alpha = 0.5f)) {
                Text(
                    (if (dr.armed) "Lepas › " else "Tarik › ") + cornerLabel(Store.corners[dr.corner] ?: "", byKey),
                    style = txt(15.sp, FontWeight.SemiBold, Color.White),
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                )
            }
        }
    }
}

private data class CornerDrag(val corner: Corner, val origin: Offset, val dist: Float, val armed: Boolean)

/** Bar mod edit (cubit masuk). */
@Composable
private fun EditBar(ctx: Context, page: Int) {
    Box(Modifier.fillMaxSize().systemBarsPadding().padding(bottom = 12.dp), contentAlignment = Alignment.BottomCenter) {
        GlassBox(corner = 28.dp, tint = Color.Black.copy(alpha = 0.5f)) {
            Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                EditBtn(Icons.Rounded.Widgets, "Widget") {
                    Ui.sheet = Sheet("Widget", WidgetType.entries.map { t -> SheetAction(t.label) { Layout.addWidget(t, page.coerceAtLeast(0)) } })
                }
                EditBtn(Icons.Rounded.Wallpaper, "Wallpaper") { wallpaperSheet() }
                EditBtn(Icons.Rounded.Add, "Halaman") { Store.edit { pages += 1 } }
                EditBtn(Icons.Rounded.Settings, "Tetapan") {
                    Ui.edit = false
                    Ui.screen = Screen.SETTINGS
                }
                EditBtn(Icons.Rounded.Check, "Siap") { Ui.edit = false }
            }
        }
    }
}

@Composable
private fun EditBtn(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(Modifier.elastic(onClick, label = label).padding(horizontal = 10.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Glyph(icon, null, 22.dp, Color.White)
        Spacer(Modifier.height(4.dp))
        Text(label, style = txt(12.sp, color = Color.White))
    }
}

// ---------- #12 Peralihan halaman ----------

private fun GraphicsLayerScope.pageFx(raw: Float) {
    // Halaman sepenuhnya di luar skrin: jangan transform. Jika tidak, ia ditarik
    // ke tengah secara halimunan dan mencuri sentuhan (bug toolbar Copy/Paste).
    if (abs(raw) >= 0.999f) return
    val o = raw.coerceIn(-1f, 1f)
    val a = abs(o)
    when (Look.pageFx) {
        PageFx.NONE -> Unit
        PageFx.DEPTH -> if (o > 0f) {
            // Halaman keluar tenggelam ke belakang.
            translationX = size.width * o
            alpha = 1f - o
            val s = 1f - 0.22f * o
            scaleX = s
            scaleY = s
        }
        PageFx.CUBE -> {
            cameraDistance = 14f * density
            transformOrigin = TransformOrigin(if (o > 0f) 1f else 0f, 0.5f)
            rotationY = -70f * o
        }
        PageFx.FLIP -> {
            cameraDistance = 16f * density
            translationX = size.width * o
            rotationY = 180f * o
            alpha = if (a < 0.5f) 1f else 0f
        }
        PageFx.CAROUSEL -> {
            val s = 1f - 0.16f * a
            scaleX = s
            scaleY = s
            alpha = 1f - 0.35f * a
            cameraDistance = 14f * density
            rotationY = 22f * o
        }
    }
}

// ---------- Grid halaman (#5) ----------

@Composable
private fun PageGrid(page: Int, cw: Float, ch: Float, byKey: Map<String, AppEntry>) {
    val ctx = LocalContext.current
    Box(Modifier.fillMaxSize()) {
        Store.cells.filter { it.page == page }.forEach { c ->
            key(c.id) {
                CellBox(c, cw, ch) {
                    when (c.type) {
                        CellType.APP -> c.app?.let { byKey[it] }?.let { app ->
                            AppIconCell(app, onClick = { Apps.launch(ctx, app.key) }, onLong = { appSheet(ctx, c, app) })
                        }
                        CellType.FOLDER -> FolderCell(c, byKey)
                        CellType.WIDGET -> WidgetView(c) { widgetSheet(c) }
                    }
                }
            }
        }
        Ui.moving?.let { MoveTargets(page, cw, ch, it) }
    }
}

@Composable
private fun CellBox(c: Cell, cw: Float, ch: Float, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val target = IntOffset((c.x * cw).roundToInt(), (c.y * ch).roundToInt())
    val off by animateIntOffsetAsState(target, spring(dampingRatio = 0.62f, stiffness = 320f), label = "pos")
    val w = with(density) { (c.w * cw).toDp() }
    val h = with(density) { (c.h * ch).toDp() }
    val w2 by animateDpAsState(w, spring(dampingRatio = 0.7f, stiffness = 300f), label = "w")
    val h2 by animateDpAsState(h, spring(dampingRatio = 0.7f, stiffness = 300f), label = "h")

    // #10 Lantunan bila kembali ke home.
    val enter = remember { Animatable(1f) }
    LaunchedEffect(Ui.enterTick) {
        if (Ui.enterTick > 0) {
            enter.snapTo(0.88f)
            enter.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 260f))
        }
    }
    val moving = Ui.moving == c.id
    val depthPx = with(density) {
        when (c.type) {
            CellType.WIDGET -> 12.dp
            CellType.FOLDER -> 9.dp
            CellType.APP -> 6.dp
        }.toPx()
    }
    val pulse = if (moving) {
        val t = rememberInfiniteTransition(label = "pulse")
        t.animateFloat(0.45f, 1f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "a").value
    } else {
        1f
    }
    Box(
        Modifier
            .offset { off }
            .size(w2, h2)
            .graphicsLayer {
                scaleX = enter.value
                scaleY = enter.value
                alpha = pulse
                // #3 Lapisan bergerak ikut kecondongan (lebih dekat = lebih jauh bergerak).
                if (Look.depth3d) {
                    val t = Tilt.offset
                    translationX = -t.x * depthPx
                    translationY = -t.y * depthPx
                }
            }
            .padding(if (c.type == CellType.APP || (c.type == CellType.FOLDER && c.w == 1)) 0.dp else 6.dp),
    ) { content() }
}

@Composable
private fun MoveTargets(page: Int, cw: Float, ch: Float, id: String) {
    val c = Layout.get(id) ?: return
    val density = LocalDensity.current
    val cwDp = with(density) { cw.toDp() }
    val chDp = with(density) { ch.toDp() }
    for (y in 0 until Store.rows) for (x in 0 until Store.cols) {
        if (!Layout.fits(page, x, y, c.w, c.h, id)) continue
        Box(
            Modifier
                .offset { IntOffset((x * cw).roundToInt(), (y * ch).roundToInt()) }
                .size(cwDp, chDp)
                .padding(5.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, Backdrop.on.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                .clickable {
                    Layout.move(id, page, x, y)
                    Ui.moving = null
                },
        )
    }
}

@Composable
private fun MoveBanner() {
    if (Ui.moving == null) return
    Box(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 6.dp), contentAlignment = Alignment.TopCenter) {
        GlassBox(corner = 22.dp, tint = Color.Black.copy(alpha = 0.55f)) {
            Row(Modifier.padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Ketik petak bergaris · leret halaman", style = txt(13.sp, color = Color.White))
                Spacer(Modifier.width(14.dp))
                Text(
                    "Batal",
                    style = txt(13.sp, FontWeight.SemiBold, accent()),
                    modifier = Modifier.clickable { Ui.moving = null },
                )
            }
        }
    }
}

@Composable
private fun PageDots(pager: PagerState) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val off = if (Store.minusOne) 1 else 0
        repeat(Store.pages + off) { i ->
            val cur = i == pager.currentPage
            val w by animateDpAsState(if (cur) 16.dp else 6.dp, spring(dampingRatio = 0.6f, stiffness = 400f), label = "dot")
            Box(
                Modifier
                    .padding(horizontal = 3.dp)
                    .size(width = w, height = 6.dp)
                    .clip(CircleShape)
                    .background(Backdrop.on.copy(alpha = if (cur) 0.95f else 0.35f)),
            )
        }
    }
}

/** #4 Dock membesar ala macOS + leret laju ke kiri = Vault + gosok & lepas = buka app. */
@Composable
private fun DockBar(byKey: Map<String, AppEntry>) {
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val apps = dockKeys().mapNotNull { byKey[it] }
    val icon = Store.iconSize.dp
    val slotPx = with(density) { (icon + 10.dp).toPx() }
    val flingPx = with(density) { 90.dp.toPx() }
    var fingerX by remember { mutableStateOf<Float?>(null) }
    var widthPx by remember { mutableFloatStateOf(0f) }
    val appsU by rememberUpdatedState(apps)

    fun center(i: Int, n: Int): Float {
        val gap = (widthPx - n * slotPx) / (n + 1)
        return gap * (i + 1) + slotPx * i + slotPx / 2
    }

    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .height(icon + 30.dp)
            .onSizeChanged { widthPx = it.width.toFloat() }
            .graphicsLayer {
                if (Look.depth3d) {
                    translationX = -Tilt.offset.x * 3.dp.toPx()
                    translationY = -Tilt.offset.y * 3.dp.toPx()
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val t0 = down.uptimeMillis
                    val x0 = down.position.x
                    if (Look.dockMagnify) fingerX = x0
                    var owned = false
                    var last = down.position
                    var lastT = t0
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        last = ch.position
                        lastT = ch.uptimeMillis
                        if (Look.dockMagnify) fingerX = last.x
                        if (!owned && abs(last.x - x0) > viewConfiguration.touchSlop) owned = true
                        if (owned) ch.consume()
                        if (!ch.pressed) break
                    }
                    fingerX = null
                    if (!owned) return@awaitEachGesture
                    val dx = last.x - x0
                    val list = appsU
                    if (dx < -flingPx && lastT - t0 < 450) {
                        Vault.open(ctx)
                    } else if (Look.dockMagnify && list.isNotEmpty()) {
                        val i = list.indices.minByOrNull { abs(center(it, list.size) - last.x) } ?: return@awaitEachGesture
                        if (abs(center(i, list.size) - last.x) < slotPx * 0.7f) {
                            Ui.launchFrom = null
                            Apps.launch(ctx, list[i].key)
                        }
                    }
                }
            },
    ) {
        GlassBox(Modifier.matchParentSize(), corner = 32.dp, elevation = 14.dp) {}
        if (apps.isEmpty()) {
            Text(
                "Dock kosong · tekan lama app > Tambah ke dock",
                style = txt(12.sp),
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 16.dp),
            )
        } else {
            Row(
                Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                apps.forEachIndexed { i, a ->
                    key(a.key) {
                        val fx = fingerX
                        val target = if (fx == null || widthPx == 0f) {
                            1f
                        } else {
                            val d = (fx - center(i, apps.size)) / (slotPx * 1.1f)
                            1f + 0.5f * exp(-d * d)
                        }
                        val sc by animateFloatAsState(target, spring(dampingRatio = 0.6f, stiffness = 520f), label = "mag")
                        Box(
                            Modifier
                                .size(icon + 10.dp)
                                .zIndex(sc)
                                .graphicsLayer {
                                    scaleX = sc
                                    scaleY = sc
                                    transformOrigin = TransformOrigin(0.5f, 1f)
                                },
                        ) {
                            AppIconCell(a, onClick = { Apps.launch(ctx, a.key) }, onLong = { dockSheet(ctx, a) }, label = false)
                            if (fx != null && sc > 1.32f) {
                                Text(
                                    a.label,
                                    style = txt(9.sp, FontWeight.Medium, Color.White),
                                    maxLines = 1,
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .offset(y = (-18).dp)
                                        .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** #5 Kepala gaya majalah. */
@Composable
private fun MagazineHeader() {
    val now = rememberNow()
    val ms = java.util.Locale.forLanguageTag("ms-MY")
    val wx = Weather.data
    Column(
        Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.36f)
            .graphicsLayer {
                if (Look.depth3d) {
                    translationX = -Tilt.offset.x * 16.dp.toPx()
                    translationY = -Tilt.offset.y * 16.dp.toPx()
                }
            }
            .padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            now.format(java.time.format.DateTimeFormatter.ofPattern("EEEE", ms)).uppercase(),
            style = txt(18.sp, FontWeight.Black, accent()).copy(letterSpacing = 6.sp),
        )
        Text(
            now.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")),
            style = txt(104.sp, FontWeight.Thin).copy(letterSpacing = (-4).sp, lineHeight = 104.sp),
        )
        Text(
            now.format(java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy", ms)),
            style = txt(20.sp, FontWeight.Light),
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            val st = txt(13.sp, FontWeight.Medium)
            wx?.let { IconText(wxVector(it.code), "${it.temp}° ${wxLabel(it.code)}", st) }
            IconText(Icons.Rounded.BatteryFull, "${Power.pct}%", st)
            if (Store.contexts) IconText(Ui.mood.vector(), Ui.mood.label, st)
        }
    }
}

// ---------- Sel app & folder (#6) ----------

@Composable
fun AppIconCell(
    app: AppEntry,
    onClick: () -> Unit,
    onLong: () -> Unit,
    label: Boolean = Store.labels,
    size: Dp = Store.iconSize.dp,
) {
    var bounds by remember { mutableStateOf<Rect?>(null) }
    Column(
        Modifier.fillMaxSize().elastic(
            {
                Ui.launchFrom = bounds
                onClick()
            },
            onLong,
            label = app.label,
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .onGloballyPositioned { bounds = it.boundsInRoot() }
                .then(if (label) Modifier else Modifier.semantics { contentDescription = app.label }),
        ) { AppIcon(app, size) }
        if (label) {
            Spacer(Modifier.height(5.dp))
            Text(
                app.label,
                style = txt(11.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }
    }
}

private fun folderTint(c: Cell): Color =
    if (c.color != 0) Color(c.color).copy(alpha = 0.38f) else Color.White.copy(alpha = if (Backdrop.light) 0.24f else 0.12f)

@Composable
private fun FolderCell(c: Cell, byKey: Map<String, AppEntry>) {
    val ctx = LocalContext.current
    val apps = c.apps.mapNotNull { byKey[it] }
    val open = { Ui.openFolder = c.id }
    if (c.w == 1) {
        Column(
            Modifier.fillMaxSize().elastic(open, onLongClick = { folderSheet(ctx, c) }),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            GlassBox(Modifier.size(Store.iconSize.dp), corner = 17.dp, tint = folderTint(c)) {
                MiniGrid(apps.take(4), Modifier.fillMaxSize().padding(7.dp), 2)
            }
            if (Store.labels) {
                Spacer(Modifier.height(5.dp))
                Text(c.name, style = txt(11.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        return
    }
    // Folder besar 2x2 / 4x2: app boleh dibuka terus.
    val cols = if (c.w >= 4) 4 else 2
    val slots = cols * 2
    GlassBox(Modifier.fillMaxSize().elastic(open, onLongClick = { folderSheet(ctx, c) }), corner = 26.dp, tint = folderTint(c)) {
        Column(Modifier.fillMaxSize().padding(10.dp)) {
            Text(c.name, style = txt(12.sp, FontWeight.SemiBold), maxLines = 1, modifier = Modifier.padding(start = 4.dp, bottom = 2.dp))
            val shown = if (apps.size > slots) apps.take(slots - 1) else apps
            val rest = if (apps.size > slots) apps.drop(slots - 1) else emptyList()
            (0 until 2).forEach { r ->
                Row(Modifier.fillMaxWidth().weight(1f)) {
                    (0 until cols).forEach { col ->
                        val idx = r * cols + col
                        Box(Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.Center) {
                            when {
                                idx < shown.size -> {
                                    val a = shown[idx]
                                    AppIconCell(a, { Apps.launch(ctx, a.key) }, { folderAppSheet(ctx, c, a) }, label = false, size = 44.dp)
                                }
                                idx == shown.size && rest.isNotEmpty() -> {
                                    Box(
                                        Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(percent = 28))
                                            .background(Color.White.copy(alpha = 0.16f))
                                            .elastic(open),
                                    ) {
                                        MiniGrid(rest.take(4), Modifier.fillMaxSize().padding(5.dp), 2)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniGrid(apps: List<AppEntry>, modifier: Modifier, cols: Int) {
    Column(modifier, verticalArrangement = Arrangement.SpaceEvenly) {
        apps.chunked(cols).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                row.forEach { AppIcon(it, 15.dp) }
                repeat(cols - row.size) { Spacer(Modifier.size(15.dp)) }
            }
        }
    }
}

// ---------- Menu (sheet) ----------

fun appSheet(ctx: Context, c: Cell, app: AppEntry) {
    Ui.sheet = Sheet(
        app.label,
        listOf(
            SheetAction("Alih") { Ui.moving = c.id },
            SheetAction("Masuk folder…") { folderPick(ctx, app.key, c) },
            SheetAction("Tambah ke dock") { if (!Layout.addDock(app.key)) Apps.toast(ctx, "Dock penuh atau sudah ada") },
            SheetAction("Buang dari home") { Layout.remove(c.id) },
            SheetAction("Info app") { Apps.info(ctx, app.key) },
            SheetAction("Nyahpasang", danger = true) { Apps.uninstall(ctx, app.key) },
        ),
    )
}

fun folderPick(ctx: Context, key: String, from: Cell?) {
    val folders = Store.cells.filter { it.type == CellType.FOLDER }
    val acts = folders.map { f ->
        SheetAction(f.name.ifBlank { "Folder" }) {
            Layout.addToFolder(f.id, key)
            from?.let { if (it.type == CellType.APP) Layout.remove(it.id) }
        }
    } + SheetAction("+ Folder baru") {
        Ui.prompt = Prompt("Nama folder", "Folder") { name ->
            val at = from?.takeIf { it.type == CellType.APP }
            Layout.newFolder(name.ifBlank { "Folder" }, listOf(key), from?.page ?: 0, at)
        }
    }
    Ui.sheet = Sheet("Masuk folder", acts)
}

fun folderSheet(ctx: Context, c: Cell) {
    val i = FOLDER_SIZES.indexOf(c.w to c.h)
    val next = FOLDER_SIZES[(i + 1) % FOLDER_SIZES.size]
    Ui.sheet = Sheet(
        c.name,
        listOf(
            SheetAction("Buka") { Ui.openFolder = c.id },
            SheetAction("Alih") { Ui.moving = c.id },
            SheetAction("Saiz → ${next.first}×${next.second}") {
                if (!Layout.resize(c.id, next.first, next.second)) Apps.toast(ctx, "Tiada ruang di halaman ini")
            },
            SheetAction("Warna…") {
                Ui.sheet = Sheet("Warna folder", FOLDER_COLORS.map { (n, v) -> SheetAction(n) { Layout.recolor(c.id, v) } })
            },
            SheetAction("Nama…") { Ui.prompt = Prompt("Nama folder", c.name) { Layout.rename(c.id, it.ifBlank { "Folder" }) } },
            SheetAction("Leraikan folder") { Layout.ungroup(c.id) },
            SheetAction("Buang folder", danger = true) { Layout.remove(c.id) },
        ),
    )
}

fun folderAppSheet(ctx: Context, folder: Cell, app: AppEntry) {
    Ui.sheet = Sheet(
        app.label,
        listOf(
            SheetAction("Keluarkan dari folder") { Layout.removeFromFolder(folder.id, app.key) },
            SheetAction("Tambah ke dock") { if (!Layout.addDock(app.key)) Apps.toast(ctx, "Dock penuh atau sudah ada") },
            SheetAction("Info app") { Apps.info(ctx, app.key) },
            SheetAction("Nyahpasang", danger = true) { Apps.uninstall(ctx, app.key) },
        ),
    )
}

fun widgetSheet(c: Cell) {
    val type = c.widget ?: return
    val sizes = type.sizes
    val i = sizes.indexOf(c.w to c.h)
    val next = sizes[(i + 1) % sizes.size]
    Ui.sheet = Sheet(
        type.label,
        listOf(
            SheetAction("Alih") { Ui.moving = c.id },
            SheetAction("Saiz → ${next.first}×${next.second}") { Layout.resize(c.id, next.first, next.second) },
            SheetAction("Buang widget", danger = true) { Layout.remove(c.id) },
        ),
    )
}

fun dockSheet(ctx: Context, app: AppEntry) {
    Ui.sheet = Sheet(
        app.label,
        listOf(
            SheetAction("Buang dari dock") { Layout.removeDock(app.key) },
            SheetAction("Info app") { Apps.info(ctx, app.key) },
        ),
    )
}

fun homeSheet(ctx: Context, page: Int) {
    Ui.sheet = Sheet(
        "Home",
        listOf(
            SheetAction("Tambah widget…") {
                Ui.sheet = Sheet("Widget", WidgetType.entries.map { t -> SheetAction(t.label) { Layout.addWidget(t, page) } })
            },
            SheetAction("Folder baru") {
                Ui.prompt = Prompt("Nama folder", "Folder") { Layout.newFolder(it.ifBlank { "Folder" }, emptyList(), page) }
            },
            SheetAction("Tambah halaman") { Store.edit { pages += 1 } },
            SheetAction("Wallpaper…") { wallpaperSheet() },
            SheetAction("Mod edit") { Ui.edit = true },
            SheetAction("Semua app & carian") { Ui.screen = Screen.DRAWER },
            SheetAction("Panel kawalan") { Ui.control = true },
            SheetAction("Vault") { Vault.open(ctx) },
            SheetAction(if (Store.minusOne) "Papan pemuka (skrin -1)" else "Hidupkan papan pemuka (skrin -1)") {
                if (!Store.minusOne) Store.edit { minusOne = true } else Ui.dashTick++
            },
            SheetAction("Tetapan Origin7") { Ui.screen = Screen.SETTINGS },
        ),
    )
}

fun wallpaperSheet() {
    Ui.sheet = Sheet(
        "Wallpaper",
        WallSource.entries.filter { it != WallSource.CUSTOM }.map { s -> SheetAction(s.label) { Store.edit { wallSource = s } } } +
            SheetAction("Pilih dari galeri…") { Ui.pickWallpaper() },
    )
}
