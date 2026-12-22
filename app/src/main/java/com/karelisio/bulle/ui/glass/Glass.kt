package com.karelisio.bulle.ui.glass

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.karelisio.bulle.island.ui.LiquidGeometry

/** Part de teinte d'une surface de verre : le reste laisse voir l'écran. */
private const val TINT = 0.5f

/** Géométrie d'une surface simple : rectangle arrondi qui remplit le dessin. */
fun DrawScope.glassRect(tint: Color, radius: Float): LiquidGeometry = LiquidGeometry(
    fill = tint, outline = Color.Transparent, outlineWidth = 0f, topCorner = radius,
    mainCenterX = size.width / 2, mainCenterY = size.height / 2, mainHalfW = size.width / 2, mainHalfH = size.height / 2,
    mainCorner = radius, secCenterX = 0f, secCenterY = 0f, secRadius = 0f, alpha = 1f,
)

/**
 * Fond de verre. [geometry] est lu au dessin (son alpha de remplissage est la part de teinte) ;
 * [glow] : lueur au toucher (0 – 1).
 */
fun Modifier.glass(state: GlassState, smoothK: Dp = 0.dp, glow: () -> Float = { 0f }, geometry: DrawScope.() -> LiquidGeometry): Modifier =
    this then GlassElement(state, smoothK, glow, geometry)

private data class GlassElement(
    val state: GlassState,
    val smoothK: Dp,
    val glow: () -> Float,
    val geometry: DrawScope.() -> LiquidGeometry,
) : ModifierNodeElement<GlassNode>() {
    override fun create() = GlassNode(state, smoothK, glow, geometry)
    override fun update(node: GlassNode) {
        node.state = state
        node.smoothK = smoothK
        node.glow = glow
        node.geometry = geometry
        node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "glass"
    }
}

private class GlassNode(
    var state: GlassState,
    var smoothK: Dp,
    var glow: () -> Float,
    var geometry: DrawScope.() -> LiquidGeometry,
) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {
    private var coordinates: LayoutCoordinates? = null

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        this.coordinates = coordinates
        invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        state.motion()
        val g = geometry()
        val painter = state.painter
        // Un canevas logiciel (vue dessinée dans un bitmap) refuse les shaders par une exception.
        if (Build.VERSION.SDK_INT >= 33 && painter != null && drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
            val origin = coordinates?.takeIf { it.isAttached }?.positionOnScreen() ?: Offset.Zero
            with(painter) { draw(state, origin, g, smoothK.toPx().coerceAtLeast(1f), glow()) }
        } else {
            simpleGlass(g, state.strength, glow())
        }
        drawContent()
    }
}

/** Android 12 et dessin logiciel : verre teinté translucide et liseré clair, sans déformation. */
private fun DrawScope.simpleGlass(g: LiquidGeometry, strength: Float, glow: Float) {
    val topLeft = Offset(g.mainCenterX - g.mainHalfW, g.mainCenterY - g.mainHalfH)
    val area = androidx.compose.ui.geometry.Size(g.mainHalfW * 2, g.mainHalfH * 2)
    val corner = CornerRadius(minOf(g.mainCorner, g.mainHalfW, g.mainHalfH))
    val a = (0.35f + 0.65f * g.fill.alpha) * g.alpha
    drawRoundRect(g.fill.copy(alpha = a), topLeft, area, corner)
    if (glow > 0f) drawRoundRect(Color.White.copy(alpha = 0.16f * glow * g.alpha), topLeft, area, corner)
    drawRoundRect(
        Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.7f * strength), Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.35f * strength)),
            start = topLeft, end = topLeft + Offset(area.width, area.height),
        ),
        topLeft, area, corner, style = Stroke(1.dp.toPx()), alpha = g.alpha,
    )
}

/** Verre à la forme de [shape] (rayon unique : celui du coin supérieur gauche). */
private fun Modifier.glass(state: GlassState, color: Color, shape: Shape, tint: Float = TINT): Modifier = glass(state) {
    val radius = when (val o = shape.createOutline(size, layoutDirection, this)) {
        is Outline.Rounded -> o.roundRect.topLeftCornerRadius.x
        else -> 0f
    }
    glassRect(color.copy(alpha = color.alpha * tint), radius)
}

/** Fond uni en Material, verre teinté en Liquid Glass. */
@Composable
fun Modifier.glassBackground(color: Color, shape: Shape = RectangleShape): Modifier {
    val glass = LocalGlass.current ?: return background(color, shape)
    // Verre posé sur du verre : simple voile, une seconde réfraction brouillerait la lecture.
    if (LocalInsideGlass.current) return background(color.copy(alpha = color.alpha * 0.35f), shape)
    return glass(glass, color, shape)
}

/** Carte Material 3 qui devient une plaque de verre dans le style Liquid Glass. */
@Composable
fun Card(
    modifier: Modifier = Modifier,
    shape: Shape = CardDefaults.shape,
    colors: CardColors = CardDefaults.cardColors(),
    border: BorderStroke? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    androidx.compose.material3.Card(modifier.cardGlass(colors, shape), shape, colors.forGlass(), border = border) { InsideGlass { content() } }
}

@Composable
fun Card(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = CardDefaults.shape,
    colors: CardColors = CardDefaults.cardColors(),
    border: BorderStroke? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    androidx.compose.material3.Card(onClick, modifier.cardGlass(colors, shape), enabled, shape, colors.forGlass(), border = border) { InsideGlass { content() } }
}

@Composable
private fun Modifier.cardGlass(colors: CardColors, shape: Shape): Modifier =
    if (LocalGlass.current == null) this else glassBackground(colors.containerColor, shape)

@Composable
private fun CardColors.forGlass(): CardColors =
    if (LocalGlass.current == null) this else copy(containerColor = Color.Transparent, disabledContainerColor = Color.Transparent)

/** Surface Material 3 qui devient une plaque de verre dans le style Liquid Glass. */
@Composable
fun Surface(
    modifier: Modifier = Modifier,
    shape: Shape = RectangleShape,
    color: Color = MaterialTheme.colorScheme.surface,
    tonalElevation: Dp = 0.dp,
    shadowElevation: Dp = 0.dp,
    content: @Composable () -> Unit,
) {
    val glass = LocalGlass.current != null
    androidx.compose.material3.Surface(
        modifier = if (glass) modifier.glassBackground(color, shape) else modifier,
        shape = shape,
        color = if (glass) Color.Transparent else color,
        contentColor = contentColorFor(color),
        tonalElevation = if (glass) 0.dp else tonalElevation,
        // Une ombre se verrait au travers du verre.
        shadowElevation = if (glass) 0.dp else shadowElevation,
    ) { InsideGlass(content) }
}

@Composable
private fun InsideGlass(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalInsideGlass provides (LocalGlass.current != null), content = content)
