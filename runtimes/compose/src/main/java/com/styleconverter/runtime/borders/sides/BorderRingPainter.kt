package com.styleconverter.runtime.borders.sides

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import com.styleconverter.runtime.borders.radius.BorderRadiusConfig
import com.styleconverter.runtime.borders.radius.EdgeBands
import com.styleconverter.runtime.borders.radius.RoundedBox
import com.styleconverter.runtime.borders.radius.commonPath

/** The ring as a draw node: before the content when [behindContent], else over it. */
internal fun Modifier.borderRing(
    sides: AllBordersConfig, radius: BorderRadiusConfig, outerIsClipped: Boolean, behindContent: Boolean,
): Modifier = drawWithContent {
    if (behindContent) drawBorderRing(sides, radius, outerIsClipped)
    drawContent()
    if (!behindContent) drawBorderRing(sides, radius, outerIsClipped)
}

/**
 * Paints the pieces of [BorderRingPlan]. [outerIsClipped]: the caller already cuts the element
 * at its rounded border edge, so the ring's own outer edge stays square there; smoothing the
 * same arc twice would leave a pale line on it.
 */
internal fun DrawScope.drawBorderRing(
    sides: AllBordersConfig, radius: BorderRadiusConfig, outerIsClipped: Boolean,
) {
    val rounded = radius.hasRadius
    fun px(side: BorderSideConfig) = if (side.hasBorder) side.width?.toPx() ?: 0f else 0f
    val widths = EdgeBands(px(sides.top), px(sides.end), px(sides.bottom), px(sides.start))
    val box = BorderRingPlan.fitted(size, widths)
    val outline = RoundedBox.borderBox(box, radius, this, layoutDirection)
    for (piece in BorderRingPlan.pieces(sides, rounded, density)) {
        if (!rounded && piece.side != null) {
            drawPath(polygon(BorderRingPlan.trapezoid(piece, box)), piece.color)
            continue
        }
        val edges = BorderRingPlan.edges(piece, outline, outerIsClipped)
        val ring = Path().apply {
            fillType = PathFillType.EvenOdd
            for (edge in edges) addPath(commonPath(edge))
        }
        if (piece.side == null) drawPath(ring, piece.color)
        else clipPath(polygon(BorderRingPlan.mitre(piece, widths, box))) { drawPath(ring, piece.color) }
    }
}

private fun polygon(points: List<Offset>): Path = Path().apply {
    moveTo(points[0].x, points[0].y)
    for (p in points.drop(1)) lineTo(p.x, p.y)
    close()
}
