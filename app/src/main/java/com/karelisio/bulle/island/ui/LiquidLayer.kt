package com.karelisio.bulle.island.ui

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope

/** Géométrie instantanée des deux bulles, en pixels, dans le repère de la fenêtre. */
class LiquidGeometry(
    val fill: androidx.compose.ui.graphics.Color,
    val outline: androidx.compose.ui.graphics.Color,
    val outlineWidth: Float,
    val topCorner: Float,
    val mainCenterX: Float,
    val mainCenterY: Float,
    val mainHalfW: Float,
    val mainHalfH: Float,
    val mainCorner: Float,
    val secCenterX: Float,
    val secCenterY: Float,
    val secRadius: Float,
    val alpha: Float,
    /** Lissage des angles (0 = arcs de cercle, 1 = superellipse). */
    val smoothing: Float = 0f,
) {
    /**
     * Zone à dessiner : les bulles seules (l'union douce ne déborde pas de plus de smoothK / 4,
     * + anticrénelage). Évite d'évaluer le champ de distance sur toute la fenêtre.
     */
    fun bounds(pad: Float, size: Size): Rect {
        var left = mainCenterX - mainHalfW
        var top = mainCenterY - mainHalfH
        var right = mainCenterX + mainHalfW
        var bottom = mainCenterY + mainHalfH
        if (secRadius > 0.5f) {
            left = minOf(left, secCenterX - secRadius)
            top = minOf(top, secCenterY - secRadius)
            right = maxOf(right, secCenterX + secRadius)
            bottom = maxOf(bottom, secCenterY + secRadius)
        }
        return Rect(
            (left - pad).coerceAtLeast(0f), (top - pad).coerceAtLeast(0f),
            (right + pad).coerceAtMost(size.width), (bottom + pad).coerceAtMost(size.height),
        )
    }
}

/**
 * Fond de l'île en « métaballe » (Android 13+) : la bulle principale et la secondaire
 * sont fusionnées par une union douce de champs de distance. Quand la secondaire s'éloigne,
 * un pont liquide s'étire puis se rompt, comme une goutte qui se détache.
 */
val LiquidSupported: Boolean by lazy {
    // Le shader est compilé une fois : en cas d'échec sur un appareil, repli sur le rendu simple.
    Build.VERSION.SDK_INT >= 33 && runCatching { RuntimeShader(LIQUID_AGSL) }.isSuccess
}

/** Champs de distance communs au fond de l'île et au verre (ui/glass). */
internal const val SDF_AGSL = """
// Rectangle arrondi avec des rayons différents en haut et en bas (y vers le bas).
// Coins : norme p d'exposant n (2 = arc de cercle exact, plus = superellipse « squircle »).
float sdRoundRect(float2 p, float2 b, float rTop, float rBottom, float n) {
    float r = p.y < 0.0 ? rTop : rBottom;
    float2 q = abs(p) - b + r;
    float2 m = max(q, 0.0);
    float l = n < 2.001 ? length(m) : pow(pow(m.x, n) + pow(m.y, n), 1.0 / n);
    return l + min(max(q.x, q.y), 0.0) - r;
}

float smin(float a, float b, float k) {
    float h = clamp(0.5 + 0.5 * (b - a) / k, 0.0, 1.0);
    return mix(b, a, h) - k * h * (1.0 - h);
}
"""

/** Shader de la scission liquide (réutilisé par la goutte des Bords). */
internal const val LIQUID_AGSL = """
uniform float2 mainCenter;
uniform float2 mainHalf;
uniform float mainCorner;
uniform float2 secCenter;
uniform float secRadius;
uniform float smoothK;
uniform float alpha;
uniform float topCorner;
uniform float4 fillColor;
uniform float4 outlineColor;
uniform float outlineWidth;
uniform float cornerExp;
""" + SDF_AGSL + """
half4 main(float2 p) {
    float d = sdRoundRect(p - mainCenter, mainHalf, topCorner, mainCorner, cornerExp);
    if (secRadius > 0.5) {
        float d2 = length(p - secCenter) - secRadius;
        d = smin(d, d2, smoothK);
    }
    float a = (1.0 - smoothstep(-0.8, 0.8, d)) * alpha;
    // Contour : bande intérieure de largeur outlineWidth.
    float o = outlineWidth > 0.0 ? smoothstep(-outlineWidth - 0.8, -outlineWidth + 0.8, d) : 0.0;
    float4 c = mix(fillColor, outlineColor, o);
    return half4(c * a);
}
"""

@RequiresApi(33)
private class LiquidShader {
    val shader = RuntimeShader(LIQUID_AGSL)
    val brush = ShaderBrush(shader)

    fun DrawScope.draw(g: LiquidGeometry, smoothK: Float) {
        shader.setFloatUniform("mainCenter", g.mainCenterX, g.mainCenterY)
        val half = minOf(g.mainHalfW, g.mainHalfH)
        shader.setFloatUniform("mainHalf", g.mainHalfW, g.mainHalfH)
        // Coins lissés : étendue allongée et exposant de superellipse (identiques au repli Bézier).
        val s = g.smoothing
        shader.setFloatUniform("mainCorner", CornerSmoothing.extent(g.mainCorner, s, half))
        shader.setFloatUniform("secCenter", g.secCenterX, g.secCenterY)
        shader.setFloatUniform("secRadius", g.secRadius)
        shader.setFloatUniform("smoothK", smoothK)
        shader.setFloatUniform("alpha", g.alpha)
        shader.setFloatUniform("topCorner", CornerSmoothing.extent(g.topCorner, s, half))
        shader.setFloatUniform("cornerExp", if (s <= CornerSmoothing.Epsilon) 2f else CornerSmoothing.exponent(s))
        shader.setFloatUniform("fillColor", g.fill.red, g.fill.green, g.fill.blue, g.fill.alpha)
        shader.setFloatUniform("outlineColor", g.outline.red, g.outline.green, g.outline.blue, g.outline.alpha)
        shader.setFloatUniform("outlineWidth", g.outlineWidth)
        if (g.alpha <= 0f) return
        val b = g.bounds(smoothK * 0.25f + 2f, size)
        if (!b.isEmpty) drawRect(brush, topLeft = b.topLeft, size = Size(b.width, b.height))
    }
}

/**
 * Dessine le fond noir liquide des deux bulles. [geometry] est lu dans la phase de dessin :
 * les animations ne provoquent que des redessins, jamais de recomposition.
 */
@Composable
fun LiquidBackground(smoothK: Float, geometry: DrawScope.() -> LiquidGeometry) {
    if (Build.VERSION.SDK_INT < 33 || !LiquidSupported) return
    LiquidCanvas(smoothK, geometry)
}

@RequiresApi(33)
@Composable
private fun LiquidCanvas(smoothK: Float, geometry: DrawScope.() -> LiquidGeometry) {
    val liquid = remember { LiquidShader() }
    Canvas(Modifier.fillMaxSize()) {
        with(liquid) { draw(geometry(), smoothK) }
    }
}
