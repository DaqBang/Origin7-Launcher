package com.ketick.origin

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import java.time.LocalDateTime
import java.time.LocalTime

// =====================================================================
// Jam bingkai bersama: wallpaper hidup + riak berjalan hanya bila perlu
// =====================================================================

object Fx {
    /** Masa bingkai semasa (nano, asas System.nanoTime). */
    var now by mutableLongStateOf(System.nanoTime())
        internal set
    val seconds: Float get() = ((now / 1_000_000L) % 10_000_000L) / 1000f
}

/** #2 Riak sentuhan: 3 riak serentak. */
object Ripples {
    private val xs = FloatArray(3)
    private val ys = FloatArray(3)
    private val t0 = LongArray(3)
    private var idx = 0
    var last by mutableLongStateOf(0L)
        private set
    private const val LIFE = 1.6f

    fun add(p: Offset) {
        if (!Look.ripple) return
        xs[idx] = p.x
        ys[idx] = p.y
        t0[idx] = System.nanoTime()
        idx = (idx + 1) % 3
        last = System.nanoTime()
    }

    fun busy(now: Long = System.nanoTime()): Boolean = now - last < (LIFE * 1e9).toLong()

    /** (x, y, umur saat, aktif) dalam koordinat skrin. */
    fun uniform(i: Int, now: Long): FloatArray {
        val age = (now - t0[i]) / 1e9f
        val on = if (t0[i] != 0L && age in 0f..LIFE) 1f else 0f
        return floatArrayOf(xs[i], ys[i], age, on)
    }

    fun apply(sh: RuntimeShader, now: Long) {
        sh.setFloatUniform("r0", uniform(0, now))
        sh.setFloatUniform("r1", uniform(1, now))
        sh.setFloatUniform("r2", uniform(2, now))
    }
}

const val RIPPLE_FN = """
float2 rip(float2 q, float4 r) {
    if (r.w <= 0.0) return float2(0.0, 0.0);
    float age = r.z;
    float d = distance(q, r.xy);
    float k = d - age * 1100.0;
    float env = exp(-k * k / 3000.0) * (1.0 - age / 1.6);
    return (q - r.xy) / max(d, 1.0) * env * 22.0;
}
"""

private const val RIPPLE_SRC = """
uniform shader content;
uniform float2 size;
uniform float4 r0;
uniform float4 r1;
uniform float4 r2;
$RIPPLE_FN
half4 main(float2 fc) {
    float2 d = rip(fc, r0) + rip(fc, r1) + rip(fc, r2);
    float2 s = clamp(fc + d, float2(0.0, 0.0), size - 1.0);
    half4 c = content.eval(s);
    half glow = half(length(d) * 0.01);
    c.rgb = c.rgb + half3(glow, glow, glow);
    return c;
}
"""

object RippleFx {
    private val shader by lazy { RuntimeShader(RIPPLE_SRC) }

    /** RenderEffect untuk lapisan wallpaper, atau null jika tiada riak. */
    fun effect(w: Float, h: Float, now: Long): RenderEffect? {
        if (!Ripples.busy(now)) return null
        shader.setFloatUniform("size", w, h)
        Ripples.apply(shader, now)
        return RenderEffect.createRuntimeShaderEffect(shader, "content")
    }
}

// =====================================================================
// #1 Wallpaper hidup "Aurora"
// =====================================================================

const val AURORA_SRC = """
uniform float2 res;
uniform float2 origin;
uniform float time;
uniform float2 tilt;
uniform float3 base;
uniform float3 c1;
uniform float3 c2;
uniform float3 c3;

half4 main(float2 fc) {
    float2 p = (fc + origin) / res;
    p += tilt * 0.035;
    float t = time * 0.07;
    float a = 0.5 + 0.5 * sin(p.x * 3.0 + t * 2.0 + sin(p.y * 4.0 + t));
    float b = 0.5 + 0.5 * sin(p.y * 2.6 - t * 1.6 + sin(p.x * 5.0 - t * 1.3));
    float c = 0.5 + 0.5 * sin((p.x + p.y) * 3.4 + t * 1.2 + sin(p.x * 2.0 - t));
    float3 col = base;
    col = mix(col, c1, smoothstep(0.35, 1.0, a) * 0.85);
    col = mix(col, c2, smoothstep(0.40, 1.0, b) * 0.70);
    col = mix(col, c3, smoothstep(0.50, 1.0, c) * 0.55 * (1.1 - p.y));
    float v = 1.0 - smoothstep(0.25, 1.25, length(p - 0.5) * 1.4);
    col *= 0.78 + 0.22 * v;
    return half4(half3(col), 1.0);
}
"""

object Aurora {
    /** Warna semasa (base, c1, c2, c3) - dilerp ke sasaran setiap bingkai. */
    private val cur = arrayOf(Color(0xFF0B1026), Color(0xFF5B5BFF), Color(0xFF00C2D1), Color(0xFFB04BFF))

    private fun palette(): List<Color> {
        // #6 Warna ikut muzik.
        val art = Island.artColors
        if (Store.musicColor && art != null && Island.media?.playing == true) {
            return listOf(lerp(art[1], Color.Black, 0.55f), art[0], art[2], art[1])
        }
        val h = LocalTime.now().hour
        val p = when (h) {
            in 5..7 -> listOf(Color(0xFF1B1F4B), Color(0xFFFF8A4C), Color(0xFFFF5E8A), Color(0xFFFFC857))
            in 8..16 -> listOf(Color(0xFF2E6BD6), Color(0xFF5FD4FF), Color(0xFFB9A8FF), Color(0xFF7CF2C6))
            in 17..19 -> listOf(Color(0xFF2A1250), Color(0xFFFF4FA0), Color(0xFFFF9248), Color(0xFF8B5CFF))
            else -> listOf(Color(0xFF05060F), Color(0xFF6A3DFF), Color(0xFF00B3A6), Color(0xFF2F5BFF))
        }
        return if (Ui.dark) p.map { lerp(it, Color.Black, 0.35f) } else p
    }

    /** Dipanggil oleh pemacu bingkai: lerp warna perlahan-lahan. */
    fun step() {
        val t = palette()
        for (i in 0..3) cur[i] = lerp(cur[i], t[i], 0.03f)
    }

    fun accent(): Color = cur[1]

    /** Gerakan dikurangkan: terus ke warna sasaran, tiada peralihan. */
    fun snap() {
        val t = palette()
        for (i in 0..3) cur[i] = t[i]
    }

    fun apply(sh: RuntimeShader, origin: Offset, w: Float, h: Float) {
        val tilt = if (Look.parallax) Tilt.offset else Offset.Zero
        sh.setFloatUniform("res", w, h)
        sh.setFloatUniform("origin", origin.x, origin.y)
        sh.setFloatUniform("time", Fx.seconds)
        sh.setFloatUniform("tilt", tilt.x, tilt.y)
        fun c(n: String, col: Color) = sh.setFloatUniform(n, col.red, col.green, col.blue)
        c("base", cur[0])
        c("c1", cur[1])
        c("c2", cur[2])
        c("c3", cur[3])
    }
}

/** Pemacu bingkai: jalan bila wallpaper hidup, atau sementara riak aktif. */
@Composable
fun FrameDriver(resumed: Boolean) {
    // Gerakan dikurangkan: aurora dilukis statik (satu bingkai), tiada gelung.
    val live = Store.wallSource == WallSource.LIVE && Look.liveMotion
    LaunchedEffect(resumed, live, Ripples.last, Look.reduced) {
        if (!resumed) return@LaunchedEffect
        if (Store.wallSource == WallSource.LIVE && !live) {
            Aurora.snap()
            Fx.now = System.nanoTime()
        }
        var frame = 0
        while (true) {
            val t = withFrameNanos { it }
            frame++
            // Aurora cukup 30fps; riak 60fps.
            if (Ripples.busy(t) || frame % 2 == 0) {
                Fx.now = t
                if (live) Aurora.step()
            }
            if (!live && !Ripples.busy(t)) {
                Fx.now = t
                break
            }
        }
    }
}

// =====================================================================
// #7 Mod konteks: Kerja / Rumah / Tidur
// =====================================================================

enum class Mood(val label: String) {
    WORK("Kerja"), HOME("Rumah"), SLEEP("Tidur")
}

fun currentMood(): Mood {
    val now = LocalDateTime.now()
    val h = now.hour
    return when {
        h >= 23 || h < 6 -> Mood.SLEEP
        now.dayOfWeek.value <= 5 && h in 8..17 -> Mood.WORK
        else -> Mood.HOME
    }
}

/** Dock berkesan: dock konteks jika ada, jika tidak dock biasa. */
fun dockKeys(): List<String> {
    if (Store.contexts) {
        Store.moodDock[Ui.mood]?.takeIf { it.isNotEmpty() }?.let { return it }
    }
    return Store.dock
}
