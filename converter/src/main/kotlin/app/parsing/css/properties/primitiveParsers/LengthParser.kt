package app.parsing.css.properties.primitiveParsers

import app.irmodels.IRLength

/**
 * Parses CSS length values into IRLength instances with pixel normalization.
 *
 * Supports:
 * - Absolute units: px, pt, cm, mm, in, pc, Q → normalized to pixels
 * - Relative units: em, ex, ch, lh, ic, cap and rem, rex, rch, rlh, ric, rcap → pixels = null
 * - Viewport units: vw, vh, vmin, vmax, vi, vb → pixels = null
 * - Small viewport: svw, svh, svb, svi, svmin, svmax → pixels = null
 * - Large viewport: lvw, lvh, lvb, lvi, lvmin, lvmax → pixels = null
 * - Dynamic viewport: dvw, dvh, dvb, dvi, dvmin, dvmax → pixels = null
 * - Container query: cqw, cqh, cqi, cqb, cqmin, cqmax → pixels = null
 * - Percentage: % → pixels = null
 * - Special: fr (grid fractional unit) → pixels = null
 *
 * Examples:
 * - "10px" → IRLength(px=10.0, original=10.0, unit=PX)
 * - "12pt" → IRLength(px=16.0, original=12.0, unit=PT)
 * - "2em" → IRLength(px=null, original=2.0, unit=EM)
 * - "50%" → IRLength(px=null, original=50.0, unit=PERCENT)
 */
object LengthParser {

    // All supported CSS length units - order matters (longer units first to avoid partial matches)
    private val allUnits = listOf(
        // Multi-char units first (to avoid partial matching)
        "svmin", "svmax", "lvmin", "lvmax", "dvmin", "dvmax",
        "cqmin", "cqmax",
        "vmin", "vmax",
        "svw", "svh", "svb", "svi",
        "lvw", "lvh", "lvb", "lvi",
        "dvw", "dvh", "dvb", "dvi",
        "cqw", "cqh", "cqi", "cqb",
        "rcap", "rem", "rex", "rch", "ric", "rlh", "cap",
        "em", "ex", "ch", "lh", "ic",
        "vw", "vh", "vi", "vb",
        "px", "dp", "sp", "pt", "cm", "mm", "in", "pc", "fr",
        "Q", "%"
    ).joinToString("|")

    // CSS 2.2 §4.1.1 / css-syntax-3 §4.3.12: a <number-token> may carry an exponent
    // (`3e2px` is 300px), and it is consumed BEFORE the unit is attached. The exponent
    // needs at least one digit, so `1em` and `1ex` still read as units: after the `e`
    // comes a letter, the optional group matches nothing, and the unit list takes over.
    // Without it `width: 3e2px` fell through to an unmapped Generic property and the box
    // kept its automatic width (WPT CSS2/css-e-notation-test-2). Same rule as AngleParser.
    private val lengthRegex =
        """^([+-]?\d*\.?\d+(?:e[+-]?\d+)?)($allUnits)$""".toRegex(RegexOption.IGNORE_CASE)

    /**
     * Parse a CSS length value, normalizing absolute units to pixels.
     *
     * A math function that gives a length (`calc(1em + 2px)`, `min(2em, 40px)`) is a length too
     * (css-values-4 §10). It is not computed: the result carries the author's text
     * ([IRLength.expression]) and goes on the wire as `{"expr": …}` (schema/spec/02-values.md).
     *
     * @param value The length string (e.g., "10px", "50%", "1.5em", "0")
     * @param percentInMath true when the property takes a `<length-percentage>`: only then may a
     *   math function hold a `%`. (A plain `50%` is parsed either way; the caller looks at its unit.)
     * @return IRLength instance with normalized pixels (when applicable), or null if parsing fails
     */
    fun parse(value: String, percentInMath: Boolean = false): IRLength? {
        val trimmed = value.trim()

        // The type check refuses what is no length: calc(2), calc(90deg), calc(1em+2px) without blanks.
        if (trimmed.endsWith(")")) {
            val type = MathFunctionType.of(trimmed) ?: return null
            return if (type.isLength && (percentInMath || !type.percent)) IRLength.fromExpression(trimmed) else null
        }

        // Special case: CSS allows unitless zero
        if (trimmed == "0" || trimmed == "0.0") {
            return IRLength.fromPx(0.0)
        }

        // Match against length pattern
        val match = lengthRegex.find(trimmed) ?: return null

        val (numStr, unitStr) = match.destructured
        // An exponent can overflow a Double (`1e999px`). Infinity has no JSON spelling, so such
        // a value stays unparsed (the caller keeps the author's text) instead of breaking the wire.
        val numValue = numStr.toDoubleOrNull()?.takeIf { it.isFinite() } ?: return null

        // Map unit string to LengthUnit and use factory method for normalization
        val unit = when (unitStr.lowercase()) {
            // Absolute units
            "px" -> IRLength.LengthUnit.PX
            "dp" -> IRLength.LengthUnit.DP
            "sp" -> IRLength.LengthUnit.SP
            "pt" -> IRLength.LengthUnit.PT
            "cm" -> IRLength.LengthUnit.CM
            "mm" -> IRLength.LengthUnit.MM
            "in" -> IRLength.LengthUnit.IN
            "pc" -> IRLength.LengthUnit.PC
            "q" -> IRLength.LengthUnit.Q

            // Font-relative units
            "em" -> IRLength.LengthUnit.EM
            "rem" -> IRLength.LengthUnit.REM
            "ex" -> IRLength.LengthUnit.EX
            "ch" -> IRLength.LengthUnit.CH
            "lh" -> IRLength.LengthUnit.LH
            "rlh" -> IRLength.LengthUnit.RLH
            "ic" -> IRLength.LengthUnit.IC
            "cap" -> IRLength.LengthUnit.CAP
            // The same measures of the root's font (css-values-4 §6.1.2).
            "rcap" -> IRLength.LengthUnit.RCAP
            "rex" -> IRLength.LengthUnit.REX
            "rch" -> IRLength.LengthUnit.RCH
            "ric" -> IRLength.LengthUnit.RIC

            // Classic viewport units
            "vw" -> IRLength.LengthUnit.VW
            "vh" -> IRLength.LengthUnit.VH
            "vmin" -> IRLength.LengthUnit.VMIN
            "vmax" -> IRLength.LengthUnit.VMAX
            "vi" -> IRLength.LengthUnit.VI
            "vb" -> IRLength.LengthUnit.VB

            // Small viewport units
            "svw" -> IRLength.LengthUnit.SVW
            "svh" -> IRLength.LengthUnit.SVH
            "svb" -> IRLength.LengthUnit.SVB
            "svi" -> IRLength.LengthUnit.SVI
            "svmin" -> IRLength.LengthUnit.SVMIN
            "svmax" -> IRLength.LengthUnit.SVMAX

            // Large viewport units
            "lvw" -> IRLength.LengthUnit.LVW
            "lvh" -> IRLength.LengthUnit.LVH
            "lvb" -> IRLength.LengthUnit.LVB
            "lvi" -> IRLength.LengthUnit.LVI
            "lvmin" -> IRLength.LengthUnit.LVMIN
            "lvmax" -> IRLength.LengthUnit.LVMAX

            // Dynamic viewport units
            "dvw" -> IRLength.LengthUnit.DVW
            "dvh" -> IRLength.LengthUnit.DVH
            "dvb" -> IRLength.LengthUnit.DVB
            "dvi" -> IRLength.LengthUnit.DVI
            "dvmin" -> IRLength.LengthUnit.DVMIN
            "dvmax" -> IRLength.LengthUnit.DVMAX

            // Container query units
            "cqw" -> IRLength.LengthUnit.CQW
            "cqh" -> IRLength.LengthUnit.CQH
            "cqi" -> IRLength.LengthUnit.CQI
            "cqb" -> IRLength.LengthUnit.CQB
            "cqmin" -> IRLength.LengthUnit.CQMIN
            "cqmax" -> IRLength.LengthUnit.CQMAX

            // Other units
            "%" -> IRLength.LengthUnit.PERCENT
            "fr" -> IRLength.LengthUnit.FR

            else -> return null
        }

        // Use factory method which handles normalization automatically
        return IRLength.from(numValue, unit)
    }

    /**
     * The same without math functions. For the properties that carry a whole function in a form of
     * their own (`{"type":"raw","value":"calc(…)"}`, schema/spec/02-values.md) and keep that form.
     */
    internal fun parsePlain(value: String): IRLength? = parse(value)?.takeIf { it.expression == null }

    /** True for a unit of the length dimension; [unit] is lowercase. `%` and `fr` are none. */
    internal fun isLengthUnit(unit: String): Boolean =
        unit != "%" && unit != "fr" && lengthRegex.matches("1$unit")

    /**
     * Try to parse as length, returning a default if it fails.
     */
    fun parseOrDefault(value: String, default: IRLength): IRLength {
        return parse(value) ?: default
    }

    /** Does [value] begin with a math function, `var()`, `env()` or `attr()`? */
    fun isExpression(value: String): Boolean = ExpressionDetector.startsWithExpression(value)
}
