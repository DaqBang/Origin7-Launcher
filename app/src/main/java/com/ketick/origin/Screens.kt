package com.ketick.origin

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shop
import androidx.compose.ui.graphics.vector.ImageVector
import android.Manifest
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import kotlinx.coroutines.delay
import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.runtime.produceState
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

// ---------- Folder terbuka ----------

@Composable
fun FolderOverlay(byKey: Map<String, AppEntry>) {
    val ctx = LocalContext.current
    val id = Ui.openFolder
    var lastId by remember { mutableStateOf<String?>(null) }
    if (id != null) lastId = id
    val c = lastId?.let { Layout.get(it) }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AnimatedVisibility(id != null, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.3f))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        Ui.openFolder = null
                    },
            )
        }
        AnimatedVisibility(
            id != null && c != null,
            enter = scaleIn(spring(dampingRatio = 0.62f, stiffness = 320f), initialScale = 0.6f) + fadeIn(),
            exit = scaleOut(targetScale = 0.7f) + fadeOut(),
        ) {
            if (c == null) return@AnimatedVisibility
            val apps = c.apps.mapNotNull { byKey[it] }
            GlassBox(
                Modifier.fillMaxWidth(0.88f).heightIn(min = 200.dp, max = 540.dp),
                corner = 34.dp,
                tint = if (c.color != 0) Color(c.color).copy(alpha = 0.3f) else null,
            ) {
                Column(Modifier.padding(18.dp)) {
                    Text(
                        c.name,
                        style = txt(22.sp, FontWeight.SemiBold),
                        modifier = Modifier.clickable {
                            Ui.prompt = Prompt("Nama folder", c.name) { Layout.rename(c.id, it.ifBlank { "Folder" }) }
                        },
                    )
                    Spacer(Modifier.height(12.dp))
                    if (apps.isEmpty()) {
                        Text("Folder kosong. Tekan lama app dalam drawer > Masuk folder.", style = txt(13.sp))
                    }
                    LazyVerticalGrid(GridCells.Fixed(4)) {
                        items(apps, key = { it.key }) { a ->
                            Box(Modifier.height(Store.iconSize.dp + 34.dp)) {
                                AppIconCell(
                                    a,
                                    onClick = {
                                        Ui.openFolder = null
                                        Apps.launch(ctx, a.key)
                                    },
                                    onLong = { folderAppSheet(ctx, c, a) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------- Drawer + #14 carian sejagat + #15 cadangan ----------

@Composable
fun DrawerScreen(apps: List<AppEntry>) {
    val ctx = LocalContext.current
    val kb = LocalSoftwareKeyboardController.current
    var q by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        if (Ui.focusSearch) {
            Ui.focusSearch = false
            delay(200)
            focus.requestFocus()
            kb?.show()
        }
    }
    val results = remember(apps, q) { filterApps(apps, q) }
    val calc = remember(q) { Calc.eval(q) }
    val unit = remember(q) { Units.convert(q) }
    val sets = remember(q) { matchSettings(q) }
    var contactsOk by remember { mutableStateOf(hasPerm(ctx, Manifest.permission.READ_CONTACTS)) }
    val contactReq = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { contactsOk = it }
    val contacts by produceState(emptyList<Contact>(), q, contactsOk) {
        value = if (contactsOk) searchContacts(ctx, q) else emptyList()
    }
    val suggest = Suggest.list.filter { s -> apps.any { it.key == s.key } }.take(4)
    val full = { _: LazyGridItemSpanScope -> GridItemSpan(4) }

    fun launch(a: AppEntry) {
        kb?.hide()
        Apps.launch(ctx, a.key)
        Ui.screen = Screen.HOME
    }

    GlassBox(
        Modifier.fillMaxSize().blockTouches(),
        corner = 0.dp,
        tint = Color.Black.copy(alpha = if (Backdrop.light) 0.12f else 0.3f),
    ) {
        Column(Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(horizontal = 14.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                GlassBox(Modifier.weight(1f).height(46.dp), corner = 23.dp) {
                    BasicTextField(
                        value = q,
                        onValueChange = { q = it },
                        singleLine = true,
                        textStyle = txt(16.sp),
                        cursorBrush = SolidColor(accent()),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { results.firstOrNull()?.let { launch(it) } }),
                        modifier = Modifier.fillMaxWidth().align(Alignment.CenterStart).padding(horizontal = 18.dp).focusRequester(focus),
                        decorationBox = { inner ->
                            Box {
                                if (q.isEmpty()) Text("Cari app, kenalan, tetapan, kira…", style = txt(16.sp, color = Backdrop.on.copy(alpha = 0.55f)))
                                inner()
                            }
                        },
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    "Tutup",
                    style = txt(15.sp, FontWeight.Medium),
                    modifier = Modifier
                        .clickable {
                            kb?.hide()
                            Ui.screen = Screen.HOME
                        }
                        .padding(8.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            LazyVerticalGrid(GridCells.Fixed(4), Modifier.weight(1f)) {
                if (q.isBlank()) {
                    if (suggest.isNotEmpty()) {
                        item(span = full) { Header("Cadangan") }
                        items(suggest, key = { "s_" + it.key }) { a -> AppSlot(a, { launch(a) }, { drawerSheet(ctx, a) }) }
                        item(span = full) { Header("Semua app") }
                    }
                } else {
                    calc?.let { v -> item(span = full) { ResultRow(Icons.Rounded.Calculate, "= ${Calc.fmt(v)}", q.trim()) {} } }
                    unit?.let { u -> item(span = full) { ResultRow(Icons.Rounded.Straighten, u, "Penukar unit") {} } }
                    if (results.isNotEmpty()) item(span = full) { Header("App") }
                }
                items(if (q.isBlank()) results else results.take(8), key = { it.key }) { a ->
                    AppSlot(a, { launch(a) }, { drawerSheet(ctx, a) })
                }
                if (q.isNotBlank()) {
                    if (contacts.isNotEmpty() || !contactsOk) item(span = full) { Header("Kenalan") }
                    if (!contactsOk) {
                        item(span = full) {
                            ResultRow(Icons.Rounded.Person, "Benarkan carian kenalan", "Sekali sahaja") {
                                contactReq.launch(Manifest.permission.READ_CONTACTS)
                            }
                        }
                    }
                    items(contacts, key = { "c_" + it.number }, span = { GridItemSpan(4) }) { c ->
                        ResultRow(Icons.Rounded.Call, c.name, c.number) {
                            runCatching {
                                ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(c.number))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        }
                    }
                    if (sets.isNotEmpty()) item(span = full) { Header("Tetapan") }
                    items(sets, key = { "t_" + it.label }, span = { GridItemSpan(4) }) { sc ->
                        ResultRow(Icons.Rounded.Settings, sc.label, "Buka tetapan") {
                            runCatching { ctx.startActivity(Intent(sc.action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        }
                    }
                    item(span = full) { Header("Web") }
                    item(span = full) {
                        ResultRow(Icons.Rounded.Search, "Cari \"${q.trim()}\" di web", "Pelayar") {
                            val i = Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, q.trim())
                            runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure {
                                runCatching {
                                    ctx.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(q.trim())))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                }
                            }
                        }
                    }
                    item(span = full) {
                        ResultRow(Icons.Rounded.Shop, "Cari \"${q.trim()}\" di Play Store", "Pasang app") {
                            runCatching {
                                ctx.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=" + Uri.encode(q.trim())))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppSlot(a: AppEntry, onClick: () -> Unit, onLong: () -> Unit) {
    Box(Modifier.height(Store.iconSize.dp + 40.dp)) {
        AppIconCell(a, onClick = onClick, onLong = onLong, label = true)
    }
}

@Composable
private fun Header(t: String) {
    Text(t, style = txt(13.sp, FontWeight.SemiBold, Backdrop.on.copy(alpha = 0.7f)), modifier = Modifier.padding(start = 6.dp, top = 12.dp, bottom = 6.dp))
}

@Composable
private fun ResultRow(icon: ImageVector, title: String, sub: String, onClick: () -> Unit) {
    GlassBox(Modifier.fillMaxWidth().padding(vertical = 3.dp).elastic(onClick, label = title), corner = 18.dp) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Glyph(icon, null, 22.dp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, style = txt(16.sp, FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(sub, style = txt(12.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

fun cornerSheet(c: Corner, apps: List<AppEntry>) {
    Ui.sheet = Sheet(
        c.label,
        GestureAct.entries.map { a ->
            SheetAction(a.label) { Store.edit { if (a == GestureAct.NONE) corners.remove(c) else corners[c] = "ACT:" + a.name } }
        } + SheetAction("Buka app…") {
            Ui.sheet = Sheet("App untuk bucu ${c.label}", apps.map { a -> SheetAction(a.label) { Store.edit { corners[c] = "APP:" + a.key } } })
        },
    )
}

fun drawerSheet(ctx: Context, a: AppEntry) {
    Ui.sheet = Sheet(
        a.label,
        listOf(
            SheetAction("Tambah ke home") {
                if (Layout.addApp(a.key)) Apps.toast(ctx, "Ditambah ke home") else Apps.toast(ctx, "Sudah ada di home")
            },
            SheetAction("Tambah ke dock") { if (!Layout.addDock(a.key)) Apps.toast(ctx, "Dock penuh atau sudah ada") },
            SheetAction("Masuk folder…") { folderPick(ctx, a.key, null) },
            SheetAction("Masuk vault") { Vault.add(a.key) },
            SheetAction("Info app") { Apps.info(ctx, a.key) },
            SheetAction("Nyahpasang", danger = true) { Apps.uninstall(ctx, a.key) },
        ),
    )
}

// ---------- Tetapan ----------

@Composable
fun SettingsScreen(apps: List<AppEntry>) {
    val ctx = LocalContext.current
    val byKey = remember(apps) { apps.associateBy { it.key } }
    val packs = remember(Ui.screen) { IconPack.available(ctx) }
    val scope = rememberCoroutineScope()
    var latS by remember { mutableStateOf(Store.lat.toString()) }
    var lonS by remember { mutableStateOf(Store.lon.toString()) }
    var placeS by remember { mutableStateOf(Store.place) }
    val access = remember(Ui.screen) { Island.hasAccess(ctx) }
    val usage = remember(Ui.screen) { Suggest.hasUsageAccess(ctx) }

    GlassBox(Modifier.fillMaxSize().blockTouches(), corner = 0.dp, tint = Color.Black.copy(alpha = 0.55f)) {
        LazyColumn(Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(horizontal = 18.dp)) {
            item {
                Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Origin7", style = txt(28.sp, FontWeight.SemiBold, Color.White), modifier = Modifier.weight(1f))
                    Text(
                        "Siap",
                        style = txt(16.sp, FontWeight.SemiBold, accent()),
                        modifier = Modifier.clickable { Ui.screen = Screen.HOME }.padding(8.dp),
                    )
                }
            }

            item { Group("Launcher") }
            item { Action("Jadikan launcher utama") { Apps.openHomeSettings(ctx) } }

            item { Group("Grid home") }
            item {
                Choice("Kolum", Store.cols, listOf(3, 4, 5, 6), { "$it" }) {
                    Store.edit { cols = it }
                    Layout.reflow()
                }
            }
            item {
                Choice("Baris", Store.rows, listOf(5, 6, 7, 8), { "$it" }) {
                    Store.edit { rows = it }
                    Layout.reflow()
                }
            }
            item { Choice("Saiz ikon", Store.iconSize, listOf(48, 52, 56, 62), { "$it" }) { Store.edit { iconSize = it } } }
            item { Choice("Bentuk ikon", Store.iconShape, IconShape.entries, { it.label }) { Store.edit { iconShape = it } } }
            item {
                Row2("Pek ikon", packs.firstOrNull { it.pkg == Store.iconPack }?.label ?: "Tiada") {
                    Ui.sheet = Sheet(
                        if (packs.isEmpty()) "Tiada pek ikon dipasang (cari \"icon pack\" di Play Store)" else "Pek ikon",
                        listOf(SheetAction("Tiada (ikon asal)") { Store.edit { iconPack = "" } }) +
                            packs.map { p -> SheetAction(p.label) { Store.edit { iconPack = p.pkg } } },
                    )
                }
            }
            item { Toggle("Ikon bertema (warna wallpaper)", Store.themedIcons) { Store.edit { themedIcons = it } } }
            item { Toggle("Label nama app", Store.labels) { Store.edit { labels = it } } }

            item { Group("Rupa") }
            item { Toggle("Gaya minimal", Store.minimal) { Look.applyStyle(it) } }
            item { Note("Minimal: latar rata monokrom, kaca rata, ikon bertema, tiada hiasan bergerak. Matikan untuk kembali ke gaya ekspresif.") }
            item { Toggle("Kurangkan gerakan", Store.reduceMotion) { Store.edit { reduceMotion = it } } }
            if (Look.systemReduced) item { Note("Animasi sistem dimatikan: kesan gerakan Origin7 turut dikurangkan.") }

            item { Group("Gaya Origin7") }
            item { Choice("Gaya home", Store.homeStyle, HomeStyle.entries, { it.label }) { Store.edit { homeStyle = it } } }
            item { Toggle("Riak cecair bila disentuh", Store.ripple) { Store.edit { ripple = it } } }
            item { Toggle("Home 3D berlapis (+ bayang)", Store.depth3d) { Store.edit { depth3d = it } } }
            item { Toggle("Dock membesar", Store.dockMagnify) { Store.edit { dockMagnify = it } } }
            item { Toggle("Warna ikut album muzik", Store.musicColor) { Store.edit { musicColor = it } } }
            item { Toggle("Smart Stack berubah bentuk", Store.morph) { Store.edit { morph = it } } }
            item { Note("Wallpaper hidup: Wallpaper > Sumber > HIDUP (AURORA). 3D & paralaks berkesan selepas kembali ke home.") }

            item { Group("Mod konteks") }
            item { Toggle("Kerja · Rumah · Tidur automatik", Store.contexts) { Store.edit { contexts = it } } }
            if (Store.contexts) {
                item { Note("Sekarang: ${Ui.mood.label}. Kerja = Isn–Jum 8:00–17:59, Tidur = 23:00–5:59.") }
                Mood.entries.forEach { m ->
                    item {
                        Row2("${m.label}: halaman", "${(Store.moodPage[m] ?: 0) + 1}") {
                            Store.edit { moodPage[m] = ((moodPage[m] ?: 0) + 1) % pages }
                        }
                    }
                    item {
                        val n = Store.moodDock[m]?.size ?: 0
                        Row2("${m.label}: dock", if (n == 0) "Biasa" else "$n app") {
                            Ui.sheet = Sheet(
                                "Dock ${m.label}",
                                listOf(
                                    SheetAction("Salin dock semasa ke ${m.label}") { Store.edit { moodDock[m] = dock.toList() } },
                                    SheetAction("Guna dock biasa") { Store.edit { moodDock[m] = emptyList() } },
                                ),
                            )
                        }
                    }
                }
                item { Toggle("Tidur = mod gelap", Store.sleepDark) { Store.edit { sleepDark = it } } }
            }

            item { Group("Paparan") }
            item { Choice("Mod gelap", Store.darkMode, DarkMode.entries, { it.label }) { Store.edit { darkMode = it } } }

            item { Group("Wallpaper") }
            item { Choice("Sumber", Store.wallSource, WallSource.entries, { it.label }) { Store.edit { wallSource = it } } }
            item { Action("Pilih gambar dari galeri") { Ui.pickWallpaper() } }
            item { Toggle("Paralaks 3D (ikut kecondongan)", Store.parallax) { Store.edit { parallax = it } } }

            item { Group("Kaca") }
            item {
                Choice("Biasan tepi", Store.refraction, listOf(0, 12, 22, 34), {
                    when (it) {
                        0 -> "Tiada"
                        12 -> "Lembut"
                        22 -> "Sederhana"
                        else -> "Kuat"
                    }
                }) { Store.edit { refraction = it } }
            }
            item {
                Choice("Kabur", Store.glassBlur, listOf(8, 18, 28, 38), {
                    when (it) {
                        8 -> "Jernih"
                        18 -> "Sederhana"
                        28 -> "Fros"
                        else -> "Tebal"
                    }
                }) { Store.edit { glassBlur = it } }
            }
            item { Toggle("Cahaya dinamik (gyro)", Store.dynLight) { Store.edit { dynLight = it } } }

            item { Group("Warna") }
            item {
                Choice("Aksen", Store.accent, ACCENTS.map { it.second }, { v -> ACCENTS.first { it.second == v }.first }) {
                    Store.edit { accent = it }
                }
            }

            item { Group("Animasi") }
            item { Choice("Buka app", Store.openAnim, OpenAnim.entries, { it.label }) { Store.edit { openAnim = it } } }
            item { Choice("Peralihan halaman", Store.pageFx, PageFx.entries, { it.label }) { Store.edit { pageFx = it } } }
            item { Toggle("Ikon bernafas", Store.breathe) { Store.edit { breathe = it } } }

            item { Group("Skrin kiri (-1)") }
            item { Toggle("Papan pemuka di kiri halaman 1", Store.minusOne) { Store.edit { minusOne = it } } }

            item { Group("Cadangan app") }
            item {
                Action(if (usage) "Akses penggunaan: AKTIF" else "Beri akses penggunaan (cadangan lebih tepat)") {
                    Apps.openUsageSettings(ctx)
                }
            }
            item { Note("Tanpa akses, cadangan dibina dari app yang dibuka melalui Origin7 sahaja.") }

            item { Group("Privasi") }
            item { Action("Buka Vault (atau leret kiri pada dock)") { Vault.open(ctx) } }
            item { Action("Tukar PIN Origin7") { Auth.changePin(ctx) } }
            item {
                Action("App mod tetamu (${Store.guestApps.size})") {
                    Ui.pickMode = PickMode.GUEST
                    Ui.screen = Screen.PICK
                }
            }
            item { Action("Mula mod tetamu") { Guest.enter(ctx) } }
            item {
                Note(
                    "Vault & mod tetamu guna cap jari/PIN telefon. Jika telefon tiada kunci skrin, " +
                        "PIN Origin7 digunakan. Had: app masih boleh dibuka dari notifikasi atau Recents.",
                )
            }

            item { Group("Panel kawalan") }
            item { Action("Buka panel kawalan") { Ui.screen = Screen.HOME; Ui.control = true } }
            item {
                Action(if (Sys.canWrite(ctx)) "Kecerahan & putaran: DIBENARKAN" else "Benarkan kecerahan & putaran") { Sys.askWrite(ctx) }
            }
            item {
                Action(if (Sys.dndAccess(ctx)) "Jangan Ganggu: DIBENARKAN" else "Benarkan Jangan Ganggu & senyap") { Sys.askDnd(ctx) }
            }

            item { Group("Island") }
            item { Toggle("Tunjuk Island", Store.island) { Store.edit { island = it } } }
            item {
                Action(if (access) "Akses notifikasi: AKTIF" else "Beri akses notifikasi (media & pemasa)") {
                    Apps.openListenerSettings(ctx)
                }
            }

            item { Group("Gestur") }
            item { Choice("Leret bawah", Store.swipeDown, GestureAct.entries, { it.label }) { Store.edit { swipeDown = it } } }
            item { Choice("Ketuk dua kali", Store.dblTap, GestureAct.entries, { it.label }) { Store.edit { dblTap = it } } }
            item { Note("Cubit masuk pada home = mod edit · cubit keluar = keluar") }
            item { Group("Gestur bucu") }
            item { Note("Tarik dari bucu skrin ke tengah. Bucu kosong tak aktif.") }
            Corner.entries.forEach { c ->
                item {
                    Row2(c.label, cornerLabel(Store.corners[c] ?: "", byKey)) { cornerSheet(c, apps) }
                }
            }
            item {
                Action(if (LockService.enabled) "Kunci skrin: AKTIF" else "Hidupkan kunci skrin (Kebolehcapaian)") {
                    LockService.openSettings(ctx)
                }
            }
            item {
                Note(
                    "Untuk ketuk dua kali / bucu kunci skrin: Kebolehcapaian > Origin7 Lock. Jika dihalang " +
                        "(tetapan terhad), buka Info app Origin7 > ⋮ > Benarkan tetapan terhad.",
                )
            }
            item { Toggle("Getaran", Store.haptics) { Store.edit { haptics = it } } }
            item { Note("Leret atas = drawer · tekan lama ruang kosong = menu home · tekan lama item = menu item") }

            item { Group("Lokasi cuaca") }
            item { Field("Latitud", latS, KeyboardType.Decimal) { latS = it } }
            item { Field("Longitud", lonS, KeyboardType.Decimal) { lonS = it } }
            item { Field("Nama tempat", placeS, KeyboardType.Text) { placeS = it } }
            item {
                Action("Simpan lokasi") {
                    val la = latS.toDoubleOrNull()
                    val lo = lonS.toDoubleOrNull()
                    if (la == null || lo == null || la !in -90.0..90.0 || lo !in -180.0..180.0) {
                        Apps.toast(ctx, "Koordinat tak sah")
                    } else {
                        Store.edit {
                            lat = la
                            lon = lo
                            place = placeS.ifBlank { "?" }
                        }
                        scope.launch { Weather.refresh() }
                        Apps.toast(ctx, "Disimpan")
                    }
                }
            }
            item {
                Spacer(Modifier.height(24.dp))
                Text("Origin7 Launcher 7.2.0 · Ketick", style = txt(12.sp, color = Color.White.copy(alpha = 0.6f)))
                Spacer(Modifier.height(40.dp))
            }
        }
    }
}

@Composable
private fun Group(title: String) {
    Text(
        title.uppercase(),
        style = txt(12.sp, FontWeight.SemiBold, Color.White.copy(alpha = 0.55f)),
        modifier = Modifier.padding(top = 24.dp, bottom = 6.dp, start = 4.dp),
    )
}

@Composable
private fun Row2(label: String, value: String?, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = txt(15.sp, color = Color.White), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (value != null) Text(value, style = txt(14.sp, FontWeight.Medium, accent()))
    }
}

@Composable
private fun Action(label: String, onClick: () -> Unit) = Row2(label, "›", onClick)

@Composable
private fun Toggle(label: String, value: Boolean, onChange: (Boolean) -> Unit) =
    Row2(label, if (value) "Hidup" else "Mati") { onChange(!value) }

@Composable
private fun <T> Choice(label: String, value: T, options: List<T>, name: (T) -> String, onChange: (T) -> Unit) =
    Row2(label, name(value)) {
        val i = options.indexOf(value)
        onChange(options[(i + 1) % options.size])
    }

@Composable
private fun Note(text: String) {
    Text(text, style = txt(12.sp, color = Color.White.copy(alpha = 0.6f)), modifier = Modifier.padding(6.dp))
}

@Composable
private fun Field(label: String, value: String, type: KeyboardType, onChange: (String) -> Unit) {
    Column(Modifier.padding(vertical = 4.dp)) {
        Text(label, style = txt(12.sp, color = Color.White.copy(alpha = 0.6f)), modifier = Modifier.padding(start = 4.dp, bottom = 4.dp))
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = txt(15.sp, color = Color.White),
            cursorBrush = SolidColor(accent()),
            keyboardOptions = KeyboardOptions(keyboardType = type),
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp),
        )
    }
}
