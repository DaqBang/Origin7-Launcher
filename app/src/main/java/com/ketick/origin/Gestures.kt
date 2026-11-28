package com.ketick.origin

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset

/** Tindakan yang boleh diletak pada gestur (leret bawah, ketuk dua kali, bucu). */
enum class GestureAct(val label: String) {
    NONE("Tiada"),
    NOTIF("Notifikasi"),
    CONTROL("Panel kawalan"),
    SEARCH("Carian"),
    DRAWER("Drawer"),
    LOCK("Kunci skrin"),
    TORCH("Lampu suluh"),
    VAULT("Vault"),
    EDIT("Mod edit home"),
}

enum class Corner(val label: String, val glyph: String) {
    TL("Atas kiri", "◤"), TR("Atas kanan", "◥"), BL("Bawah kiri", "◣"), BR("Bawah kanan", "◢")
}

fun Corner.alignment(): Alignment = when (this) {
    Corner.TL -> Alignment.TopStart
    Corner.TR -> Alignment.TopEnd
    Corner.BL -> Alignment.BottomStart
    Corner.BR -> Alignment.BottomEnd
}

fun cornerAt(p: Offset, w: Float, h: Float, zone: Float): Corner? {
    val left = p.x < zone
    val right = p.x > w - zone
    val top = p.y < zone
    val bottom = p.y > h - zone
    return when {
        top && left -> Corner.TL
        top && right -> Corner.TR
        bottom && left -> Corner.BL
        bottom && right -> Corner.BR
        else -> null
    }
}

fun cornerOrigin(c: Corner, w: Float, h: Float) = when (c) {
    Corner.TL -> Offset(0f, 0f)
    Corner.TR -> Offset(w, 0f)
    Corner.BL -> Offset(0f, h)
    Corner.BR -> Offset(w, h)
}

/** Nilai bucu: "" (tiada), "ACT:LOCK", "APP:pkg/cls". */
fun cornerLabel(v: String, byKey: Map<String, AppEntry>): String = when {
    v.startsWith("APP:") -> byKey[v.removePrefix("APP:")]?.label ?: "App hilang"
    v.startsWith("ACT:") -> runCatching { GestureAct.valueOf(v.removePrefix("ACT:")).label }.getOrDefault("?")
    else -> "Tiada"
}

object Gestures {
    fun perform(ctx: Context, a: GestureAct) {
        when (a) {
            GestureAct.NONE -> Unit
            GestureAct.NOTIF -> Apps.expandNotifications(ctx)
            GestureAct.CONTROL -> Ui.control = true
            GestureAct.SEARCH -> {
                Ui.focusSearch = true
                Ui.screen = Screen.DRAWER
            }
            GestureAct.DRAWER -> Ui.screen = Screen.DRAWER
            GestureAct.LOCK -> LockService.lock(ctx)
            GestureAct.TORCH -> Torch.toggle(ctx)
            GestureAct.VAULT -> Vault.open(ctx)
            GestureAct.EDIT -> Ui.edit = true
        }
    }

    fun runCorner(ctx: Context, c: Corner) {
        val v = Store.corners[c] ?: return
        when {
            v.startsWith("APP:") -> Apps.launch(ctx, v.removePrefix("APP:"))
            v.startsWith("ACT:") -> runCatching { GestureAct.valueOf(v.removePrefix("ACT:")) }.getOrNull()?.let { perform(ctx, it) }
        }
    }
}

/** #22 Kunci skrin melalui Accessibility (GLOBAL_ACTION_LOCK_SCREEN). */
class LockService : AccessibilityService() {
    override fun onServiceConnected() {
        instance = this
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    companion object {
        var instance: LockService? = null
            private set

        val enabled: Boolean get() = instance != null

        fun lock(ctx: Context): Boolean {
            val s = instance
            if (s == null) {
                Apps.toast(ctx, "Hidupkan \"Origin7 Lock\" dalam Kebolehcapaian")
                openSettings(ctx)
                return false
            }
            return s.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
        }

        fun openSettings(ctx: Context) {
            runCatching {
                ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }
}
