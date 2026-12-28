package app.parsing.css.properties.longhands.background

import app.irmodels.properties.background.BackgroundImageProperty.ColorStop
import app.parsing.css.properties.primitiveParsers.LengthParser

/**
 * `radial-gradient(circle 45px at …)`: a circle of a stated radius (css-images-3 §3.2.1).
 *
 * The wire has a gradient's size as one of the four keywords only. But a radius in px says nothing else than where
 * 0% and 100% lie on the ray, and a stop may stand at a length: `red 50%` of 45px IS `red 22.5px`, whatever size the
 * runtime gives the circle. So the stops are written in px and every runtime draws the stated circle.
 * An ellipse of two different radii has no such form and keeps its default size, with a line in the log.
 */
internal object RadialRadius {
    /** The radius in px that the size part of the prefix states (`circle 45px`, `45px`, `45px 45px`), or null. */
    fun of(tokens: List<String>): Double? {
        val sizes = tokens.filter { it != "circle" && it != "ellipse" }
        if (sizes.isEmpty() || sizes.size > 2) return null
        val px = sizes.map { token -> if (token.endsWith("%")) null else LengthParser.parse(token)?.pixels }
        val radius = px[0]
        if (radius == null || radius <= 0 || px.last() != radius) {
            if (sizes.none { it.startsWith("closest-") || it.startsWith("farthest-") })
                println("[CSS Parser] radial-gradient size '${sizes.joinToString(" ")}' has no form on the wire; the default size is drawn")
            return null
        }
        return radius
    }

    /** [stops] with every percentage of [radius] as a length; the unplaced first and last stop stand at 0 and 100%. */
    fun inPx(stops: List<ColorStop>, radius: Double): List<ColorStop> = stops.mapIndexed { i, stop ->
        val percent = stop.position?.value ?: when {
            stop.positionLength != null -> return@mapIndexed stop
            i == 0 -> 0.0
            i == stops.lastIndex -> 100.0
            else -> return@mapIndexed stop
        }
        stop.copy(position = null, positionLength = LengthParser.parse("${percent * radius / 100}px"))
    }
}
