// DecorationOpPaint.kt — draws one DecorationOps.Op on a Compose canvas; both label painters (whole paragraph and
// ranges) end here (wave 58, lane L12). TWIN: DecorationOpPaint.swift.
package com.styleconverter.runtime.typography

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.TextLayoutResult

object DecorationOpPaint {

    /** One [band] in its [style], with the gaps around descenders kept in [gaps]; null: it runs through. */
    fun DrawScope.drawBand(
        layout: TextLayoutResult, band: DecorationColorOps.ColoredBand, style: DecorationOps.LineStyle, color: Color, gaps: DecorationInkGaps.Cache?,
    ) {
        val ops = DecorationOps.styleOps(band.left, band.top, band.width, band.thickness, style, band.kind)
        val free = gaps?.gaps(layout, band, style) { DecorationInkGaps.gaps(layout, band, style) }.orEmpty()
        with(DecorationInkGaps) { cutOut(free, band) { ops.forEach { drawDecorationOp(it, color) } } }
    }

    private fun DrawScope.drawDecorationOp(op: DecorationOps.Op, color: Color) = when (op) {
        is DecorationOps.Op.Band -> drawRect(color, Offset(op.left, op.top), Size(op.width, op.height))
        is DecorationOps.Op.Dot -> drawCircle(color, op.radius, Offset(op.centerX, op.centerY))
        is DecorationOps.Op.Wave -> drawWave(op, color)
    }

    /** The wave starts at the line's left end, downwards. Its last period is cut at the right end, so it is clipped
     *  there and not shortened. */
    private fun DrawScope.drawWave(op: DecorationOps.Op.Wave, color: Color) {
        val path = Path()
        // One period before the start, so that the cut there is as clean as at the end.
        var x = op.left - op.period
        path.moveTo(x, op.centerY)
        while (x < op.right) {
            val middle = x + op.period / 2f
            path.cubicTo(middle, op.centerY + op.reach, middle, op.centerY - op.reach, x + op.period, op.centerY)
            x += op.period
        }
        val tall = op.reach + op.thickness
        clipRect(op.left, op.centerY - tall, op.right, op.centerY + tall) { drawPath(path, color, style = Stroke(op.thickness)) }
    }
}
