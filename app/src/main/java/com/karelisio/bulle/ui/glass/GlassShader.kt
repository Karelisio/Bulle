package com.karelisio.bulle.ui.glass

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.karelisio.bulle.island.ui.CornerSmoothing
import com.karelisio.bulle.island.ui.LiquidGeometry
import com.karelisio.bulle.island.ui.SDF_AGSL

/** Le shader est compilé une fois : en cas d'échec sur un appareil, repli sur un verre simple. */
val GlassSupported: Boolean by lazy {
    Build.VERSION.SDK_INT >= 33 && runCatching { RuntimeShader(GLASS_AGSL) }.isSuccess
}

/**
 * Verre liquide : le bord bombé dévie l'image de l'écran (avec une légère irisation), prend les
 * couleurs voisines et accroche un reflet qui suit [light]. Sans capture (reveal = 0), il reste
 * un verre teinté translucide avec ses reflets.
 */
internal const val GLASS_AGSL = """
uniform shader backdrop;
uniform float2 backdropScale;
uniform float2 origin;
uniform float reveal;
uniform float2 light;
uniform float strength;
uniform float rim;
uniform float line;
uniform float glow;
uniform float4 tint;
uniform float2 mainCenter;
uniform float2 mainHalf;
uniform float mainCorner;
uniform float topCorner;
uniform float cornerExp;
uniform float2 secCenter;
uniform float secRadius;
uniform float smoothK;
uniform float alpha;
""" + SDF_AGSL + """
float field(float2 p) {
    float d = sdRoundRect(p - mainCenter, mainHalf, topCorner, mainCorner, cornerExp);
    if (secRadius > 0.5) d = smin(d, length(p - secCenter) - secRadius, smoothK);
    return d;
}

float3 screen(float2 p) { return float3(backdrop.eval((origin + p) * backdropScale).rgb); }

float luma(float3 c) { return dot(c, float3(0.299, 0.587, 0.114)); }

half4 main(float2 p) {
    float d = field(p);
    float cover = (1.0 - smoothstep(-0.8, 0.8, d)) * alpha;
    if (cover <= 0.0) return half4(0.0);

    // Bord bombé : pente nulle au plat, forte au contact du bord.
    float2 n = float2(0.0);
    float bend = 0.0;
    if (d > -rim) {
        n = float2(field(p + float2(1.0, 0.0)) - field(p - float2(1.0, 0.0)),
                   field(p + float2(0.0, 1.0)) - field(p - float2(0.0, 1.0)));
        n /= max(length(n), 0.001);
        float t = 1.0 - clamp(-d / rim, 0.0, 1.0);
        bend = 1.0 - sqrt(max(1.0 - t * t, 0.0));
    }

    float3 color = tint.rgb;
    float a = mix(0.35, 1.0, tint.a);
    float3 around = float3(1.0);
    if (reveal > 0.0) {
        float2 shift = -n * bend * rim * 1.8;
        float2 iris = n * bend * rim * 0.22;
        float3 b = float3(screen(p + shift - iris).r, screen(p + shift).g, screen(p + shift + iris).b);
        b = clamp(mix(float3(luma(b)), b, 1.35), 0.0, 1.0);
        // Rapproché du ton de la teinte : le texte reste lisible quel que soit l'écran derrière.
        b = mix(b, float3(step(0.5, luma(tint.rgb))), 0.35);
        color = mix(tint.rgb, mix(b, tint.rgb, tint.a), reveal);
        a = mix(a, 1.0, reveal);
        // Lumière de l'écran renvoyée par le bord : couleurs prises juste à l'extérieur.
        float3 near = screen(p + n * rim * 2.5);
        around = mix(around, clamp(near * 1.3 + 0.15, 0.0, 1.0), 0.65 * reveal);
    }

    float facing = dot(n, light);
    float spec = pow(max(facing, 0.0), 2.0) + 0.55 * pow(max(-facing, 0.0), 3.0) + 0.12;
    float edge = smoothstep(-line * 2.0, -line * 0.4, d);
    float shine = strength * (edge * spec + bend * 0.35 * (0.4 + max(facing, 0.0)));
    // Lueur au toucher, depuis le centre.
    float2 g = (p - mainCenter) / max(mainHalf, float2(1.0));
    shine += glow * 0.28 * exp(-dot(g, g) * 1.4);

    float3 add = around * shine;
    float outA = clamp(a + max(add.r, max(add.g, add.b)), 0.0, 1.0);
    float3 rgb = min(color * a + add, float3(outA));
    return half4(float4(rgb, outA) * cover);
}
"""

/** Shader partagé par toutes les surfaces d'un même [GlassState] (uniformes copiés à chaque dessin). */
@RequiresApi(33)
internal class GlassPainter {
    private val shader = RuntimeShader(GLASS_AGSL)
    private val brush = ShaderBrush(shader)

    fun DrawScope.draw(state: GlassState, origin: Offset, g: LiquidGeometry, smoothK: Float, glow: Float) {
        if (g.alpha <= 0f || g.mainHalfW <= 0f || g.mainHalfH <= 0f) return
        val backdrop = state.backdrop
        val half = minOf(g.mainHalfW, g.mainHalfH)
        shader.setInputShader("backdrop", backdrop?.shader ?: EmptyShader)
        shader.setFloatUniform("backdropScale", backdrop?.scaleX ?: 1f, backdrop?.scaleY ?: 1f)
        shader.setFloatUniform("origin", origin.x, origin.y)
        shader.setFloatUniform("reveal", if (backdrop == null) 0f else state.reveal)
        shader.setFloatUniform("light", state.light.x, state.light.y)
        shader.setFloatUniform("strength", state.strength)
        shader.setFloatUniform("rim", minOf(16.dp.toPx(), half * 0.9f).coerceAtLeast(1f))
        shader.setFloatUniform("line", 1.dp.toPx())
        shader.setFloatUniform("glow", glow)
        shader.setFloatUniform("tint", g.fill.red, g.fill.green, g.fill.blue, g.fill.alpha)
        shader.setFloatUniform("mainCenter", g.mainCenterX, g.mainCenterY)
        shader.setFloatUniform("mainHalf", g.mainHalfW, g.mainHalfH)
        shader.setFloatUniform("mainCorner", CornerSmoothing.extent(g.mainCorner, g.smoothing, half))
        shader.setFloatUniform("topCorner", CornerSmoothing.extent(g.topCorner, g.smoothing, half))
        shader.setFloatUniform("cornerExp", if (g.smoothing <= CornerSmoothing.Epsilon) 2f else CornerSmoothing.exponent(g.smoothing))
        shader.setFloatUniform("secCenter", g.secCenterX, g.secCenterY)
        shader.setFloatUniform("secRadius", g.secRadius)
        shader.setFloatUniform("smoothK", smoothK)
        shader.setFloatUniform("alpha", g.alpha)
        val b = g.bounds(smoothK * 0.25f + 2f, size)
        if (!b.isEmpty) drawRect(brush, topLeft = b.topLeft, size = Size(b.width, b.height))
    }

    private companion object {
        /** Entrée obligatoire du shader quand il n'y a pas de capture. */
        val EmptyShader = android.graphics.LinearGradient(0f, 0f, 1f, 0f, 0, 0, android.graphics.Shader.TileMode.CLAMP)
    }
}
