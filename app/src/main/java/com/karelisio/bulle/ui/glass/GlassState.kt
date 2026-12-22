package com.karelisio.bulle.ui.glass

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Shader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.PowerManager
import android.view.Display
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.scale
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.karelisio.bulle.core.settings.AppLook
import com.karelisio.bulle.core.settings.LookSettings
import com.karelisio.bulle.ui.components.rememberReduceMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.hypot

/** Écran très flou, étiré derrière une fenêtre. [brightness] : clarté (0 – 1), entre la moyenne et les zones claires. */
class GlassVeil(val image: ImageBitmap, val brightness: Float) {
    /** Opacité du voile posé dessus : renforcée si la clarté de l'écran s'oppose au thème, pour garder le texte lisible. */
    fun scrim(opacity: Float, darkTheme: Boolean): Float {
        val clash = if (darkTheme) brightness else 1f - brightness
        return opacity + (0.7f - opacity).coerceAtLeast(0f) * clash
    }
}

/**
 * Image réfléchie par le verre : réduite et adoucie, étirée sur l'écran ([screenWidth] × [screenHeight]).
 * [veil] : version très floue, pour le fond d'une fenêtre plein écran.
 */
class GlassBackdrop(val bitmap: Bitmap, screenWidth: Int, screenHeight: Int, val veil: GlassVeil? = null) {
    val scaleX = bitmap.width / screenWidth.toFloat()
    val scaleY = bitmap.height / screenHeight.toFloat()
    val shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
        if (Build.VERSION.SDK_INT >= 33) filterMode = BitmapShader.FILTER_MODE_LINEAR
    }
}

/** Verre d'une fenêtre (Volet, île, appli). Lu au dessin : ses changements ne recomposent rien. */
@Stable
class GlassState(
    /** Intensité des reflets (0 – 1). */
    val strength: Float,
    /** Opacité du voile derrière le Volet (0 – 1). */
    val veil: Float = LookSettings().veil,
) {
    var backdrop by mutableStateOf<GlassBackdrop?>(null)
        private set

    /** Apparition de l'image derrière le verre (0 – 1). */
    var reveal by mutableFloatStateOf(0f)
        private set

    /** Direction d'où vient la lumière (vecteur unitaire, suit l'inclinaison du téléphone). */
    var light by mutableStateOf(GlassLight.REST)

    /** Lu à chaque dessin : fait suivre l'image quand la fenêtre translate ses surfaces (ouverture du Volet). */
    var motion: () -> Float = { 0f }

    internal val painter by lazy { if (Build.VERSION.SDK_INT >= 33 && GlassSupported) GlassPainter() else null }

    /** Image permanente (écrans de l'appli). */
    fun set(b: GlassBackdrop) {
        backdrop = b
        reveal = 1f
    }

    /** Capture : apparaît en fondu (exige une horloge d'images). */
    suspend fun show(b: GlassBackdrop) {
        backdrop = b
        animate(reveal, 1f, animationSpec = tween(220)) { v, _ -> reveal = v }
    }

    suspend fun hide() {
        animate(reveal, 0f, animationSpec = tween(180)) { v, _ -> reveal = v }
        clear()
    }

    /** Oublie la capture. */
    fun clear() {
        backdrop = null
        reveal = 0f
    }
}

/** Verre en vigueur, ou null pour le style Material. */
val LocalGlass = compositionLocalOf<GlassState?> { null }

/** Vrai à l'intérieur d'une plaque de verre. */
internal val LocalInsideGlass = compositionLocalOf { false }

fun LookSettings.glassState(): GlassState? =
    if (look == AppLook.GLASS) GlassState(reflections.coerceIn(0f, 1f), veil.coerceIn(0f, 1f)) else null

/** Lumière du verre selon la gravité (logique pure, testée). */
object GlassLight {
    /** Téléphone tenu normalement : lumière en haut à gauche. */
    val REST = of(0f, 7f)

    /** [gx], [gy] : gravité dans le repère de l'écran, en m/s². */
    fun of(gx: Float, gy: Float): Offset {
        val x = -0.5f + gx / 9.81f * 1.6f
        val y = -0.8f - (gy - 7f) / 9.81f * 0.9f
        val l = hypot(x, y)
        return if (l < 0.05f) Offset(0f, -1f) else Offset(x / l, y / l)
    }
}

/** Fait suivre l'inclinaison du téléphone aux reflets, tant que la fenêtre est affichée. */
@Composable
fun GlassTilt(state: GlassState?) {
    val context = LocalContext.current
    val reduce = rememberReduceMotion()
    LifecycleResumeEffect(state, reduce) {
        val sensors = context.getSystemService(SensorManager::class.java)
        val sensor = sensors?.getDefaultSensor(Sensor.TYPE_GRAVITY)
        val listener = if (state == null || reduce || sensor == null || isPowerSave(context)) null else object : SensorEventListener {
            private var gx = 0f
            private var gy = 7f
            override fun onSensorChanged(e: SensorEvent) {
                gx += (e.values[0] - gx) * 0.2f
                gy += (e.values[1] - gy) * 0.2f
                val l = GlassLight.of(gx, gy)
                // Téléphone immobile : aucun redessin.
                if (abs(l.x - state.light.x) + abs(l.y - state.light.y) > 0.02f) state.light = l
            }

            override fun onAccuracyChanged(s: Sensor?, accuracy: Int) = Unit
        }
        if (listener != null) sensors.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onPauseOrDispose { if (listener != null) sensors.unregisterListener(listener) }
    }
}

private fun isPowerSave(context: Context) = context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true

/**
 * Capture unique de l'écran pour les reflets, demandée à l'ouverture. Elle reste en mémoire vive,
 * réduite au quart et floutée, jamais écrite ni transmise.
 */
object GlassCapture {
    private const val REDUCTION = 4

    /** Null : économie d'énergie, Android 12 (pas de shader), capture refusée ou écran protégé (image noire). */
    suspend fun take(service: AccessibilityService): GlassBackdrop? {
        if (!GlassSupported || isPowerSave(service)) return null
        val shot = request(service) ?: return null
        return withContext(Dispatchers.Default) {
            runCatching {
                shot.hardwareBuffer.use { buffer ->
                    val full = Bitmap.wrapHardwareBuffer(buffer, shot.colorSpace)?.copy(Bitmap.Config.ARGB_8888, false) ?: return@use null
                    // Deux réductions de moitié : moyenne exacte, sans crénelage.
                    val small = full.scale(full.width / 2, full.height / 2)
                        .let { it.scale(full.width / REDUCTION, full.height / REDUCTION) }
                    val pixels = IntArray(small.width * small.height)
                    small.getPixels(pixels, 0, small.width, 0, 0, small.width, small.height)
                    if (pixels.all { it and 0xFFFFFF == 0 }) return@use null
                    repeat(2) { boxBlur(pixels, small.width, small.height, 3) }
                    val image = Bitmap.createBitmap(pixels, small.width, small.height, Bitmap.Config.ARGB_8888)
                    GlassBackdrop(image, full.width, full.height, veil(image))
                }
            }.getOrNull()
        }
    }

    /** Fond très flou : encore réduit au quart, il ne coûte presque rien et s'étire sans pixels visibles. */
    internal fun veil(image: Bitmap): GlassVeil {
        val half = image.scale((image.width / 2).coerceAtLeast(1), (image.height / 2).coerceAtLeast(1))
        val tiny = half.scale((image.width / 4).coerceAtLeast(1), (image.height / 4).coerceAtLeast(1))
        val px = IntArray(tiny.width * tiny.height)
        tiny.getPixels(px, 0, tiny.width, 0, 0, tiny.width, tiny.height)
        repeat(2) { boxBlur(px, tiny.width, tiny.height, 3) }
        val luma = px.map { ((it shr 16 and 0xFF) * 0.299f + (it shr 8 and 0xFF) * 0.587f + (it and 0xFF) * 0.114f) / 255f }.sorted()
        val brightness = (luma.average().toFloat() + luma[luma.size * 9 / 10]) / 2
        return GlassVeil(Bitmap.createBitmap(px, tiny.width, tiny.height, Bitmap.Config.ARGB_8888).asImageBitmap(), brightness)
    }

    private suspend fun request(service: AccessibilityService): AccessibilityService.ScreenshotResult? =
        suspendCancellableCoroutine { cont ->
            val callback = object : AccessibilityService.TakeScreenshotCallback {
                override fun onSuccess(result: AccessibilityService.ScreenshotResult) =
                    cont.resume(result) { _, r, _ -> r.hardwareBuffer.close() }

                override fun onFailure(errorCode: Int) = cont.resume(null)
            }
            runCatching { service.takeScreenshot(Display.DEFAULT_DISPLAY, Dispatchers.Default.asExecutor(), callback) }
                .onFailure { if (cont.isActive) cont.resume(null) }
        }

    /** Flou moyen séparable de rayon [r], bords prolongés (logique pure, testée). */
    internal fun boxBlur(px: IntArray, w: Int, h: Int, r: Int) {
        val line = IntArray(maxOf(w, h))
        fun pass(start: Int, step: Int, n: Int) {
            for (i in 0 until n) line[i] = px[start + i * step]
            var red = 0
            var green = 0
            var blue = 0
            fun add(i: Int, sign: Int) {
                val c = line[i.coerceIn(0, n - 1)]
                red += sign * (c shr 16 and 0xFF)
                green += sign * (c shr 8 and 0xFF)
                blue += sign * (c and 0xFF)
            }
            for (i in -r..r) add(i, 1)
            val k = 2 * r + 1
            for (i in 0 until n) {
                px[start + i * step] = (0xFF shl 24) or (red / k shl 16) or (green / k shl 8) or (blue / k)
                add(i + r + 1, 1)
                add(i - r, -1)
            }
        }
        for (y in 0 until h) pass(y * w, 1, w)
        for (x in 0 until w) pass(x, w, h)
    }
}
