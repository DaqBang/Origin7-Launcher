package com.ketick.origin

import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast

data class AppEntry(val label: String, val pkg: String, val cls: String) {
    val key: String get() = "$pkg/$cls"
}

object Apps {

    fun load(ctx: Context): List<AppEntry> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
            .asSequence()
            .filter { it.activityInfo.packageName != ctx.packageName }
            .map { AppEntry(it.loadLabel(pm).toString().trim(), it.activityInfo.packageName, it.activityInfo.name) }
            .distinctBy { it.key }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    /** Dock lalai: dailer, mesej, pelayar, kamera. */
    fun defaultDock(ctx: Context, apps: List<AppEntry>): List<String> {
        val pm = ctx.packageManager
        val intents = listOf(
            Intent(Intent.ACTION_DIAL),
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING),
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER),
            Intent(MediaStore.ACTION_IMAGE_CAPTURE),
        )
        return intents.mapNotNull { i ->
            val pkg = pm.resolveActivity(i, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
                ?.activityInfo?.packageName ?: return@mapNotNull null
            apps.firstOrNull { it.pkg == pkg }?.key
        }.distinct()
    }

    fun pkgOf(key: String): String = key.substringBefore("/")

    fun launch(ctx: Context, key: String) {
        val parts = key.split("/", limit = 2)
        if (parts.size != 2) return
        val i = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(ComponentName(parts[0], parts[1]))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        val r = Ui.launchFrom
        Ui.launchFrom = null
        val v = Ui.rootView
        val opts = if (r != null && v != null) {
            val x = r.left.toInt()
            val y = r.top.toInt()
            val w = r.width.toInt().coerceAtLeast(1)
            val h = r.height.toInt().coerceAtLeast(1)
            when (Store.openAnim) {
                OpenAnim.SCALE -> ActivityOptions.makeScaleUpAnimation(v, x, y, w, h)
                OpenAnim.REVEAL -> ActivityOptions.makeClipRevealAnimation(v, x, y, w, h)
                OpenAnim.SYSTEM -> null
            }
        } else {
            null
        }
        try {
            ctx.startActivity(i, opts?.toBundle())
            Suggest.record(key)
        } catch (e: Exception) {
            toast(ctx, "Gagal buka app")
        }
    }

    fun info(ctx: Context, key: String) = start(
        ctx, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${pkgOf(key)}")),
    )

    fun uninstall(ctx: Context, key: String) = start(
        ctx, Intent(Intent.ACTION_DELETE, Uri.parse("package:${pkgOf(key)}")),
    )

    fun openHomeSettings(ctx: Context) {
        if (!start(ctx, Intent(Settings.ACTION_HOME_SETTINGS))) start(ctx, Intent(Settings.ACTION_SETTINGS))
    }

    fun openUsageSettings(ctx: Context) {
        start(ctx, Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
    }

    fun openListenerSettings(ctx: Context) {
        val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
            .putExtra(
                Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                ComponentName(ctx, IslandService::class.java).flattenToString(),
            )
        if (!start(ctx, detail)) start(ctx, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    @SuppressLint("WrongConstant", "PrivateApi")
    fun expandNotifications(ctx: Context) {
        try {
            val sb = ctx.getSystemService("statusbar")
            Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel").invoke(sb)
        } catch (_: Throwable) {
        }
    }

    private fun start(ctx: Context, i: Intent): Boolean = try {
        ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: Exception) {
        false
    }

    fun toast(ctx: Context, msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
}

/** Carian: awalan > awalan perkataan > huruf awal > mengandungi > package. */
fun filterApps(apps: List<AppEntry>, query: String): List<AppEntry> {
    val s = query.trim().lowercase()
    if (s.isEmpty()) return apps
    return apps.mapNotNull { a ->
        val l = a.label.lowercase()
        val words = l.split(' ', '-', '_', '.').filter { it.isNotEmpty() }
        val initials = words.joinToString("") { it.take(1) }
        val score = when {
            l.startsWith(s) -> 0
            words.any { it.startsWith(s) } -> 1
            initials.startsWith(s) -> 2
            l.contains(s) -> 3
            a.pkg.lowercase().contains(s) -> 4
            else -> -1
        }
        if (score < 0) null else score to a
    }
        .sortedWith(compareBy<Pair<Int, AppEntry>>({ it.first }, { it.second.label.lowercase() }))
        .map { it.second }
}
