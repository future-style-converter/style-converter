package app.parsing.css.properties.longhands.background

import app.irmodels.IRLength
import app.irmodels.properties.background.BackgroundImageProperty.ColorStop
import app.parsing.css.properties.primitiveParsers.LengthParser

/**
 * `radial-gradient(circle 45px at …)`: a circle of a stated radius (css-images-3 §3.2.1).
 *
 * The wire has a gradient's size as one of the four keywords only. But a radius says nothing else than where
 * 0% and 100% lie on the ray, and a stop may stand at a length: `red 50%` of 45px IS `red 22.5px`, whatever size the
 * runtime gives the circle. So the stops are written as lengths and every runtime draws the stated circle.
 * That holds for `2em` (50% of it is 1em) and for `calc(1em + 2px)` (50% of it is `calc(calc(1em + 2px) * 0.5)`)
 * as well: no font size is needed for a share of the radius.
 * An ellipse of two different radii has no such form and keeps its default size, with a line in the log.
 */
internal object RadialRadius {
    /** The radius that the size part of the prefix states (`circle 45px`, `45px`, `2em 2em`), or null. */
    fun of(tokens: List<String>): IRLength? {
        val sizes = tokens.filter { it != "circle" && it != "ellipse" }
        if (sizes.isEmpty() || sizes.size > 2) return null
        val lengths = sizes.map { token -> if (token.endsWith("%")) null else LengthParser.parse(token) }
        val radius = lengths[0]
        // The size of a calc() is unknown here; only a plain number can be seen to be nothing.
        val empty = radius != null && radius.expression == null && radius.originalValue <= 0
        if (radius == null || empty || lengths.last() != radius) {
            if (sizes.none { it.startsWith("closest-") || it.startsWith("farthest-") })
                println("[CSS Parser] radial-gradient size '${sizes.joinToString(" ")}' has no form on the wire; the default size is drawn")
            return null
        }
        return radius
    }

    /** [stops] with every percentage of [radius] as a length; the unplaced first and last stop stand at 0 and 100%. */
    fun asLengths(stops: List<ColorStop>, radius: IRLength): List<ColorStop> = stops.mapIndexed { i, stop ->
        val percent = percentOf(stop, i, stops.lastIndex) ?: return@mapIndexed stop
        stop.copy(position = null, positionLength = share(radius, percent))
    }

    /** Where [stop] stands in percent, or null when it stands at a length or is placed between its neighbours. */
    private fun percentOf(stop: ColorStop, i: Int, last: Int): Double? = stop.position?.value ?: when {
        stop.positionLength != null -> null
        i == 0 -> 0.0
        i == last -> 100.0
        else -> null
    }

    /** [percent] of [radius], in the unit of the radius. */
    private fun share(radius: IRLength, percent: Double): IRLength {
        radius.pixels?.let { return IRLength.fromPx(percent * it / 100) }
        val text = radius.expression ?: return IRLength.from(percent * radius.originalValue / 100, radius.originalUnit)
        return when (percent) {
            0.0 -> IRLength.fromPx(0.0)
            100.0 -> radius
            // The author's function stays as it was written, inside a product.
            else -> IRLength.fromExpression("calc($text * ${(percent / 100).toBigDecimal().stripTrailingZeros().toPlainString()})")
        }
    }

    /** The share of [radius] at which [place] stands, in percent; null when the two cannot be compared here. */
    fun percent(place: IRLength, radius: IRLength): Double? {
        val (a, b) = when {
            place.pixels != null && radius.pixels != null -> place.pixels to radius.pixels
            place.expression != null || radius.expression != null -> return factor(place, radius)
            place.originalUnit == radius.originalUnit -> place.originalValue to radius.originalValue
            else -> return if (place.originalValue == 0.0) 0.0 else null
        }
        return a * 100 / b
    }

    /** The same for the products [share] writes. */
    private fun factor(place: IRLength, radius: IRLength): Double? = when {
        place.pixels == 0.0 -> 0.0
        place == radius -> 100.0
        else -> place.expression?.removePrefix("calc(${radius.expression} * ")?.removeSuffix(")")?.toBigDecimalOrNull()
            ?.movePointRight(2)?.toDouble()
    }
}
