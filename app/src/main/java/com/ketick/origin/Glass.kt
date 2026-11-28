package com.ketick.origin

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.util.LruCache
import android.view.WindowManager
import androidx.compose.foundation.Image
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalTime
import kotlin.math.abs
import kotlin.math.max

// =====================================================================
// 1. Wallpaper "Cahaya & Bayang" + paralaks (#3) + aksen auto (#4)
// =====================================================================

object Backdrop {
    /** Bitmap wallpaper sebesar skrin + margin paralaks di setiap sisi. */
    var image by mutableStateOf<ImageBitmap?>(null)
        private set
    var margin by mutableStateOf(0f)
        private set
    var screenW by mutableStateOf(1080f)
        private set
    var screenH by mutableStateOf(2400f)
        private set

    private var onWall by mutableStateOf(Color.White)
    private var lightWall by mutableStateOf(false)

    /** Warna teks/ikon atas wallpaper: mod gelap sentiasa putih. */
    val on: Color get() = if (Ui.dark) Color.White else onWall

    /** Wallpaper cerah DAN mod cerah. */
    val light: Boolean get() = !Ui.dark && lightWall

    /** Wallpaper cerah dalam mod gelap: perlu dimalapkan. */
    val dimForDark: Boolean get() = Ui.dark && lightWall
    var accentAuto by mutableStateOf(Tok.accentDefault)
        private set

    fun isNight(): Boolean {
        val h = LocalTime.now().hour
        return h < 7 || h >= 19
    }

    suspend fun rebuild(ctx: Context) {
        val result = withContext(Dispatchers.Default) {
            val b = ctx.getSystemService(WindowManager::class.java).currentWindowMetrics.bounds
            val w = b.width()
            val h = b.height()
            val m = w * 0.05f
            val bw = (w + 2 * m).toInt()
            val bh = (h + 2 * m).toInt()
            val bmp = if (Store.minimal && Store.wallSource != WallSource.CUSTOM && Store.wallSource != WallSource.LIVE) {
                val night = when (Store.wallSource) {
                    WallSource.DAY -> false
                    WallSource.NIGHT -> true
                    else -> isNight() || Ui.dark
                }
                generateFlat(bw, bh, night)
            } else when (Store.wallSource) {
                WallSource.LIVE -> generate(bw / 8, bh / 8, isNight() || Ui.dark)
                WallSource.CUSTOM -> Wall.loadCropped(ctx, bw, bh) ?: generate(bw, bh, isNight())
                WallSource.DAY -> generate(bw, bh, false)
                WallSource.NIGHT -> generate(bw, bh, true)
                WallSource.AUTO -> generate(bw, bh, isNight() || Ui.dark)
            }
            val pal = Palette.from(bmp).maximumColorCount(16).generate()
            val accent = pal.getVibrantColor(pal.getLightVibrantColor(0xFF4F8BFF.toInt()))
            val px = Bitmap.createScaledBitmap(bmp, 1, 1, true).getPixel(0, 0)
            val lum = Color(px).luminance()
            Quad(bmp.asImageBitmap(), m, Color(accent), lum, w.toFloat(), h.toFloat())
        }
        screenW = result.w
        screenH = result.h
        image = result.img
        margin = result.margin
        accentAuto = result.accent
        lightWall = result.lum > 0.6f && Store.wallSource != WallSource.LIVE
        onWall = if (lightWall) Tok.inkDark else Color.White
    }

    /** Minimal: latar zinc rata, gradien menegak yang hampir tak kelihatan. */
    private fun generateFlat(w: Int, h: Int, night: Boolean): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val cols = if (night) {
            intArrayOf(Tok.minDarkBg2.toArgb(), Tok.minDarkBg.toArgb())
        } else {
            intArrayOf(Tok.minLightBg.toArgb(), Tok.minLightBg2.toArgb())
        }
        p.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), cols, null, Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        return bmp
    }

    private data class Quad(val img: ImageBitmap, val margin: Float, val accent: Color, val lum: Float, val w: Float, val h: Float)

    private fun c(v: Long) = v.toInt()

    /** Wallpaper prosedural: gradien + bola cahaya lembut. */
    private fun generate(w: Int, h: Int, night: Boolean): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val base = if (night) {
            intArrayOf(c(0xFF070B1E), c(0xFF1B1240), c(0xFF0D2A3F))
        } else {
            intArrayOf(c(0xFF9DB8FF), c(0xFFF3C6E0), c(0xFFFFE2BF))
        }
        p.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), base, null, Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        val blobs = if (night) {
            listOf(
                Blob(0.2f, 0.22f, 0.55f, c(0xCC3D5AFE)),
                Blob(0.88f, 0.42f, 0.5f, c(0xAA9C27B0)),
                Blob(0.35f, 0.82f, 0.6f, c(0x9900BCD4)),
                Blob(0.92f, 0.92f, 0.35f, c(0x66FF4081)),
            )
        } else {
            listOf(
                Blob(0.15f, 0.18f, 0.5f, c(0xCCFFFFFF)),
                Blob(0.85f, 0.35f, 0.55f, c(0x998EC5FF)),
                Blob(0.3f, 0.8f, 0.6f, c(0x99FFB4A2)),
                Blob(0.9f, 0.88f, 0.4f, c(0x88B39DFF)),
            )
        }
        blobs.forEach { b ->
            val cx = b.x * w
            val cy = b.y * h
            val r = b.r * max(w, h)
            p.shader = RadialGradient(cx, cy, r, intArrayOf(b.color, b.color and 0x00FFFFFF), null, Shader.TileMode.CLAMP)
            cv.drawCircle(cx, cy, r, p)
        }
        return bmp
    }

    private data class Blob(val x: Float, val y: Float, val r: Float, val color: Int)
}

object Wall {
    private fun file(ctx: Context) = File(ctx.filesDir, "wallpaper.img")

    suspend fun import(ctx: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val input = ctx.contentResolver.openInputStream(uri) ?: error("no stream")
            input.use { inp -> file(ctx).outputStream().use { inp.copyTo(it) } }
            true
        }.getOrDefault(false)
    }

    /** Nyahkod (ikut EXIF) dan potong tengah ke saiz w x h. */
    fun loadCropped(ctx: Context, w: Int, h: Int): Bitmap? {
        val f = file(ctx)
        if (!f.exists()) return null
        return runCatching {
            val src = ImageDecoder.decodeBitmap(ImageDecoder.createSource(f)) { dec, info, _ ->
                var sample = 1
                while (info.size.width / (sample * 2) >= w && info.size.height / (sample * 2) >= h) sample *= 2
                dec.setTargetSampleSize(sample)
                dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
            val scale = max(w / src.width.toFloat(), h / src.height.toFloat())
            val sw = (src.width * scale).toInt().coerceAtLeast(w)
            val sh = (src.height * scale).toInt().coerceAtLeast(h)
            val scaled = Bitmap.createScaledBitmap(src, sw, sh, true)
            Bitmap.createBitmap(scaled, (sw - w) / 2, (sh - h) / 2, w, h)
        }.getOrNull()
    }
}

// =====================================================================
// 2. Kecondongan telefon untuk paralaks + cahaya dinamik
// =====================================================================

object Tilt : SensorEventListener {
    var offset by mutableStateOf(Offset.Zero)
        private set

    private var bx = 0f
    private var by = 0f
    private var cx = 0f
    private var cy = 0f
    private var ready = false
    private var running = false

    fun start(ctx: Context) {
        if (running || (!Look.parallax && !Look.dynLight && !Look.depth3d)) return
        val sm = ctx.getSystemService(SensorManager::class.java) ?: return
        val s = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        sm.registerListener(this, s, SensorManager.SENSOR_DELAY_GAME)
        running = true
    }

    fun stop(ctx: Context) {
        if (!running) return
        ctx.getSystemService(SensorManager::class.java)?.unregisterListener(this)
        running = false
        offset = Offset.Zero
    }

    override fun onSensorChanged(e: SensorEvent) {
        val gx = (e.values[0] / 9.81f).coerceIn(-1f, 1f)
        val gy = (e.values[1] / 9.81f).coerceIn(-1f, 1f)
        if (!ready) {
            bx = gx
            by = gy
            ready = true
        }
        // Garis dasar bergerak perlahan: pegangan biasa = tengah.
        bx += (gx - bx) * 0.01f
        by += (gy - by) * 0.01f
        val tx = ((gx - bx) * 3f).coerceIn(-1f, 1f)
        val ty = ((gy - by) * 3f).coerceIn(-1f, 1f)
        cx += (tx - cx) * 0.18f
        cy += (ty - cy) * 0.18f
        val n = Offset(cx, -cy)
        if (abs(n.x - offset.x) + abs(n.y - offset.y) > 0.004f) offset = n
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}

/** Lukis wallpaper supaya selari dengan skrin, dari kedudukan [origin] dalam root. */
fun DrawScope.drawBackdrop(origin: Offset, live: RuntimeShader? = null) {
    if (Store.wallSource == WallSource.LIVE && live != null) {
        Aurora.apply(live, origin, Backdrop.screenW, Backdrop.screenH)
        drawRect(ShaderBrush(live))
        return
    }
    val img = Backdrop.image ?: return
    val t = if (Look.parallax) Tilt.offset else Offset.Zero
    val m = Backdrop.margin
    drawImage(img, topLeft = Offset(-m + t.x * m * 0.9f - origin.x, -m + t.y * m * 0.9f - origin.y))
    if (Backdrop.dimForDark) drawRect(Color.Black.copy(alpha = 0.42f))
}

@Composable
fun BackdropLayer() {
    val live = remember { RuntimeShader(AURORA_SRC) }
    ComposeCanvas(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                // #2 Riak sentuhan pada wallpaper.
                renderEffect = RippleFx.effect(size.width, size.height, Fx.now)?.asComposeRenderEffect()
            },
    ) {
        Fx.now // baca supaya dilukis semula setiap bingkai bila hidup
        if (Backdrop.image == null && Store.wallSource != WallSource.LIVE) drawRect(Tok.fallbackBg) else drawBackdrop(Offset.Zero, live)
    }
}

// =====================================================================
// 1. Kaca membias sebenar (AGSL) + 2. kilauan ikut cahaya
// =====================================================================

private const val GLASS_SRC = """
uniform shader content;
uniform float2 size;
uniform float radius;
uniform float2 light;
uniform float strength;
uniform float2 origin;
uniform float4 r0;
uniform float4 r1;
uniform float4 r2;
uniform float chroma;
uniform float shine;
$RIPPLE_FN

float sdRound(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 fc) {
    float2 c = size * 0.5;
    float2 p = fc - c;
    float d = sdRound(p, c, radius);
    float band = max(radius * 1.4, 18.0);
    float e = clamp(1.0 + d / band, 0.0, 1.0);
    e = e * e;
    float2 ex = float2(1.0, 0.0);
    float2 ey = float2(0.0, 1.0);
    float2 n = float2(
        sdRound(p + ex, c, radius) - sdRound(p - ex, c, radius),
        sdRound(p + ey, c, radius) - sdRound(p - ey, c, radius));
    n = normalize(n + float2(0.0001, 0.0001));
    float2 q = fc + origin;
    float2 dsp = rip(q, r0) + rip(q, r1) + rip(q, r2);
    float2 s = clamp(fc - n * e * strength + dsp, float2(1.0), size - 1.0);
    half4 col = content.eval(s);
    float2 sr = clamp(s - n * e * chroma, float2(1.0), size - 1.0);
    col.r = content.eval(sr).r;
    float2 L = normalize(light + float2(0.0001, 0.0));
    half spec = half((pow(clamp(dot(n, L), 0.0, 1.0), 3.0) * e * 0.5 + length(dsp) * 0.012) * shine);
    col.rgb = col.rgb + half3(spec, spec, spec);
    return col;
}
"""

/**
 * Panel kaca: wallpaper di belakang dikaburkan + dibiaskan di tepi,
 * kilauan bergerak ikut kecondongan telefon.
 */
@Composable
fun GlassBox(
    modifier: Modifier = Modifier,
    corner: Dp = 26.dp,
    tint: Color? = null,
    elevation: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val density = LocalDensity.current
    val shape = RoundedCornerShape(corner)
    var pos by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val shader = remember { RuntimeShader(GLASS_SRC) }
    val live = remember { RuntimeShader(AURORA_SRC) }
    val cornerPx = with(density) { corner.toPx() }
    val blurPx = with(density) { Store.glassBlur.dp.toPx() }
    val refrPx = with(density) { Store.refraction.dp.toPx() } * 0.5f
    val art = if (Store.musicColor && Island.media?.playing == true) Island.artColors else null
    val minimal = Look.minimal
    val fill = when {
        // Minimal: permukaan hampir legap, tanpa warna muzik.
        minimal && tint != null -> tint.copy(alpha = (tint.alpha + 0.25f).coerceAtMost(0.85f))
        minimal && (Ui.dark || !Backdrop.light) -> Tok.minSurfaceDark.copy(alpha = 0.72f)
        minimal -> Tok.minSurfaceLight.copy(alpha = 0.72f)
        tint != null -> tint
        art != null -> art[1].copy(alpha = if (Ui.dark) 0.42f else 0.22f)
        Ui.dark -> Tok.surfaceDark.copy(alpha = 0.38f)
        Backdrop.light -> Color.White.copy(alpha = 0.22f)
        else -> Color.White.copy(alpha = 0.10f)
    }
    val rim = if (Ui.dark) 0.28f else 0.55f
    val hairline = if (Backdrop.light && !Ui.dark) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.10f)

    Box(
        modifier
            .onGloballyPositioned {
                pos = it.positionInRoot()
                size = it.size
            }
            .then(
                if (elevation > 0.dp && Look.depth3d) {
                    Modifier.shadow(elevation, shape, clip = false, ambientColor = Color.Black.copy(alpha = 0.3f), spotColor = Color.Black.copy(alpha = 0.45f))
                } else {
                    Modifier
                },
            )
            .clip(shape),
    ) {
        ComposeCanvas(
            Modifier
                .matchParentSize()
                .graphicsLayer {
                    if (size.width > 0 && size.height > 0) {
                        val t = if (Look.dynLight) Tilt.offset else Offset.Zero
                        shader.setFloatUniform("size", size.width.toFloat(), size.height.toFloat())
                        shader.setFloatUniform("radius", cornerPx.coerceAtMost(size.minDimension / 2f))
                        shader.setFloatUniform("light", -0.55f + t.x * 0.9f, -0.83f + t.y * 0.9f)
                        shader.setFloatUniform("strength", refrPx)
                        shader.setFloatUniform("origin", pos.x, pos.y)
                        shader.setFloatUniform("chroma", if (minimal) 0f else 3f)
                        shader.setFloatUniform("shine", if (minimal) 0f else 1f)
                        Ripples.apply(shader, Fx.now)
                        val refr = RenderEffect.createRuntimeShaderEffect(shader, "content")
                        renderEffect = if (blurPx > 0f) {
                            val blur = RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
                            RenderEffect.createChainEffect(refr, blur).asComposeRenderEffect()
                        } else {
                            refr.asComposeRenderEffect()
                        }
                    }
                },
        ) {
            Fx.now
            drawBackdrop(pos, live)
        }
        Box(
            Modifier
                .matchParentSize()
                .background(fill)
                .then(
                    if (minimal) {
                        Modifier.border(1.dp, hairline, shape)
                    } else {
                        Modifier.border(
                            1.dp,
                            Brush.linearGradient(listOf(Color.White.copy(alpha = rim), Color.White.copy(alpha = 0.05f))),
                            shape,
                        )
                    },
                ),
        )
        content()
    }
}

private val IntSize.minDimension: Int get() = minOf(width, height)

// =====================================================================
// Ikon app
// =====================================================================

object AppIcons {
    private val cache = LruCache<String, ImageBitmap>(260)

    fun cached(key: String): ImageBitmap? = cache.get(key)

    /** [sig] = pek|tema|aksen, supaya cache berubah bila tetapan ikon berubah. */
    fun load(ctx: Context, app: AppEntry, px: Int, sig: String, accent: Int): ImageBitmap? {
        val k = app.key + "|" + sig
        cache.get(k)?.let { return it }
        return runCatching {
            val d = baseIcon(ctx, app) ?: error("tiada ikon")
            val bmp = if (Store.themedIcons) themedIcon(d, px, accent) else d.toBitmap(px, px)
            bmp.asImageBitmap()
        }.getOrNull()?.also { cache.put(k, it) }
    }
}

@Composable
fun AppIcon(app: AppEntry, size: Dp) {
    val ctx = LocalContext.current
    val px = with(LocalDensity.current) { 64.dp.roundToPx() }
    val acc = if (Store.themedIcons) accent().toArgb() else 0
    val sig = "${Store.iconPack}|${Store.themedIcons}|$acc"
    val bmp by produceState(AppIcons.cached(app.key + "|" + sig), app.key, sig) {
        if (value == null) value = withContext(Dispatchers.IO) { AppIcons.load(ctx, app, px, sig, acc) }
    }
    val shape = Store.iconShape.shape()
    val breath = if (Look.breathe) {
        val t = rememberInfiniteTransition(label = "breath")
        val dur = 2200 + (app.key.hashCode() and 0x3FF)
        t.animateFloat(1f, 1.045f, infiniteRepeatable(tween(dur, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b")
    } else {
        null
    }
    val mod = Modifier
        .size(size)
        .graphicsLayer {
            val s = breath?.value ?: 1f
            scaleX = s
            scaleY = s
        }
        .clip(shape)
    val b = bmp
    if (b == null) {
        Box(mod.background(Color.White.copy(alpha = 0.15f)))
    } else {
        Image(b, null, mod)
    }
}
