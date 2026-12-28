package com.styleconverter.runtime.borders

// Wave 60, round 3. A fieldset with round corners: FieldsetFrame draws straight bands, so a
// page's `border: 1px solid; border-radius: 8px` was drawn as a plain block with its legend
// below the line. One line of one colour and one radius is drawn here as a whole, with the
// gap at the legend left out (HTML §15.3.13). Other round frames stay refused and logged.
// Twin: StyleEngine/borders/FieldsetRound.swift.

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import com.styleconverter.runtime.borders.sides.BlinkDashRhythm
import com.styleconverter.runtime.core.ir.IRProperty

internal data class FieldsetRound(val radius: Double, val line: Double, val dashed: Boolean = false) {

    /** The ground, and the line without the stretch [gap] gives (from, to; device px). */
    fun draw(fill: Color, ink: Color, gap: () -> Pair<Int, Int>): Modifier = Modifier.drawBehind {
        val r = (radius * density).toFloat()
        val w = (line * density).toFloat()
        drawRoundRect(fill, cornerRadius = CornerRadius(r))
        val (from, to) = gap()
        clipRect(from.toFloat(), 0f, to.toFloat(), w, ClipOp.Difference) {
            val middle = CornerRadius((r - w / 2).coerceAtLeast(0f))
            val box = Size(size.width - w, size.height - w)
            // The dashes of any other round box (RoundedDashedBorder).
            val dash = if (!dashed) null else PathMeasure().apply { setPath(Path().apply { addRoundRect(RoundRect(Rect(Offset(w / 2, w / 2), box), middle)) }, false) }
                .let { PathEffect.dashPathEffect(BlinkDashRhythm.closed(it.length, w, 1 / density)) }
            drawRoundRect(ink, Offset(w / 2, w / 2), box, middle, Stroke(w, pathEffect = dash))
        }
    }

    companion object {
        private val CORNERS = listOf("TopLeft", "TopRight", "BottomRight", "BottomLeft")

        fun of(props: List<IRProperty>): FieldsetRound? {
            val radii = CORNERS.map { FieldsetValues.px(props, "Border${it}Radius") ?: 0.0 }
            val lines = FieldsetValues.SIDES.map { FieldsetValues.border(props, it) }
            val colours = FieldsetValues.SIDES.map { side -> props.lastOrNull { it.type == "Border${side}Color" }?.data }
            val style = FieldsetValues.SIDES.map { FieldsetValues.keyword(props, "Border${it}Style") }.distinct().singleOrNull()
            val other = props.any { it.type.endsWith("Radius") && FieldsetValues.px(props, it.type) == null }
            if (other || style != "SOLID" && style != "DASHED" || radii.distinct().size > 1 || lines.distinct().size > 1 || colours.distinct().size > 1) return null
            return if (radii[0] > 0.0 && lines[0] > 0.0) FieldsetRound(radii[0], lines[0], dashed = style == "DASHED") else null
        }
    }
}
