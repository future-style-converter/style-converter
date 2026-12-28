// GlyphInk.kt — `-webkit-text-stroke` and `-webkit-text-fill-color`: letters with an outline (wave 58, lane L12).
//
// TWIN of runtimes/swiftui/…/typography/other/GlyphInk.swift.
package com.styleconverter.runtime.typography

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.variables.CssVariableResolver
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * The Compatibility Standard's three properties (compat §3.8 – 3.11). The converter has no typed value for them, so they
 * arrive as Generic{propertyName, rawValue}. [fill] and [stroke] are null for `currentColor`, the initial value.
 *
 * Only the element's own declarations are read: the properties inherit in CSS, untyped ones do not on the wire.
 */
data class GlyphInk(val fill: Color?, val strokePx: Float, val stroke: Color?) {

    /** What `currentColor` means for the decoration lines of this text: Chrome takes the outline's colour while there is
     *  one to see, else the fill's (css-text-decor/text-decoration-color, last row). */
    fun lineColor(textColor: Color): Color {
        val outline = stroke ?: textColor
        return if (strokePx > 0f && outline.alpha > 0f) outline else fill ?: textColor
    }

    /** Paints the outline over the letters, half inside and half outside of their edge. */
    fun outline(textColor: Color, layout: () -> TextLayoutResult?): Modifier =
        if (strokePx <= 0f) Modifier else Modifier.drawWithContent {
            drawContent()
            layout()?.let { drawText(it, color = stroke ?: textColor, drawStyle = Stroke(strokePx * density)) }
        }

    companion object {
        /** null when the element declares none of the three. */
        fun of(properties: List<IRProperty>, fontSizePx: Float): GlyphInk? {
            fun raw(name: String) = properties.lastOrNull { text(it, "propertyName") == name }?.let { text(it, "rawValue") }
            // `-webkit-text-stroke` itself: the two parts in either order.
            val both = raw("-webkit-text-stroke")?.split(Regex("\\s+(?![^(]*\\))")).orEmpty()
            val width = raw("-webkit-text-stroke-width") ?: both.firstOrNull { width(it, fontSizePx) != null }
            val stroke = raw("-webkit-text-stroke-color") ?: both.firstOrNull { width(it, fontSizePx) == null }
            val fill = raw("-webkit-text-fill-color")
            if (width == null && stroke == null && fill == null) return null
            return GlyphInk(color(fill), width?.let { width(it, fontSizePx) } ?: 0f, color(stroke))
        }

        private fun text(property: IRProperty, key: String): String? =
            if (property.type != "Generic") null
            else ((property.data as? JsonObject)?.get(key) as? JsonPrimitive)?.contentOrNull?.trim()?.lowercase()

        /** A `<line-width>`. The keywords are no border widths here: 1, 3 and 5 forty-eighths of the font size (Chrome
         *  155's computed values, 0.333px for `thin` at 16 px). */
        private fun width(token: String, fontSizePx: Float): Float? = when (token) {
            "thin" -> fontSizePx / 48f
            "medium" -> fontSizePx * 3f / 48f
            "thick" -> fontSizePx * 5f / 48f
            "0" -> 0f
            else -> token.removeSuffix("px").takeIf { it != token }?.toFloatOrNull()
                ?: token.removeSuffix("em").takeIf { it != token }?.toFloatOrNull()?.times(fontSizePx)
        }

        /** null for `currentColor` and for what cannot be read. The link colours are the browser's (css-color-4 §6.2). */
        private fun color(token: String?): Color? = when (token) {
            null, "currentcolor" -> null
            "linktext" -> Color(0xFF0000EE)
            "visitedtext" -> Color(0xFF551A8B)
            else -> CssVariableResolver.parseColorValue(token)
        }
    }
}
