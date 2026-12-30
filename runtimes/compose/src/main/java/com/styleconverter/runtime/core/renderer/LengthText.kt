package com.styleconverter.runtime.core.renderer

// ── Wave 61 — lengths inside CSS text ────────────────────────────────────
//
// The converter hands some values on as they were written: `calc(100% - 3em)`,
// `inset(0.5em)`, `[top] 2em [mid]`. Every em and rem becomes px, and a math function
// that needs nothing else becomes its result (css-values-4 §6.1.1, §10). `%`, `var()`
// and what is not known yet stay, so the text still says what the layout has to find out.
//
// The scan follows css-syntax-3 §4.3: names, hashes, quoted text and url() are copied,
// so `foo-2em`, `#1e3em` and `"1em"` are safe.
//
// Twin: Renderer/LengthText.swift and LengthScan.swift on SwiftUI.

import com.styleconverter.runtime.core.expressions.TypedCalc
import com.styleconverter.runtime.spacing.ChUnitMetrics
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.math.BigDecimal
import java.math.RoundingMode

internal object LengthText {

    /** The functions [TypedCalc] works out (css-values-4 §10, css-env-1 §3). */
    val MATH = listOf("env", "calc", "min", "max", "clamp", "round", "mod", "rem", "abs", "sign", "hypot")

    /** What the units count from; null is not known.
     *  @param container the width behind `cqw` and `cqi` (css-contain-3).
     *  @param font what `ch`, `ex`, `lh` and the like count from.
     *  @param page width and height of the page, for `vw` and the like. Not known on the composed tree.
     *  @param variables the custom properties in reach. */
    data class Bases(val em: Double?, val container: Double? = null, val font: FontUnits? = null,
        val page: Pair<Double, Double>? = null, val variables: Map<String, String> = emptyMap(),
        /** What a percentage counts from, for the few properties where that is the font (ComputedLengths.OF_FONT). */
        val share: Double? = null,
        /** A box of `20ch` holds twenty digits ([held]); a line of `5ch` holds none and is as high as it is written. */
        val holds: Boolean = true) {
        /** [v] of [unit] in pixels; `1e400em` is the longest length (TypedCalc.held). */
        fun pixels(v: Double, unit: String): Double? {
            val px = TypedCalc.held(v * (pixelsPer(unit) ?: return null))
            return if (holds && unit.lowercase() == "ch") held(px) else px
        }

        private fun pixelsPer(written: String): Double? = when (val unit = TypedCalc.pageUnit(written.lowercase())) {
            "em" -> em
            "rem" -> ComputedLengths.ROOT_PX
            "cqw", "cqi" -> container?.div(100)
            "percent" -> share?.div(100)
            "vw" -> page?.first?.div(100)
            "vh" -> page?.second?.div(100)
            "vmin" -> page?.let { minOf(it.first, it.second) / 100 }
            "vmax" -> page?.let { maxOf(it.first, it.second) / 100 }
            else -> fontUnit(unit)
        }

        fun fontUnit(unit: String): Double? = FontUnits.rootPixels(unit) ?: font?.pixelsPer(unit)
    }

    /** [text] with its lengths in px wherever they are known; the same object when nothing changes. */
    fun inPixels(text: String, bases: Bases): String {
        // Most strings are keywords.
        if (text.none { it == '(' || it in '0'..'9' } || text.startsWith("data:") || text.startsWith("http")) return text
        return LengthScan(text, bases).run().let { if (it == text) text else it }
    }

    /** Pixels, when the whole of [text] is one math function that is known here. */
    fun pixels(text: String, bases: Bases): Double? {
        val whole = text.trim()
        return if (whole.endsWith(')') && LengthScan.isOneFunction(whole)) evaluated(whole, bases) else null
    }

    /** Pixels, when [text] is one length: `1em`, `10px`, `0`, or a math function. */
    fun length(text: String, bases: Bases): Double? {
        val whole = text.trim()
        if ('(' in whole) return pixels(whole, bases)
        if (whole.isEmpty() || whole[0] !in "+-.0123456789") return null
        val number = WrittenTokens.number(whole) ?: return evaluated(whole, bases)
        return if (number == 0.0) 0.0 else null
    }

    fun isOneFunction(text: String): Boolean = LengthScan.isOneFunction(text)

    /** A font size written as text: em and per cent count from the parent (css-fonts-4 §2.5). */
    fun fontSize(text: String, inherited: Double?, around: Bases = Bases(null)): Double? = when (val word = text.trim().lowercase()) {
        "larger" -> inherited?.times(1.2)
        "smaller" -> inherited?.div(1.2)
        in SIZE_WORDS -> SIZE_WORDS[word]
        // Zero needs no unit.
        "0" -> 0.0
        // No size is below 0 (css-fonts-4 §2.5): the result of a calculation is brought back to it.
        else -> evaluated(word, around.copy(em = inherited), inherited)?.coerceAtLeast(0.0)
    }

    /** The sizes that have a name, for a `medium` of 16px (css-fonts-4 §2.5.1; the numbers are Chrome's). */
    private val SIZE_WORDS = mapOf("xx-small" to 9.0, "x-small" to 10.0, "small" to 13.0, "medium" to 16.0,
        "large" to 18.0, "x-large" to 24.0, "xx-large" to 32.0, "xxx-large" to 48.0)

    /** `font-size: 3ch`, `2lh`, `1cqw`: what no reader of a font size knows. em, rem and % they do. */
    fun fontUnitSize(size: JsonElement?, around: Bases): Double? {
        val written = ((size as? JsonObject)?.get("original") as? JsonObject)?.get("original") as? JsonObject ?: return null
        val unit = LengthWire.text(written, "u")?.takeIf { it.uppercase() != "EM" && it.uppercase() != "REM" } ?: return null
        return LengthWire.number(written, "v")?.let { around.pixels(it, unit) }?.coerceAtLeast(0.0)
    }

    fun evaluated(text: String, bases: Bases, percent: Double? = null): Double? =
        TypedCalc.px(text, TypedCalc.Bases(em = bases.em, percent = percent ?: bases.share, container = bases.container,
            viewportWidth = bases.page?.first, viewportHeight = bases.page?.second, perUnit = bases::fontUnit))
            ?.let { if (bases.holds && HAS_CH.containsMatchIn(text)) held(it) else it }?.let(::rounded)

    /** A box of `20ch` holds twenty digits: up to a whole pixel of the device (ChUnitMetrics.fitSafePx). */
    private fun held(px: Double): Double = ChUnitMetrics.fitSafePx(px.toFloat()).let { if (it == px.toFloat()) px else it.toDouble() }
    private val HAS_CH = Regex("[0-9.]ch(?![a-z])", RegexOption.IGNORE_CASE)

    /** `calc(10deg + 20deg)` is `30deg`, `max(1, 2)` is `2` wherever it stands (wave 61); null for what is of another type. */
    fun plain(text: String): String? = TypedCalc.result(text)?.let { value ->
        val number = digits(value.v)
        when (value.kind) {
            TypedCalc.Kind.NUMBER -> number
            TypedCalc.Kind.ANGLE -> number + "deg"
            TypedCalc.Kind.TIME -> number + "ms"
            // A share may be the basis of something the layout knows: it stays as it was written.
            TypedCalc.Kind.LENGTH, TypedCalc.Kind.SHARE -> null
        }
    }

    /** Without the noise of binary fractions: 0.15em of 20px is 3px. */
    fun rounded(px: Double): Double = Math.rint(px * 1_000_000) / 1_000_000

    fun value(px: Double): JsonPrimitive = JsonPrimitive(rounded(px))

    fun written(px: Double): String = digits(px) + "px"

    private fun digits(v: Double): String =
        BigDecimal(rounded(v)).setScale(6, RoundingMode.HALF_EVEN).stripTrailingZeros().let { if (it.signum() == 0) "0" else it.toPlainString() }
}

/** The walk over one text: tokens of css-syntax-3 §4.3, of which only dimensions and math functions are changed. */
private class LengthScan(private val text: String, private val bases: LengthText.Bases) {
    private var at = 0
    private val out = StringBuilder()

    fun run(): String {
        while (at < text.length) {
            val c = text[at]
            when {
                c == '"' || c == '\'' -> copy(endOfQuote(at))
                // #1e3em is a colour or an id.
                c == '#' -> copy(endOfName(at + 1))
                startsNumber(at) -> number()
                startsName(at) -> name()
                else -> copy(at + 1)
            }
        }
        return out.toString()
    }

    private fun copy(end: Int) {
        val to = end.coerceIn(at + 1, text.length)
        out.append(text, at, to)
        at = to
    }

    private fun number() {
        val digits = endOfNumber(at)
        val end = endOfName(digits)
        val v = if (end > digits) text.substring(at, digits).toDoubleOrNull() else null
        val px = v?.let { bases.pixels(it, text.substring(digits, end)) } ?: return copy(end)
        out.append(LengthText.written(px))
        at = end
    }

    private fun name() {
        val end = endOfName(at)
        if (text.getOrNull(end) != '(') return copy(end)
        val word = text.substring(at, end).lowercase()
        val close = endOfBrackets(end)
        if (word == "url") return copy(close)
        val math = if (word in LengthText.MATH) text.substring(at, close) else null
        val value = math?.let { LengthText.evaluated(it, bases)?.let(LengthText::written) ?: LengthText.plain(it) }
        // Another function, or one the layout has to finish: its arguments are read on their own.
        if (value == null) return copy(end + 1)
        out.append(value)
        at = close
    }

    private fun char(i: Int) = text.getOrElse(i) { '\u0000' }
    private fun isDigit(i: Int) = char(i) in '0'..'9'
    private fun isLetter(i: Int) = char(i).let { it in 'a'..'z' || it in 'A'..'Z' || it == '_' || it == '\\' || it >= '\u0080' }
    private fun isSign(i: Int) = char(i) == '+' || char(i) == '-'

    private fun startsNumber(i: Int): Boolean {
        val from = if (isSign(i)) i + 1 else i
        return isDigit(from) || char(from) == '.' && isDigit(from + 1)
    }

    /** Letters, or a hyphen in front of them. */
    private fun startsName(i: Int) = isLetter(i) || char(i) == '-' && (isLetter(i + 1) || char(i + 1) == '-')

    private fun endOfNumber(start: Int): Int {
        var i = if (isSign(start)) start + 1 else start
        while (isDigit(i)) i++
        if (char(i) == '.' && isDigit(i + 1)) { i++; while (isDigit(i)) i++ }
        // An exponent, not the first letter of `em`.
        val power = if (isSign(i + 1)) i + 2 else i + 1
        if (char(i) !in "eE" || !isDigit(power)) return i
        i = power
        while (isDigit(i)) i++
        return i
    }

    private fun endOfName(start: Int): Int {
        var i = start
        while (isLetter(i) || isDigit(i) || char(i) == '-') i += if (char(i) == '\\') 2 else 1
        return minOf(i, text.length)
    }

    private fun endOfQuote(start: Int): Int {
        var i = start + 1
        while (i < text.length && text[i] != text[start]) i += if (text[i] == '\\') 2 else 1
        return minOf(i + 1, text.length)
    }

    /** Behind the bracket that closes the one at [open]. */
    private fun endOfBrackets(open: Int): Int {
        var depth = 0
        var i = open
        while (i < text.length) {
            when (text[i]) {
                '"', '\'' -> { i = endOfQuote(i); continue }
                '(' -> depth++
                ')' -> depth--
            }
            i++
            if (depth == 0) return i
        }
        return text.length
    }

    companion object {
        /** `calc(1em + 2px)` and nothing before or behind it. */
        fun isOneFunction(text: String): Boolean {
            val scan = LengthScan(text, LengthText.Bases(null))
            val end = if (scan.startsName(0)) scan.endOfName(0) else 0
            return end > 0 && scan.char(end) == '(' && text.substring(0, end).lowercase() in LengthText.MATH && scan.endOfBrackets(end) == text.length
        }
    }
}
