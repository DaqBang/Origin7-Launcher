package com.ketick.origin

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private val apps = mutableStateOf<List<AppEntry>>(emptyList())

    private val pkgReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = refresh()
    }

    private val picker = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            lifecycleScope.launch {
                if (Wall.import(this@MainActivity, uri)) {
                    Store.edit {
                        wallSource = WallSource.CUSTOM
                        wallVersion++
                    }
                } else {
                    Apps.toast(this@MainActivity, "Gagal baca gambar")
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        Suggest.init(this)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        Ui.pickWallpaper = {
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }

        ContextCompat.registerReceiver(
            this, Power.receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_EXPORTED,
        )
        val pf = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(this, pkgReceiver, pf, ContextCompat.RECEIVER_EXPORTED)

        // Cuaca setiap 30 minit semasa launcher kelihatan.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    Weather.refresh()
                    delay(30 * 60 * 1000L)
                }
            }
        }

        setContent { Root(apps.value) }
        Ui.rootView = window.decorView
    }

    override fun onResume() {
        super.onResume()
        refresh()
        Look.refresh(this)
        Tilt.start(this)
        Steps.start(this)
        Ui.resumed = true
        Ui.enterTick++
    }

    override fun onPause() {
        Tilt.stop(this)
        Steps.stop(this)
        Ui.resumed = false
        // Vault dikunci semula bila keluar launcher.
        if (Ui.screen == Screen.VAULT || Ui.screen == Screen.PICK) Ui.screen = Screen.HOME
        super.onPause()
    }

    override fun onDestroy() {
        unregisterReceiver(Power.receiver)
        unregisterReceiver(pkgReceiver)
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val atHome = Ui.screen == Screen.HOME && Ui.sheet == null && Ui.openFolder == null && Ui.moving == null
        Ui.closeAll()
        if (atHome) Ui.homeTick++
    }

    private fun refresh() {
        lifecycleScope.launch {
            val list = withContext(Dispatchers.IO) { Apps.load(this@MainActivity) }
            apps.value = list
            if (list.isEmpty()) return@launch
            Suggest.refresh(this@MainActivity, list)
            Layout.prune(list.map { it.key }.toSet())
            if (Store.firstRun) {
                Apps.defaultDock(this@MainActivity, list).take(Store.MAX_DOCK).forEach { Layout.addDock(it) }
                list.filter { it.key !in Store.dock }.take(8).forEach { Layout.addApp(it.key, 1) }
                Store.edit { firstRun = false }
            }
        }
    }
}

@Composable
private fun Root(apps: List<AppEntry>) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val byKey = remember(apps) { apps.associateBy { it.key } }
    // App yang boleh dilihat: vault disorok; mod tetamu hanya app dibenarkan.
    val visible = remember(apps, Store.vault.toList(), Store.guest, Store.guestApps.toList()) {
        if (Store.guest) apps.filter { it.key in Store.guestApps } else apps.filter { it.key !in Store.vault }
    }

    // Bina semula wallpaper bila sumber/gambar berubah, atau bila siang<->malam bertukar.
    val night = remember { mutableStateOf(Backdrop.isNight()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L - (System.currentTimeMillis() % 60_000L))
            val n = Backdrop.isNight()
            if (n != night.value) night.value = n
        }
    }
    val sysDark = isSystemInDarkTheme()
    LaunchedEffect(sysDark, Store.darkMode, Ui.mood, Store.contexts, Store.sleepDark) {
        val sleep = Store.contexts && Store.sleepDark && Ui.mood == Mood.SLEEP
        Ui.dark = sleep || when (Store.darkMode) {
            DarkMode.SYSTEM -> sysDark
            DarkMode.LIGHT -> false
            DarkMode.DARK -> true
        }
    }

    // #7 Semak mod konteks setiap minit.
    LaunchedEffect(Unit) {
        while (true) {
            val m = currentMood()
            if (m != Ui.mood) {
                Ui.mood = m
                if (Store.contexts) {
                    Ui.flash("Mod ${m.label}")
                    Ui.moodTick++
                }
            }
            delay(60_000L)
        }
    }

    FrameDriver(Ui.resumed)
    LaunchedEffect(Store.wallSource, Store.wallVersion, night.value, Ui.dark) { Backdrop.rebuild(ctx) }

    // Ikon status bar gelap bila latar cerah (dan sebaliknya).
    val view = LocalView.current
    val darkIcons = Backdrop.on.luminance() < 0.5f && Ui.screen == Screen.HOME && !Ui.control
    LaunchedEffect(darkIcons) {
        (view.context.findActivity())?.window?.let { w ->
            WindowCompat.getInsetsController(w, view).apply {
                isAppearanceLightStatusBars = darkIcons
                isAppearanceLightNavigationBars = darkIcons
            }
        }
    }

    BackHandler(enabled = true) {
        when {
            Ui.prompt != null -> Ui.prompt = null
            Ui.control -> Ui.control = false
            Ui.edit -> Ui.edit = false
            Ui.sheet != null -> Ui.sheet = null
            Ui.openFolder != null -> Ui.openFolder = null
            Ui.moving != null -> Ui.moving = null
            Ui.screen != Screen.HOME -> Ui.screen = Screen.HOME
        }
    }

    if (Store.guest) {
        Box(Modifier.fillMaxSize()) {
            BackdropLayer()
            GuestHome(byKey)
            PromptHost()
        }
        return
    }

    Box(Modifier.fillMaxSize()) {
        BackdropLayer()
        HomeScreen(apps, active = Ui.screen == Screen.HOME && Ui.openFolder == null)

        AnimatedVisibility(
            visible = Ui.screen == Screen.DRAWER,
            enter = slideInVertically(spring(dampingRatio = 0.82f, stiffness = 320f)) { it / 4 } + fadeIn(),
            exit = slideOutVertically { it / 4 } + fadeOut(),
        ) { DrawerScreen(visible) }

        AnimatedVisibility(
            visible = Ui.screen == Screen.SETTINGS,
            enter = scaleIn(spring(dampingRatio = 0.75f, stiffness = 320f), initialScale = 0.92f) + fadeIn(),
            exit = scaleOut(targetScale = 0.94f) + fadeOut(),
        ) { SettingsScreen(visible) }

        AnimatedVisibility(
            visible = Ui.screen == Screen.VAULT,
            enter = scaleIn(spring(dampingRatio = 0.7f, stiffness = 300f), initialScale = 0.9f) + fadeIn(),
            exit = fadeOut(),
        ) { VaultScreen(byKey) }

        AnimatedVisibility(visible = Ui.screen == Screen.PICK, enter = fadeIn(), exit = fadeOut()) {
            PickScreen(apps)
        }

        FolderOverlay(byKey)
        ControlPanel()
        PromptHost()
        SheetHost()
    }
}

