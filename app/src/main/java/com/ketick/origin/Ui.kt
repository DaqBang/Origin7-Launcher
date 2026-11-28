package com.ketick.origin

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.semantics.Role
import android.view.View
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

enum class Screen { HOME, DRAWER, SETTINGS, VAULT, PICK }

data class SheetAction(val label: String, val danger: Boolean = false, val run: () -> Unit)
data class Sheet(val title: String, val actions: List<SheetAction>)
data class Prompt(val title: String, val initial: String, val password: Boolean = false, val onDone: (String) -> Unit)

/** Keadaan UI global. */
object Ui {
    var screen by mutableStateOf(Screen.HOME)
    var sheet by mutableStateOf<Sheet?>(null)
    var prompt by mutableStateOf<Prompt?>(null)
    var moving by mutableStateOf<String?>(null)
    var openFolder by mutableStateOf<String?>(null)

    /** Naik setiap kali kembali ke home: ikon melantun. */
    var enterTick by mutableIntStateOf(0)

    /** Naik bila butang Home ditekan semasa di home: balik ke halaman 1. */
    var homeTick by mutableIntStateOf(0)

    /** Naik bila "Papan pemuka" dipilih dari menu home (alternatif leret kanan). */
    var dashTick by mutableIntStateOf(0)

    var pickWallpaper: () -> Unit = {}
    var pickMode by mutableStateOf(PickMode.VAULT)
    var control by mutableStateOf(false)
    var edit by mutableStateOf(false)
    var focusSearch by mutableStateOf(false)

    /** Mod gelap berkesan (tetapan + sistem + mod Tidur). */
    var dark by mutableStateOf(false)
    var resumed by mutableStateOf(false)
    var mood by mutableStateOf(currentMood())
    var moodTick by mutableIntStateOf(0)

    /** Mesej ringkas di Island (cth tukar mod konteks). */
    var flashText by mutableStateOf("")
    var flashTick by mutableIntStateOf(0)
    fun flash(msg: String) {
        flashText = msg
        flashTick++
    }

    /** Kedudukan ikon terakhir yang diketuk (untuk animasi buka app). */
    var launchFrom: Rect? = null
    var rootView: View? = null

    fun closeAll() {
        sheet = null
        prompt = null
        moving = null
        openFolder = null
        control = false
        edit = false
        screen = Screen.HOME
    }
}

fun accent(): Color {
    // #6 Warna ikut album art bila muzik dimainkan.
    val art = Island.artColors
    if (Store.musicColor && art != null && Island.media?.playing == true) return art[0]
    if (Store.accent != 0) return Color(Store.accent)
    // Minimal: monokrom + satu aksen biru, kontras >= 4.5:1 pada latar.
    if (Store.minimal && Store.wallSource != WallSource.CUSTOM) {
        return if (Backdrop.light) Tok.minAccentLight else Tok.minAccentDark
    }
    return if (Store.wallSource == WallSource.LIVE) Aurora.accent() else Backdrop.accentAuto
}

/** Saiz teks minimum (UI/UX: tiada teks < 12sp). */
private val MIN_TEXT = 12.sp

/**
 * Gaya teks. Teks cerah dapat bayang yang cukup pekat supaya kontras kekal
 * atas wallpaper terang/hidup; teks gelap atas latar cerah dapat halo putih nipis.
 */
fun txt(size: TextUnit, weight: FontWeight = FontWeight.Normal, color: Color = Backdrop.on): TextStyle {
    val s = if (size.isSp && size.value < MIN_TEXT.value) MIN_TEXT else size
    val busyWall = Store.wallSource == WallSource.CUSTOM || Store.wallSource == WallSource.LIVE
    val shadow = when {
        color.luminance() > 0.5f -> Shadow(Color.Black.copy(alpha = if (busyWall) 0.6f else 0.35f), Offset(0f, 1f), if (busyWall) 10f else 6f)
        busyWall -> Shadow(Color.White.copy(alpha = 0.45f), Offset(0f, 0f), 8f)
        else -> null
    }
    return TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = s,
        fontWeight = weight,
        color = color,
        shadow = shadow,
    )
}

/** #10 Fizik spring: tekan = mengecil kenyal, lepas = melantun. */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.elastic(onClick: () -> Unit, onLongClick: (() -> Unit)? = null, label: String? = null): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    // Minimal: tekan lebih halus; gerakan dikurangkan: tiada skala.
    val target = when {
        !pressed || Look.reduced -> 1f
        Look.minimal -> 0.96f
        else -> 0.9f
    }
    val s by animateFloatAsState(
        target,
        if (Look.minimal) spring(dampingRatio = 0.9f, stiffness = 600f) else spring(dampingRatio = 0.42f, stiffness = 420f),
        label = "press",
    )
    this
        .graphicsLayer {
            scaleX = s
            scaleY = s
        }
        .combinedClickable(
            interactionSource = src,
            indication = null,
            role = Role.Button,
            onClickLabel = label,
            onClick = onClick,
            onLongClick = onLongClick?.let { lc ->
                {
                    if (Store.haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    lc()
                }
            },
        )
}

/** Halang sentuhan daripada tembus ke home di belakang overlay. */
fun Modifier.blockTouches(): Modifier = pointerInput(Unit) {
    awaitEachGesture { awaitFirstDown(requireUnconsumed = false) }
}

@Composable
fun SheetHost() {
    val s = Ui.sheet
    var last by remember { mutableStateOf<Sheet?>(null) }
    if (s != null) last = s

    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(s != null, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Tok.scrim.copy(alpha = 0.45f))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        Ui.sheet = null
                    },
            )
        }
        AnimatedVisibility(
            s != null,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(spring(dampingRatio = 0.78f, stiffness = 380f)) { it },
            exit = slideOutVertically { it },
        ) {
            val sh = last ?: return@AnimatedVisibility
            GlassBox(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(12.dp),
                corner = 30.dp,
                tint = Color.Black.copy(alpha = 0.45f),
            ) {
                Column(
                    Modifier
                        .heightIn(max = 560.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 10.dp),
                ) {
                    Text(sh.title, style = txt(13.sp, FontWeight.Medium, Color.White.copy(alpha = 0.6f)), modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                    sh.actions.forEach { a ->
                        Text(
                            a.label,
                            style = txt(17.sp, color = if (a.danger) Tok.danger else Color.White),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    Ui.sheet = null
                                    a.run()
                                }
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PromptHost() {
    val p = Ui.prompt ?: return
    var value by remember(p) { mutableStateOf(p.initial) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(p) {
        delay(120)
        focus.requestFocus()
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Tok.scrim.copy(alpha = 0.5f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { Ui.prompt = null }
            .imePadding(),
        contentAlignment = Alignment.Center,
    ) {
        GlassBox(Modifier.fillMaxWidth().padding(28.dp), corner = 28.dp, tint = Color.Black.copy(alpha = 0.45f)) {
            Column(Modifier.padding(20.dp)) {
                Text(p.title, style = txt(15.sp, FontWeight.Medium, Color.White))
                Spacer(Modifier.height(14.dp))
                BasicTextField(
                    value = value,
                    onValueChange = { value = it },
                    singleLine = true,
                    textStyle = txt(18.sp, color = Color.White),
                    cursorBrush = SolidColor(accent()),
                    visualTransformation = if (p.password) PasswordVisualTransformation() else VisualTransformation.None,
                    keyboardOptions = KeyboardOptions(keyboardType = if (p.password) KeyboardType.NumberPassword else KeyboardType.Text),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                        .padding(14.dp)
                        .focusRequester(focus),
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    "Simpan",
                    style = txt(16.sp, FontWeight.SemiBold, accent()),
                    modifier = Modifier
                        .align(Alignment.End)
                        .clickable {
                            Ui.prompt = null
                            p.onDone(value.trim())
                        }
                        .padding(8.dp),
                )
            }
        }
    }
}
