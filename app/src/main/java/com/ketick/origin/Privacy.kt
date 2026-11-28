package com.ketick.origin

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Check
import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.ContextWrapper
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.security.MessageDigest
import java.time.format.DateTimeFormatter

// =====================================================================
// Pengesahan: cap jari / PIN telefon, atau PIN Origin7 jika telefon tiada kunci
// =====================================================================

fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

object Auth {
    private fun hash(s: String): String =
        MessageDigest.getInstance("SHA-256").digest(("origin7:" + s).toByteArray()).joinToString("") { "%02x".format(it) }

    fun request(ctx: Context, title: String, onOk: () -> Unit) {
        val act = ctx.findActivity() ?: return
        val km = act.getSystemService(KeyguardManager::class.java)
        if (km.isDeviceSecure) {
            val prompt = BiometricPrompt.Builder(act)
                .setTitle(title)
                .setAllowedAuthenticators(Authenticators.BIOMETRIC_WEAK or Authenticators.DEVICE_CREDENTIAL)
                .build()
            prompt.authenticate(
                CancellationSignal(),
                act.mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) = onOk()
                },
            )
        } else {
            pin(ctx, title, onOk)
        }
    }

    private fun pin(ctx: Context, title: String, onOk: () -> Unit) {
        if (Store.vaultPin.isEmpty()) {
            Ui.prompt = Prompt("Cipta PIN Origin7 (min 4 digit)", "", password = true) { p ->
                if (p.length < 4 || !p.all(Char::isDigit)) {
                    Apps.toast(ctx, "PIN mesti 4 digit atau lebih")
                } else {
                    Store.edit { vaultPin = hash(p) }
                    onOk()
                }
            }
        } else {
            Ui.prompt = Prompt("$title · masukkan PIN", "", password = true) { p ->
                if (hash(p) == Store.vaultPin) onOk() else Apps.toast(ctx, "PIN salah")
            }
        }
    }

    fun changePin(ctx: Context) = request(ctx, "Tukar PIN") {
        Ui.prompt = Prompt("PIN baru (min 4 digit)", "", password = true) { p ->
            if (p.length < 4 || !p.all(Char::isDigit)) Apps.toast(ctx, "PIN mesti 4 digit atau lebih")
            else {
                Store.edit { vaultPin = hash(p) }
                Apps.toast(ctx, "PIN ditukar")
            }
        }
    }
}

// =====================================================================
// #18 Vault: app tersembunyi, dibuka dengan leret kiri pada dock
// =====================================================================

object Vault {
    fun open(ctx: Context) = Auth.request(ctx, "Buka Vault") { Ui.screen = Screen.VAULT }

    fun add(key: String) {
        Layout.purge(key)
        Store.edit { if (key !in vault) vault.add(key) }
    }

    fun remove(key: String) = Store.edit { vault.remove(key) }
}

@Composable
fun VaultScreen(all: Map<String, AppEntry>) {
    val ctx = LocalContext.current
    val apps = Store.vault.mapNotNull { all[it] }
    GlassBox(Modifier.fillMaxSize().blockTouches(), corner = 0.dp, tint = Color.Black.copy(alpha = 0.55f)) {
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                IconText(Icons.Rounded.Lock, "Vault", txt(26.sp, FontWeight.SemiBold, Color.White), 24.dp, Modifier.weight(1f))
                Text(
                    "+ App",
                    style = txt(15.sp, FontWeight.SemiBold, accent()),
                    modifier = Modifier.clickable { Ui.pickMode = PickMode.VAULT; Ui.screen = Screen.PICK }.padding(8.dp),
                )
                Text(
                    "Kunci",
                    style = txt(15.sp, FontWeight.SemiBold, Color.White),
                    modifier = Modifier.clickable { Ui.screen = Screen.HOME }.padding(8.dp),
                )
            }
            Text(
                "App di sini tersorok dari home, drawer, carian & cadangan.",
                style = txt(12.sp, color = Color.White.copy(alpha = 0.6f)),
            )
            Spacer(Modifier.height(12.dp))
            LazyVerticalGrid(GridCells.Fixed(4), Modifier.weight(1f)) {
                items(apps, key = { it.key }) { a ->
                    Box(Modifier.height(Store.iconSize.dp + 40.dp)) {
                        AppIconCell(
                            a,
                            onClick = { Apps.launch(ctx, a.key) },
                            onLong = {
                                Ui.sheet = Sheet(
                                    a.label,
                                    listOf(
                                        SheetAction("Keluarkan dari vault") { Vault.remove(a.key) },
                                        SheetAction("Info app") { Apps.info(ctx, a.key) },
                                    ),
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

// =====================================================================
// Senarai semak app (untuk vault & mod tetamu)
// =====================================================================

enum class PickMode { VAULT, GUEST }

@Composable
fun PickScreen(apps: List<AppEntry>) {
    val mode = Ui.pickMode
    val selected = if (mode == PickMode.VAULT) Store.vault else Store.guestApps
    GlassBox(Modifier.fillMaxSize().blockTouches(), corner = 0.dp, tint = Color.Black.copy(alpha = 0.6f)) {
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (mode == PickMode.VAULT) "App dalam vault" else "App mod tetamu",
                    style = txt(22.sp, FontWeight.SemiBold, Color.White),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "Siap",
                    style = txt(16.sp, FontWeight.SemiBold, accent()),
                    modifier = Modifier
                        .clickable { Ui.screen = if (mode == PickMode.VAULT) Screen.VAULT else Screen.SETTINGS }
                        .padding(8.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            LazyColumn(Modifier.weight(1f)) {
                items(apps, key = { it.key }) { a ->
                    val on = a.key in selected
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (mode == PickMode.VAULT) {
                                    if (on) Vault.remove(a.key) else Vault.add(a.key)
                                } else {
                                    Store.edit { if (on) guestApps.remove(a.key) else guestApps.add(a.key) }
                                }
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIcon(a, 40.dp)
                        Spacer(Modifier.width(14.dp))
                        Text(a.label, style = txt(15.sp, color = Color.White), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (on) Glyph(Icons.Rounded.Check, "Dipilih", 22.dp, accent())
                    }
                }
            }
        }
    }
}

// =====================================================================
// #19 Mod tetamu
// =====================================================================

object Guest {
    fun enter(ctx: Context) {
        if (Store.guestApps.isEmpty()) {
            Apps.toast(ctx, "Pilih app tetamu dulu")
            return
        }
        // Sahkan dulu supaya PIN wujud sebelum telefon diserahkan.
        Auth.request(ctx, "Mula mod tetamu") {
            Ui.closeAll()
            Store.edit { guest = true }
        }
    }

    fun exit(ctx: Context) = Auth.request(ctx, "Keluar mod tetamu") { Store.edit { guest = false } }
}

@Composable
fun GuestHome(all: Map<String, AppEntry>) {
    val ctx = LocalContext.current
    val now = rememberNow()
    val apps = Store.guestApps.mapNotNull { all[it] }
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(16.dp)) {
        Text(now.format(DateTimeFormatter.ofPattern("HH:mm")), style = txt(64.sp, FontWeight.Light))
        Text("Mod tetamu", style = txt(14.sp, FontWeight.Medium))
        Spacer(Modifier.height(24.dp))
        GlassBox(Modifier.fillMaxWidth().weight(1f), corner = 30.dp) {
            LazyVerticalGrid(GridCells.Fixed(4), Modifier.fillMaxSize().padding(10.dp)) {
                items(apps, key = { it.key }) { a ->
                    Box(Modifier.height(Store.iconSize.dp + 40.dp)) {
                        AppIconCell(a, onClick = { Apps.launch(ctx, a.key) }, onLong = {})
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            GlassBox(Modifier.elastic({ Guest.exit(ctx) }), corner = 22.dp) {
                IconText(Icons.Rounded.Lock, "Keluar mod tetamu", txt(14.sp, FontWeight.Medium), 16.dp, Modifier.padding(horizontal = 20.dp, vertical = 14.dp))
            }
        }
    }
}
