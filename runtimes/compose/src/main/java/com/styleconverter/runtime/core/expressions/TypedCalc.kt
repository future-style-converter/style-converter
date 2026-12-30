package com.styleconverter.runtime.core.expressions

// ── Wave 61 — a math function with the types of css-values-4 §10.9 ───────
//
// [CalcExpressionEvaluator] takes a bare number for pixels, leaves out an argument of
// `min()` it cannot read and drops the point of `.5em`. This one refuses instead, as the
// twin does: a length and a number do not add, a unit without a basis gives no result.
// CalcExpressionEvaluator asks it first and keeps its own reading for the rest.
//
//     sum     := product (('+'|'-') product)*
//     product := unary (('*'|'/') unary)*
//     unary   := ['-'|'+'] term
//     term    := NUMBER unit? | 'env(' NAME (',' sum)? ')' | 'pi' | 'e' | 'infinity' | 'NaN' | '(' sum ')' | 'calc(' sum ')' | NAME '(' sum (',' sum)* ')'
//
// Twin: StyleEngine/core/variables/CalcEvaluator.swift and CalcFunctions.swift.

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.math.truncate

internal object TypedCalc {

    /** What a term needs to become pixels; null is not known, and a term with it has no result.
     *  @param perUnit asked about a unit that counts from the font (`ch`, `lh`, …). */
    data class Bases(
        val em: Double? = null, val rem: Double = 16.0, val percent: Double? = null, val container: Double? = null,
        val viewportWidth: Double? = null, val viewportHeight: Double? = null, val perUnit: ((String) -> Double?)? = null)

    /** Pixels of `calc(1em + 2px)`, `64px`, …; null for a number and for whatever is not known. */
    fun px(text: String, bases: Bases): Double? = result(text, bases)?.takeIf { it.kind == Kind.LENGTH }?.v

    /** What the result is: a length in pixels, an angle in degrees, a time in milliseconds, or a share in per cent
     *  that has no basis here. */
    enum class Kind { NUMBER, LENGTH, ANGLE, TIME, SHARE }
    class Value(val v: Double, val kind: Kind)

    /** The value of `calc(10deg + 20deg)`, `max(1, 2)`, `50%`, … with its type; null when it has none. */
    fun result(text: String, bases: Bases = Bases()): Value? {
        val scan = Scan(text, bases)
        return scan.sum()?.takeIf { scan.atEnd() }?.let { if (it.kind == Kind.LENGTH) Value(held(it.v), it.kind) else it.takeIf { it.v.isFinite() } }
    }

    /** A length without an end is the longest there is, and one that is no number is 0 (css-values-4 §10.9.1, §10.12). */
    fun held(px: Double): Double = if (px.isFinite()) px else if (px.isNaN()) 0.0 else if (px > 0) LONGEST else -LONGEST

    /** Compose packs both sides of a box in one number: 32766 pixels of the device fit for each, and a css pixel is up to 4 of them. */
    const val LONGEST = 8190.0

    private class Scan(private val text: String, private val bases: Bases) {
        private var at = 0

        fun atEnd(): Boolean { space(); return at == text.length }
        private fun space() { while (at < text.length && text[at].isWhitespace()) at++ }
        private fun take(c: Char): Boolean { space(); return (text.getOrNull(at) == c).also { if (it) at++ } }
        private fun word(word: String): Boolean { space(); return text.startsWith(word, at, ignoreCase = true).also { if (it) at += word.length } }

        fun sum(): Value? {
            var left = product() ?: return null
            while (true) {
                val minus = take('-')
                if (!minus && !take('+')) return left
                val right = product() ?: return null
                // A length and a number have no sum (§10.9).
                if (left.kind != right.kind) return null
                left = Value(if (minus) left.v - right.v else left.v + right.v, left.kind)
            }
        }

        private fun product(): Value? {
            var left = unary() ?: return null
            while (true) {
                val over = take('/')
                if (!over && !take('*')) return left
                val right = unary() ?: return null
                val byNumber = right.kind == Kind.NUMBER
                left = when {
                    over && (!byNumber || right.v == 0.0) || !byNumber && left.kind != Kind.NUMBER -> return null
                    over -> Value(left.v / right.v, left.kind)
                    else -> Value(left.v * right.v, if (byNumber) left.kind else right.kind)
                }
            }
        }

        private fun unary(): Value? {
            if (!take('-')) { take('+'); return term() }
            return term()?.let { Value(-it.v, it.kind) }
        }

        private fun term(): Value? {
            if (word("calc(") || word("(")) return sum()?.takeIf { take(')') }
            if (word("env(")) return environment()
            CalcFunctions.names.firstOrNull { word("$it(") }?.let { return function(it) }
            val from = at
            while (text.getOrNull(at)?.let { it.isDigit() || it == '.' } == true) at++
            if (at == from) return named()
            EXPONENT.matchAt(text, at)?.let { at = it.range.last + 1 }
            val v = text.substring(from, at).toDoubleOrNull() ?: return null
            val unit = at
            if (text.getOrNull(at) == '%') at++ else while (text.getOrNull(at)?.isLetter() == true) at++
            val name = text.substring(unit, at).lowercase()
            if (name.isEmpty()) return Value(v, Kind.NUMBER)
            ANGLES[name]?.let { return Value(v * it, Kind.ANGLE) }
            TIMES[name]?.let { return Value(v * it, Kind.TIME) }
            if (name == "%" && bases.percent == null) return Value(v, Kind.SHARE)
            return per(name)?.let { Value(v * it, Kind.LENGTH) }
        }

        /** `pi`, `e`, `infinity`, `NaN`: numbers (css-values-4 §10.7). */
        private fun named(): Value? {
            var end = at
            while (text.getOrNull(end)?.isLetter() == true) end++
            return NAMED[text.substring(at, end).lowercase()]?.let { at = end; Value(it, Kind.NUMBER) }
        }

        /**
         * `env(safe-area-inset-top, 4px)` (css-env-1 §3). A page is laid out inside the safe area of the screen, so what
         * the notch takes of the page is 0, as in a browser window. A name nobody knows is its fallback.
         */
        private fun environment(): Value? {
            space()
            val from = at
            while (text.getOrNull(at)?.let { it.isLetterOrDigit() || it == '-' } == true) at++
            val isInset = text.substring(from, at) in SAFE_AREA
            val fallback = if (take(',')) sum() else null
            return (if (isInset) Value(0.0, Kind.LENGTH) else fallback)?.takeIf { take(')') }
        }

        /** The arguments are all of one type. */
        private fun function(name: String): Value? {
            val strategy = if (name == "round") CalcFunctions.strategies.firstOrNull { word(it) } else null
            if (strategy != null && !take(',')) return null
            val all = mutableListOf<Value>()
            do all += sum() ?: return null while (take(','))
            val kind = all.first().kind
            if (!take(')') || all.any { it.kind != kind }) return null
            val numbers = all.map { it.v }
            // `round(1.4)` alone is to the next whole number; a length needs its step.
            val given = if (kind == Kind.NUMBER && name == "round" && numbers.size == 1) numbers + 1.0 else numbers
            // The sign of a length is a number (§10.6); that of a share is not known without its basis.
            if (name == "sign" && kind == Kind.SHARE) return null
            // An endless length may end in another function: `min(1e400px, 80px)`.
            return CalcFunctions.value(name, strategy, given)?.takeIf { it.isFinite() || kind == Kind.LENGTH }
                ?.let { Value(it, if (name == "sign") Kind.NUMBER else kind) }
        }

        /** The pixels of one unit: 96dpi (css-values-4 §6.2), then what the caller knows. */
        private fun per(written: String): Double? = when (val unit = pageUnit(written)) {
            "px", "dp" -> 1.0
            "pt" -> 4.0 / 3
            "pc" -> 16.0
            "in" -> 96.0
            "cm" -> 96 / 2.54
            "mm" -> 96 / 25.4
            "q" -> 96 / 25.4 / 4
            "em" -> bases.em
            "rem" -> bases.rem
            "%" -> bases.percent?.div(100)
            // Without a container these count from the page (css-contain-3 §5.1).
            "cqw", "cqi" -> bases.container?.div(100) ?: per("vw")
            "cqh", "cqb" -> per("vh")
            "cqmin" -> per("vmin")
            "cqmax" -> per("vmax")
            "vw" -> bases.viewportWidth?.div(100)
            "vh" -> bases.viewportHeight?.div(100)
            "vmin" -> bases.viewportWidth?.let { w -> bases.viewportHeight?.let { min(w, it) / 100 } }
            "vmax" -> bases.viewportWidth?.let { w -> bases.viewportHeight?.let { max(w, it) / 100 } }
            else -> bases.perUnit?.invoke(unit)
        }
    }

    /** `svw`, `dvh`, `vi` … on the four page units: one page size counts here (css-values-4 §6.1.2.2). */
    fun pageUnit(unit: String): String {
        val name = if (unit.length > 2 && unit[0] in "sld" && unit[1] == 'v') unit.drop(1) else unit
        return if (name == "vi") "vw" else if (name == "vb") "vh" else name
    }

    /** css-values-4 §7.1 and §7.2. */
    private val ANGLES = mapOf("deg" to 1.0, "grad" to 0.9, "rad" to 180 / Math.PI, "turn" to 360.0)
    private val TIMES = mapOf("s" to 1000.0, "ms" to 1.0)

    private val SAFE_AREA = listOf("top", "right", "bottom", "left").map { "safe-area-inset-$it" }.toSet()

    private val NAMED = mapOf("pi" to Math.PI, "e" to Math.E, "infinity" to Double.POSITIVE_INFINITY, "nan" to Double.NaN)

    private val EXPONENT = Regex("[eE][+-]?\\d+")
}

/** The math functions of css-values-4 §10.2 to §10.6. Refused: the trigonometric and exponential ones. */
internal object CalcFunctions {

    val names = listOf("min", "max", "clamp", "round", "mod", "rem", "abs", "sign", "hypot")
    val strategies = listOf("nearest", "up", "down", "to-zero")

    fun value(name: String, strategy: String?, a: List<Double>): Double? = when {
        name == "min" -> a.min()
        name == "max" -> a.max()
        name == "clamp" && a.size == 3 -> max(a[0], min(a[1], a[2]))
        name == "abs" && a.size == 1 -> abs(a[0])
        name == "sign" && a.size == 1 -> if (a[0] == 0.0) 0.0 else kotlin.math.sign(a[0])
        name == "hypot" -> sqrt(a.sumOf { it * it })
        // A step of zero has no result (§10.3.1).
        a.size != 2 || a[1] == 0.0 -> null
        name == "round" -> rounded(a[0] / a[1], strategy) * a[1]
        // The sign of the step, and the sign of the value.
        name == "mod" -> a[0] - a[1] * floor(a[0] / a[1])
        name == "rem" -> a[0] - a[1] * truncate(a[0] / a[1])
        else -> null
    }

    /** Halfway goes up (§10.3). */
    private fun rounded(steps: Double, strategy: String?): Double = when (strategy) {
        "up" -> ceil(steps)
        "down" -> floor(steps)
        "to-zero" -> truncate(steps)
        else -> floor(steps + 0.5)
    }
}
