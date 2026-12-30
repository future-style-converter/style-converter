package com.styleconverter.runtime.core.variables

// Wave 61 — an expression of a size, a margin or a padding, and a percentage of a least width or a height limit.
//
// `height: calc(100% - 4px)` in a box whose height comes from its content: such a height is `auto` (CSS 2.1 §10.5), a
// maximum `none` and the share of a minimum 0 (§10.7). Left as it was, a later reader measured the text with a size of
// its own choice: a box 400px high, or none at all.
//
// An expression that nobody can read is not valid here and gives the initial value, with one line in the log.
//
// Twin: BoxSizeWithoutBasis.swift on SwiftUI.

import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.ir.IRLog
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.table.TableSpanGrid
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal object BoxSizeMath {

    private val HEIGHTS = setOf("Height", "BlockSize", "MaxHeight", "MaxBlockSize")
    private val LEAST = setOf("MinHeight", "MinBlockSize")
    private val LEAST_WIDTH = setOf("MinWidth", "MinInlineSize")
    private val LIMITS = LEAST + LEAST_WIDTH + setOf("MaxHeight", "MaxBlockSize")
    private val WIDTHS = setOf("Width", "InlineSize", "MinWidth", "MinInlineSize", "MaxWidth", "MaxInlineSize")

    /**
     * `min-height: 50%` and `max-height: 50%` in px, or what they are without a height to count from: 0 and `none`
     * (CSS 2.1 §10.7); null for those two. A `min-width` whose line is not known here stays for the layout.
     */
    fun limit(p: IRProperty, width: Float?, height: Float?): IRProperty? {
        val share = if (p.type in LIMITS) TableSpanGrid.percentage(p) else null
        val across = p.type in LEAST_WIDTH
        val basis = if (across) width else height
        return when {
            share == null || across && basis == null -> p
            basis == null -> null
            else -> IRProperty(p.type, JsonObject(mapOf("type" to JsonPrimitive("length"), "px" to JsonPrimitive(share / 100 * basis))))
        }
    }

    /**
     * `height: 50%` of an inline block in px (CSS 2.1 §10.5). The line measures its boxes without a limit, so the share
     * the layout takes elsewhere was as high as the content here. null: not such a height.
     */
    fun atomHeight(p: IRProperty, properties: List<IRProperty>, height: Float?): IRProperty? {
        if (height == null || p.type != "Height" && p.type != "BlockSize") return null
        fun word(type: String) = ValueExtractors.extractKeyword(properties.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')
        if (word("Display") !in ATOMS || word("Position") in setOf("ABSOLUTE", "FIXED")) return null
        val share = TableSpanGrid.percentage(p) ?: return null
        return IRProperty(p.type, JsonObject(mapOf("type" to JsonPrimitive("length"), "px" to JsonPrimitive(share / 100 * height))))
    }

    private val ATOMS = setOf("INLINE_BLOCK", "INLINE_FLEX", "INLINE_GRID")

    fun isLimit(p: IRProperty): Boolean = p.type in LIMITS && TableSpanGrid.percentage(p) != null

    /** Is [text], the value of a [type], for [of]? */
    fun reads(type: String, text: String): Boolean = '(' in text &&
        (type in HEIGHTS || type in LEAST || type in WIDTHS || type.startsWith("Margin") || type.startsWith("Padding"))

    /**
     * @param text the expression of [p] with its variables put in.
     * @param at its pixels where 100% is the given size.
     * @return [p] with pixels, or what it is without a size to count from; null is no declaration; [p] itself when a
     *  later reader knows more.
     */
    fun of(p: IRProperty, text: String, basis: Float?, at: (Float) -> Float?): IRProperty? {
        val none = at(0f)
        if (none == null) {
            PropertyTracker.markUnhandled(p.type + "[math]")
            IRLog.warn("BoxSizeMath", "${p.type}: $text is not read, initial value")
            return null
        }
        val px = when {
            '%' !in text || basis == null && p.type in LEAST -> none
            basis != null -> at(basis) ?: none
            p.type in HEIGHTS -> return null
            // A width in per cent counts from the line, which the layout knows.
            else -> return p
        }
        val typed = ((p.data as? JsonObject)?.get("type") as? JsonPrimitive)?.contentOrNull != null
        return IRProperty(p.type, JsonObject((if (typed) mapOf("type" to JsonPrimitive("length")) else emptyMap()) + ("px" to JsonPrimitive(px.toDouble()))))
    }
}
