package com.styleconverter.runtime.borders.image

// Wave 60, round 9: `border-image-source: linear-gradient(…)`. The document holds the gradient as CSS text. It is read here
// into the runtime's own gradient (color/ColorConfig.kt) and painted by the same brush as a background, on a picture of
// the size of the border image area in css px: a gradient has no size of its own, so it takes that of the area
// (css-backgrounds-3 §5.1, css-images-3 §5.1) and `border-image-slice: 1` is one css px of it.
//
// LIMIT: a colour hint (a percentage alone between two colours) is left out, with a line in the log.
// Twin: StyleEngine/borders/image/BorderImageGradient.swift.

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.color.BackgroundImageConfig
import com.styleconverter.runtime.color.ColorApplier
import com.styleconverter.runtime.color.ColorStop
import com.styleconverter.runtime.color.GradientCoord
import com.styleconverter.runtime.core.variables.CssVariableResolver
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.ceil

internal object BorderImageGradient {

    /** The picture of [css] for an area of [size] css px, or null for a text that is no gradient or no area. */
    fun picture(css: String, size: Size): ImageBitmap? {
        val width = ceil(size.width).toInt()
        val height = ceil(size.height).toInt()
        if (width <= 0 || height <= 0) return null
        val brush = parse(css, size)?.let(ColorApplier::brushFor) ?: return null.also { PropertyTracker.markUnhandled("BorderImageSource:gradient") }
        val out = ImageBitmap(width, height)
        val area = Size(width.toFloat(), height.toFloat())
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(out), area) { drawRect(brush) }
        return out
    }

    /** css-images-3 §3: [css] as the runtime's own gradient for a box of [size]. */
    fun parse(css: String, size: Size): BackgroundImageConfig? {
        val text = css.trim()
        val open = text.indexOf('(')
        if (open < 0 || !text.endsWith(")")) return null
        val name = text.substring(0, open).lowercase()
        val parts = split(text.substring(open + 1, text.length - 1), ',')
        val first = parts.firstOrNull() ?: return null
        val head = first.lowercase()
        val repeating = name.startsWith("repeating-")
        fun stops(from: Int) = stops(parts.drop(from))
        return when (name.removePrefix("repeating-")) {
            "linear-gradient" -> {
                val angle = if (head.startsWith("to ")) corner(head.removePrefix("to "), size) else degrees(head)
                stops(if (angle == null) 0 else 1)?.let { BackgroundImageConfig.LinearGradient(angle ?: 180f, it, repeating) }
            }
            "radial-gradient" -> {
                val words = head.split(Regex("\\s+"))
                val shape = when { "circle" in words -> BackgroundImageConfig.RadialShape.CIRCLE; "ellipse" in words -> BackgroundImageConfig.RadialShape.ELLIPSE; else -> null }
                val extent = BackgroundImageConfig.RadialSize.entries.firstOrNull { it.name.lowercase().replace('_', '-') in words }
                val has = shape != null || extent != null || "at" in words
                val (x, y) = centre(words)
                stops(if (has) 1 else 0)?.let { BackgroundImageConfig.RadialGradient(x, y, it, repeating, shape, extent) }
            }
            "conic-gradient" -> {
                val words = head.split(Regex("\\s+"))
                val has = "from" in words || "at" in words
                val (x, y) = centre(words)
                val from = words.getOrNull(words.indexOf("from") + 1)?.takeIf { "from" in words }?.let(::degrees) ?: 0f
                stops(if (has) 1 else 0)?.let { BackgroundImageConfig.ConicGradient(x, y, from, it, repeating) }
            }
            else -> null
        }
    }

    /** `to top right`: the line stands so that the two other corners have the colour of the middle (css-images-3 §3.1). */
    private fun corner(words: String, size: Size): Float? {
        val said = words.trim().split(Regex("\\s+")).toSet()
        val lean = (atan2(size.height, size.width) * 180 / PI).toFloat()
        return when (said) {
            setOf("top") -> 0f
            setOf("right") -> 90f
            setOf("bottom") -> 180f
            setOf("left") -> 270f
            setOf("top", "right") -> lean
            setOf("bottom", "right") -> 180f - lean
            setOf("bottom", "left") -> 180f + lean
            setOf("top", "left") -> 360f - lean
            else -> null
        }
    }

    private fun degrees(word: String): Float? {
        fun of(unit: String) = word.takeIf { it.endsWith(unit) }?.removeSuffix(unit)?.toFloatOrNull()
        return of("grad")?.let { it * 0.9f } ?: of("rad")?.let { (it * 180 / PI).toFloat() } ?: of("turn")?.let { it * 360 } ?: of("deg")
    }

    /** `at 20% 30px`, `at left top`; the middle without it. */
    private fun centre(words: List<String>): Pair<GradientCoord, GradientCoord> {
        val said = if ("at" in words) words.drop(words.indexOf("at") + 1) else emptyList()
        fun coord(word: String): GradientCoord? = when {
            word == "left" || word == "top" -> GradientCoord.fraction(0f)
            word == "right" || word == "bottom" -> GradientCoord.fraction(1f)
            word.endsWith("%") -> word.dropLast(1).toFloatOrNull()?.let { GradientCoord.fraction(it / 100) }
            word.endsWith("px") -> word.dropLast(2).toFloatOrNull()?.let { GradientCoord(GradientCoord.Kind.PX, it) }
            else -> null
        }
        val turned = said.firstOrNull() in setOf("top", "bottom") || said.getOrNull(1) in setOf("left", "right")
        val (x, y) = if (turned) said.getOrNull(1) to said.getOrNull(0) else said.getOrNull(0) to said.getOrNull(1)
        return (x?.let(::coord) ?: GradientCoord.CENTER) to (y?.let(::coord) ?: GradientCoord.CENTER)
    }

    /** `red`, `#c00 10%`, `rgb(0 0 0) 10px 20px`: two places are two stops of one colour (css-images-4 §3.5). */
    private fun stops(parts: List<String>): List<ColorStop>? {
        class Stop(val color: androidx.compose.ui.graphics.Color, val share: Float?, val px: Float?)
        val read = parts.flatMap { part ->
            val words = split(part.trim(), ' ')
            val color = words.firstOrNull()?.let(CssVariableResolver::parseColorValue)
                ?: return@flatMap emptyList<Stop>().also { PropertyTracker.markUnhandled("BorderImageSource:gradient stop") }
            val places = words.drop(1)
            if (places.isEmpty()) listOf(Stop(color, null, null)) else places.map { place -> Stop(color,
                if (place.endsWith("%")) place.dropLast(1).toFloatOrNull()?.div(100) else degrees(place)?.div(360) ?: place.toFloatOrNull(),
                place.takeIf { it.endsWith("px") }?.dropLast(2)?.toFloatOrNull()) }
        }
        if (read.isEmpty()) return null
        return read.mapIndexed { i, s -> ColorStop(s.color, s.share ?: if (read.size == 1) 0f else i / (read.size - 1f), s.share, s.px) }
    }

    /** [text] at every [at] outside of parentheses. */
    private fun split(text: String, at: Char): List<String> {
        val out = mutableListOf(StringBuilder())
        var depth = 0
        for (c in text) {
            if (c == '(') depth++ else if (c == ')') depth--
            if (c == at && depth == 0) out += StringBuilder() else out.last().append(c)
        }
        return out.map { it.toString().trim() }.filter { it.isNotEmpty() }
    }
}
