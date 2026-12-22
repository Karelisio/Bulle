package com.karelisio.bulle.ui.glass

import androidx.compose.ui.layout.onSizeChanged
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import com.karelisio.bulle.core.settings.LookSettings
import com.karelisio.bulle.core.settings.SettingsRepository
import com.karelisio.bulle.ui.theme.LocalHighContrast
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private const val AURORA_W = 90
private const val AURORA_H = 200

/**
 * Style de l'interface pour les écrans de l'appli. En Liquid Glass, un fond coloré (couleurs du
 * thème) remplace le fond uni : rien n'est affiché derrière l'appli, c'est lui que le verre reflète.
 * L'arbre reste le même dans les deux styles : changer de style ne réinitialise pas la navigation.
 */
@Composable
fun GlassApp(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val look by remember { SettingsRepository.flow(context).map { it.look }.distinctUntilChanged() }.collectAsState(LookSettings())
    val scheme = MaterialTheme.colorScheme
    val highContrast = LocalHighContrast.current
    val glass = remember(look, highContrast) { if (highContrast) null else look.glassState() }
    val aurora = remember(scheme, glass) { glass?.let { aurora(scheme) } }
    var size by remember { mutableStateOf(IntSize.Zero) }
    LaunchedEffect(glass, aurora, size) {
        if (glass != null && aurora != null && size != IntSize.Zero) glass.set(GlassBackdrop(aurora, size.width, size.height))
    }
    GlassTilt(glass)
    MaterialTheme(
        colorScheme = if (glass != null) scheme.copy(background = Color.Transparent) else scheme,
        motionScheme = MaterialTheme.motionScheme,
        shapes = MaterialTheme.shapes,
        typography = MaterialTheme.typography,
    ) {
        CompositionLocalProvider(LocalGlass provides glass) {
            Box(
                Modifier.fillMaxSize().drawBehind {
                    if (glass == null || aurora == null) return@drawBehind
                    drawImage(aurora.asImageBitmap(), dstSize = IntSize(this.size.width.toInt(), this.size.height.toInt()))
                }.onSizeChanged { size = it },
            ) { content() }
        }
    }
}

/** Halos doux aux couleurs du thème ; le haut garde la couleur des barres de titre. */
private fun aurora(scheme: ColorScheme): Bitmap {
    val bitmap = Bitmap.createBitmap(AURORA_W, AURORA_H, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(scheme.surface.toArgb())
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    fun halo(x: Float, y: Float, r: Float, color: Color, alpha: Float) {
        val cx = x * AURORA_W
        val cy = y * AURORA_H
        paint.shader = RadialGradient(cx, cy, r * AURORA_H, color.copy(alpha = alpha).toArgb(), color.copy(alpha = 0f).toArgb(), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, AURORA_W.toFloat(), AURORA_H.toFloat(), paint)
    }
    halo(0.05f, 0.42f, 0.26f, scheme.primary, 0.55f)
    halo(1f, 0.62f, 0.28f, scheme.tertiary, 0.5f)
    halo(0.25f, 0.95f, 0.3f, scheme.secondary, 0.5f)
    halo(0.95f, 0.28f, 0.16f, scheme.primaryContainer, 0.6f)
    return bitmap
}
