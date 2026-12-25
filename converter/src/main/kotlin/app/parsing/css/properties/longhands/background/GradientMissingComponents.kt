package app.parsing.css.properties.longhands.background

import app.irmodels.IRColor.ColorRepresentation
import app.parsing.css.properties.primitiveParsers.ColorParser
import app.parsing.css.properties.primitiveParsers.PercentageParser
import app.parsing.css.properties.primitiveParsers.TokenizationUtils
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * `none` in a gradient stop (css-color-4 §13.2): the component is missing, and each side of the
 * stop takes it from the neighbour on that side. A middle stop whose neighbours disagree is
 * therefore two colours at one position. Two missing neighbours give 0.
 *
 * Resolved here, on the stop text, so the wire carries ordinary stops and no runtime has to know
 * the rule. Before wave 57 `none` was read as 0, or lost the whole colour inside `color()`:
 * WPT css-images gradient-none-interpolation had two blank bars and three of wrong hue.
 */
internal object GradientMissingComponents {

    /** One stop: its colour text, its position text (null = automatic), and its components in
     *  the blend space, null where missing. [borrows] = the author wrote a `none` that counts. */
    private class Stop(val color: String, val pos: String?, val parts: Array<Double?>?, val alpha: Double, val borrows: Boolean)

    /** What each component of a space measures; only the same kind may stay missing through a
     *  conversion (css-color-4 §13.2 "analogous components"). XYZ counts as red, green, blue. */
    private val KINDS = mapOf(
        "hsl" to listOf("hue", "colourfulness", "lightness"),
        "hwb" to listOf("hue", "white", "black"),
        "lab" to listOf("lightness", "a", "b"), "oklab" to listOf("lightness", "a", "b"),
        "lch" to listOf("lightness", "colourfulness", "hue"), "oklch" to listOf("lightness", "colourfulness", "hue"),
    )
    private val RGB_KINDS = listOf("red", "green", "blue")

    /**
     * The stop [segments] of one gradient with every borrowable `none` replaced, or the same
     * list when there is none. [interp] is the clause that applies (`in oklch longer hue`);
     * null means sRGB. A `none` with no counterpart in the blend space (`hsl(60deg none 50%)`
     * under `in srgb`) is left alone and keeps its value of 0.
     */
    fun resolve(segments: List<String>, interp: String?): List<String> {
        // Nearly every gradient ends here, with the author's text untouched.
        if (segments.none { "none" in it }) return segments
        val space = canonical(interp?.split(' ')?.getOrNull(1) ?: "srgb")
        val tokenized = segments.map { TokenizationUtils.tokenizeByWhitespace(it) }
        // A lone position is a blend hint, and a fourth token is not a stop. Neither is
        // modelled by parseColorStops, so leave such a gradient as it was.
        val odd = tokenized.indexOfFirst { it.size !in 1..3 || ColorParser.parse(it[0]) == null }
        if (odd >= 0) {
            // A loss only where a `none` would have borrowed; one that is 0 by the rule says nothing.
            segments.indices.firstOrNull { i -> tokenized[i].firstOrNull()?.let { stop(it, null, space).borrows } == true }
                ?.let { readAsZero(segments[it], "'${segments[odd]}' in the same gradient is not a colour stop") }
            return segments
        }
        val stops = tokenized.flatMap { tokens ->
            // `<colour> <p1> <p2>` is two stops of one colour (css-images-4 §3.5.3).
            val positions = if (tokens.size == 1) listOf(null) else tokens.drop(1)
            positions.map { stop(tokens[0], it, space) }
        }
        if (stops.none { it.borrows }) return segments
        // Only a split stop needs a position it did not have, so this is usually unused.
        val automatic by lazy { positions(stops) }
        return stops.flatMapIndexed { i, s ->
            val own = s.pos?.let { " $it" } ?: ""
            if (!s.borrows) return@flatMapIndexed listOf(s.color + own)
            // A side without components (currentcolor, or a space with no formula here) lends 0.
            listOfNotNull(stops.getOrNull(i - 1), stops.getOrNull(i + 1)).filter { it.parts == null }
                .forEach { readAsZero(s.color, "its neighbour '${it.color}' has no value in $space here") }
            // An end stop has one side only; a single stop has none and falls to 0.
            val before = stops.getOrNull(i - 1)?.let { filled(s, it) }
            val after = stops.getOrNull(i + 1)?.let { filled(s, it) }
            val left = before ?: after ?: s.parts!!.map { it ?: 0.0 }
            val right = after ?: left
            if (left == right) return@flatMapIndexed listOf(text(space, left, s.alpha) + own)
            // Two colours at one place need that place spelled out. With <length> positions
            // around it cannot be computed here, and the 0 reading stays.
            val at = s.pos ?: automatic?.get(i)?.let { "${plain(it)}%" }
            if (at == null) {
                readAsZero(s.color, "its place between <length> stops is unknown here")
                return@flatMapIndexed listOf(text(space, s.parts!!.map { it ?: 0.0 }, s.alpha))
            }
            listOf("${text(space, left, s.alpha)} $at", "${text(space, right, s.alpha)} $at")
        }
    }

    /** The one log line for a `none` that CSS would borrow and this converter cannot. */
    private fun readAsZero(stop: String, why: String) =
        println("[CSS Parser] gradient stop '$stop': 'none' read as 0, $why")

    /** [s] as seen from [neighbour]: missing components come from there, or are 0. */
    private fun filled(s: Stop, neighbour: Stop): List<Double> =
        s.parts!!.mapIndexed { i, own -> own ?: neighbour.parts?.get(i) ?: 0.0 }

    /** `xyz` is another name for `xyz-d65` (css-color-4 §10.9). */
    private fun canonical(space: String) = if (space == "xyz") "xyz-d65" else space

    /** Read one colour in the blend [space]. */
    private fun stop(color: String, pos: String?, space: String): Stop {
        val parsed = ColorParser.parse(color)
        val (own, values) = when (val r = parsed?.representation) {
            is ColorRepresentation.RGB -> "srgb" to listOf(r.r / 255.0, r.g / 255.0, r.b / 255.0)
            is ColorRepresentation.HSL -> "hsl" to listOf(r.h, r.s, r.l)
            is ColorRepresentation.HWB -> "hwb" to listOf(r.h, r.w, r.b)
            is ColorRepresentation.Lab -> "lab" to listOf(r.l, r.a, r.b)
            is ColorRepresentation.LCH -> "lch" to listOf(r.l, r.c, r.h)
            is ColorRepresentation.OKLab -> "oklab" to listOf(r.l, r.a, r.b)
            is ColorRepresentation.OKLCH -> "oklch" to listOf(r.l, r.c, r.h)
            is ColorRepresentation.ColorFunction -> canonical(r.colorSpace) to r.values
            // Names and hex are sRGB; currentcolor, color-mix() and friends have no value here.
            else -> "srgb" to parsed?.srgb?.let { listOf(it.r, it.g, it.b) }
        }
        if (parsed == null || values == null) return Stop(color, pos, null, 1.0, false)
        // The parser reads `none` as 0, so which ones were missing comes from the text.
        val words = color.substringAfter('(', "").substringBefore('/').removeSuffix(")")
            .split(' ', ',').filter { it.isNotBlank() }
        // Skip the space name in `color(srgb …)`; everywhere else the components come first.
        val first = if (parsed.representation is ColorRepresentation.ColorFunction) 1 else 0
        val missing = (0..2).filter { words.getOrNull(first + it) == "none" }
        val alpha = parsed.srgb?.a ?: 1.0
        if (own == space) {
            val parts = Array<Double?>(3) { if (it in missing) null else values[it] }
            return Stop(color, pos, parts, alpha, missing.isNotEmpty())
        }
        // Another syntax: convert (from the clipped sRGB value, the only one common to all),
        // then mark the counterparts of the missing components as missing again.
        val kinds = KINDS[space] ?: RGB_KINDS
        val gone = missing.map { kinds.indexOf((KINDS[own] ?: RGB_KINDS)[it]) }.filter { it >= 0 }
        val parts = parsed.srgb?.let { SrgbToGradientSpace.convert(it, space) }
        if (parts == null) {
            // Its other components are unknown in [space], so its own `none` cannot be borrowed.
            if (gone.isNotEmpty()) readAsZero(color, "the colour has no value in $space here")
            return Stop(color, pos, null, alpha, false)
        }
        gone.forEach { parts[it] = null }
        return Stop(color, pos, parts, alpha, gone.isNotEmpty())
    }

    /** css-images-4 §3.5.3 fixup in percent: ends at 0 and 100, never backwards, runs without a
     *  position spread evenly. Null when a position is not a percentage. */
    private fun positions(stops: List<Stop>): List<Double>? {
        val at = stops.map { s ->
            when (s.pos) {
                null -> null
                "0" -> 0.0
                else -> PercentageParser.parse(s.pos)?.value ?: return null
            }
        }.toMutableList()
        at[0] = at[0] ?: 0.0
        at[at.lastIndex] = at[at.lastIndex] ?: 100.0
        // A position behind an earlier one moves up to it.
        var furthest = at[0]!!
        for (i in at.indices) at[i]?.let { furthest = maxOf(furthest, it); at[i] = furthest }
        for (i in 1 until at.size) {
            if (at[i] != null) continue
            // Everything before i is set by now; the last stop always is.
            val next = (i until at.size).first { at[it] != null }
            val from = at[i - 1]!!
            at[i] = from + (at[next]!! - from) / (next - i + 1)
        }
        return at.map { it!! }
    }

    /** A colour in [space] as CSS text ColorParser reads back. */
    private fun text(space: String, v: List<Double>, alpha: Double): String {
        // hsl and hwb want percent signs on the last two components.
        val sign = if (space == "hsl" || space == "hwb") "%" else ""
        val body = "${plain(v[0])} ${plain(v[1])}$sign ${plain(v[2])}$sign"
        val tail = if (alpha == 1.0) "" else " / ${plain(alpha)}"
        // The spaces with a function of their own; every other one goes through color().
        return if (space in KINDS) "$space($body$tail)" else "color($space $body$tail)"
    }

    /** A number without an exponent, which the colour grammar here does not accept. */
    private fun plain(v: Double): String =
        BigDecimal(v).setScale(10, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
}
