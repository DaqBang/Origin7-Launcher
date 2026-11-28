package com.ketick.origin

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.ui.graphics.vector.ImageVector
import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import androidx.palette.graphics.Palette
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.delay

data class MediaInfo(val title: String, val artist: String, val playing: Boolean)
data class TimerInfo(val app: String, val title: String, val base: Long, val countDown: Boolean, val intent: PendingIntent?)

/** #9 Island: media yang dimainkan + pemasa/jam randik + cas. */
object Island {
    var media by mutableStateOf<MediaInfo?>(null)
    var timer by mutableStateOf<TimerInfo?>(null)
    private var controller: MediaController? = null

    /** [utama, gelap, cerah] dari album art. */
    var artColors by mutableStateOf<List<Color>?>(null)
        private set
    private var lastArt: Bitmap? = null

    private val cb = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = refresh()
        override fun onMetadataChanged(metadata: MediaMetadata?) = refresh()
        override fun onSessionDestroyed() {
            controller = null
            media = null
        }
    }

    fun hasAccess(ctx: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)

    fun bind(list: List<MediaController>) {
        val pick = list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: list.firstOrNull()
        if (pick?.sessionToken != controller?.sessionToken) {
            controller?.unregisterCallback(cb)
            controller = pick
            pick?.registerCallback(cb, Handler(Looper.getMainLooper()))
        }
        refresh()
    }

    private fun refresh() {
        val c = controller
        val md = c?.metadata
        val title = md?.getString(MediaMetadata.METADATA_KEY_TITLE)
        val art = md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: md?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        if (art == null) {
            lastArt = null
            artColors = null
        } else if (art !== lastArt) {
            lastArt = art
            artColors = runCatching {
                val soft = if (art.config == Bitmap.Config.HARDWARE) art.copy(Bitmap.Config.ARGB_8888, false) else art
                val p = Palette.from(soft).maximumColorCount(16).generate()
                val main = p.getVibrantColor(p.getDominantColor(0xFF5B5BFF.toInt()))
                val dark = p.getDarkVibrantColor(p.getDarkMutedColor(0xFF101020.toInt()))
                val light = p.getLightVibrantColor(p.getLightMutedColor(0xFFB9A8FF.toInt()))
                listOf(Color(main), Color(dark), Color(light))
            }.getOrNull()
        }
        media = if (c == null || title.isNullOrBlank()) {
            null
        } else {
            MediaInfo(
                title = title,
                artist = md.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: "",
                playing = c.playbackState?.state == PlaybackState.STATE_PLAYING,
            )
        }
    }

    fun toggle() {
        val c = controller ?: return
        if (c.playbackState?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause() else c.transportControls.play()
    }

    fun next() = controller?.transportControls?.skipToNext()
    fun prev() = controller?.transportControls?.skipToPrevious()
}

class IslandService : NotificationListenerService() {
    private var msm: MediaSessionManager? = null
    private val listener = MediaSessionManager.OnActiveSessionsChangedListener { list ->
        Island.bind(list ?: emptyList())
    }

    override fun onListenerConnected() {
        msm = getSystemService(MediaSessionManager::class.java)
        val cn = ComponentName(this, IslandService::class.java)
        try {
            msm?.addOnActiveSessionsChangedListener(listener, cn)
            Island.bind(msm?.getActiveSessions(cn) ?: emptyList())
        } catch (_: SecurityException) {
        }
        scanTimers()
    }

    override fun onListenerDisconnected() {
        msm?.removeOnActiveSessionsChangedListener(listener)
        Island.bind(emptyList())
        Island.timer = null
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) = scanTimers()
    override fun onNotificationRemoved(sbn: StatusBarNotification) = scanTimers()

    /** Notifikasi dengan kronometer = pemasa / jam randik / panggilan. */
    private fun scanTimers() {
        val list = try {
            activeNotifications
        } catch (_: Exception) {
            null
        } ?: return
        val hit = list.firstOrNull { it.notification.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER) }
        Island.timer = hit?.let { sbn ->
            val n = sbn.notification
            val label = runCatching {
                packageManager.getApplicationLabel(packageManager.getApplicationInfo(sbn.packageName, 0)).toString()
            }.getOrDefault(sbn.packageName)
            TimerInfo(
                app = label,
                title = n.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: "",
                base = n.`when`,
                countDown = n.extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN),
                intent = n.contentIntent,
            )
        }
    }
}

private fun artColors(): List<Color>? =
    if (Store.musicColor && Island.media?.playing == true) Island.artColors else null

private fun fmt(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%02d:%02d".format(s / 60, s % 60)
}

@Composable
fun IslandView() {
    val m = Island.media
    val t = Island.timer
    var showCharge by remember { mutableStateOf(false) }
    LaunchedEffect(Power.plugTime) {
        if (Power.plugTime > 0) {
            showCharge = true
            delay(4000)
            showCharge = false
        }
    }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(t) {
        while (t != null) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    var showFlash by remember { mutableStateOf(false) }
    LaunchedEffect(Ui.flashTick) {
        if (Ui.flashTick > 0) {
            showFlash = true
            delay(2600)
            showFlash = false
        }
    }
    if (!Store.island || (m == null && t == null && !showCharge && !showFlash)) return
    var expanded by remember { mutableStateOf(false) }
    val white = Color.White

    Box(Modifier.fillMaxWidth().padding(top = 6.dp), contentAlignment = Alignment.TopCenter) {
        GlassBox(
            Modifier
                .animateContentSize(spring(dampingRatio = 0.7f, stiffness = 320f))
                .widthIn(min = 140.dp, max = 330.dp)
                .elastic(onClick = { expanded = !expanded }),
            corner = 24.dp,
            tint = (if (Look.minimal) Tok.scrim else artColors()?.get(1) ?: Tok.scrim).copy(alpha = 0.6f),
        ) {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
                when {
                    showFlash -> Text(Ui.flashText, style = txt(14.sp, FontWeight.Medium, white))
                    showCharge -> IconText(Icons.Rounded.Bolt, "Mengecas · ${Power.pct}%", txt(14.sp, FontWeight.Medium, white))
                    m != null -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Glyph(if (m.playing) Icons.Rounded.GraphicEq else Icons.Rounded.Pause, if (m.playing) "Sedang main" else "Dijeda", 16.dp, accent())
                            Spacer(Modifier.width(10.dp))
                            Text(m.title, style = txt(14.sp, FontWeight.Medium, white), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (expanded) {
                            if (m.artist.isNotBlank()) Text(m.artist, style = txt(12.sp, color = white.copy(alpha = 0.7f)), maxLines = 1)
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                CtrlBtn(Icons.Rounded.SkipPrevious, "Lagu sebelum") { Island.prev() }
                                CtrlBtn(if (m.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (m.playing) "Jeda" else "Main") { Island.toggle() }
                                CtrlBtn(Icons.Rounded.SkipNext, "Lagu seterusnya") { Island.next() }
                            }
                        }
                    }
                    t != null -> {
                        val elapsed = if (t.countDown) t.base - now else now - t.base
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Glyph(Icons.Rounded.Timer, null, 16.dp, accent())
                            Spacer(Modifier.width(10.dp))
                            Text(fmt(elapsed), style = txt(15.sp, FontWeight.SemiBold, white))
                            Spacer(Modifier.width(10.dp))
                            Text(t.app, style = txt(12.sp, color = white.copy(alpha = 0.7f)), maxLines = 1)
                        }
                        if (expanded && t.title.isNotBlank()) {
                            Text(
                                t.title,
                                style = txt(12.sp, color = white.copy(alpha = 0.8f)),
                                modifier = Modifier.clickable { runCatching { t.intent?.send() } },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CtrlBtn(icon: ImageVector, desc: String, onClick: () -> Unit) {
    IconTap(icon, desc, 22.dp, Color.White, onClick)
}
