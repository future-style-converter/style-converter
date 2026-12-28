package com.styleconverter.runtime.typography.wrapping

// Wave 60, round 8 (lane android): css-text-4, `text-autospace` — room between an ideograph and a letter or a digit beside
// it. The initial value leaves none in Chrome, so only a declaration adds it. `text-spacing-trim: space-all` is the opposite
// for brackets: every one keeps its full square, so the face's own contextual spacing is off. Twin: AutoSpace.swift.

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.unit.em
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonArray

internal object AutoSpace {

    /** An eighth of an ideograph. */
    private const val SHARE = 0.125f

    /** The features that keep every bracket on its full square (OpenType `chws`, `vchw`). */
    const val FULL_SQUARES = "\"chws\" 0, \"vchw\" 0"

    private fun words(properties: List<IRProperty>, type: String): Set<String> {
        val data = properties.lastOrNull { it.type == type }?.data ?: return emptySet()
        return ((data as? JsonArray) ?: listOf(data)).mapNotNull { ValueExtractors.extractKeyword(it)?.uppercase()?.replace('-', '_') }.toSet()
    }

    fun keepsSquares(properties: List<IRProperty>): Boolean = "SPACE_ALL" in words(properties, "TextSpacingTrim")

    /** The letters of [text] that get room behind them, for the declared `text-autospace`. */
    fun places(properties: List<IRProperty>, text: String): List<Int> {
        val words = words(properties, "TextAutospace")
        val all = "NORMAL" in words || "AUTO" in words
        val letters = all || "IDEOGRAPH_ALPHA" in words
        val digits = all || "IDEOGRAPH_NUMERIC" in words
        if (!letters && !digits) return emptyList()
        fun meets(square: Char, other: Char) = isSquare(square) && !isSquare(other) && (letters && other.isLetter() || digits && other.isDigit())
        return (0 until text.length - 1).filter { meets(text[it], text[it + 1]) || meets(text[it + 1], text[it]) }
    }

    /** Han and kana: the ideographs of css-text-4, without the punctuation. */
    private fun isSquare(c: Char): Boolean = Character.UnicodeScript.of(c.code) in SCRIPTS && c.isLetter()
    private val SCRIPTS = setOf(Character.UnicodeScript.HAN, Character.UnicodeScript.HIRAGANA, Character.UnicodeScript.KATAKANA)

    fun spaced(properties: List<IRProperty>, text: AnnotatedString): AnnotatedString {
        val places = places(properties, text.text).ifEmpty { return text }
        return AnnotatedString.Builder(text).apply { places.forEach { addStyle(SpanStyle(letterSpacing = SHARE.em), it, it + 1) } }.toAnnotatedString()
    }
}
