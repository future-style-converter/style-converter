package com.styleconverter.runtime.typography.wrapping

import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/**
 * HyphenationLimits.kt
 * typography/wrapping — wave 57 (lane L4, unit U6-hyphenate-limits).
 *
 * `hyphenate-limit-chars` (css-text-4 §6.4): how long a word must be, and how
 * many letters must stay before and after the hyphen, for the dictionary to
 * break it. Both native runtimes parsed it and did nothing with it, so WPT
 * css-text/hyphens/hyphenate-limit-chars-001 broke words the author had
 * forbidden to break. Pure Kotlin. Twin: HyphenationLimits.swift.
 *
 * @property word least word length; null = `auto`, the dictionary's own.
 * @property before least letters before the hyphen; null as above.
 * @property after least letters after it; null as above.
 */
data class HyphenationLimits(val word: Int?, val before: Int?, val after: Int?) {

    /** The dictionary points of [text] that the limits leave usable. */
    fun admitted(points: List<Int>, text: String): List<Int> {
        // §6.4: a word shorter than the first value is not hyphenated at all.
        if (word != null && text.length < word) return emptyList()
        return points.filter { it >= (before ?: 0) && text.length - it >= (after ?: 0) }
    }

    companion object {
        /**
         * The declared limits, or null for none (`auto`, undeclared, a raw value).
         * Wire: `{"type":"values","wordMin":n,"charsBefore":n,"charsAfter":n}`,
         * each key left out where the author wrote `auto`.
         */
        @JvmStatic
        fun extract(properties: List<IRProperty>): HyphenationLimits? {
            // Last declaration wins, as in the cascade.
            val data = properties.lastOrNull { it.type == "HyphenateLimitChars" }?.data as? JsonObject ?: return null
            if ((data["type"] as? JsonPrimitive)?.contentOrNull != "values") return null
            // Every count arrives as a JSON number.
            fun count(key: String) = (data[key] as? JsonPrimitive)?.intOrNull
            return HyphenationLimits(count("wordMin"), count("charsBefore"), count("charsAfter"))
        }
    }
}
