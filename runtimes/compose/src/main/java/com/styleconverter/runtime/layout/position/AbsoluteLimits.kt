package com.styleconverter.runtime.layout.position

// Wave 62 — the limits of an absolute box that two insets stretch (CSS 2.1 §10.4 and §10.7).
//
// `left: 0; right: 0; max-width: 400px; margin: 0 auto` is the usual dialog: as wide as the room, no wider than
// its limit, and in the middle. The layer hands a stretched box its size, so it has to know the limit too.
// A limit that is not known in px, or a band around the content that is not, leaves the host to the older branch;
// so does a negative margin: with a small limit the box would take less than nothing of its room.

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.types.LengthUnit
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.core.types.extractLength

/** [bands] is what stands around the content and is no part of the limits; [types] are the declarations the layer takes over. */
internal class AbsoluteLimits private constructor(
    private val least: AbsoluteMount.Side?, private val most: AbsoluteMount.Side?, private val bands: Float, val types: Set<String>,
) {
    /** The size with its bands of a box that has [stretched] px between its insets, in a containing block of [room] px. The minimum wins. */
    fun of(stretched: Int, room: Int, density: Density): Int {
        val around = with(density) { bands.dp.roundToPx() }
        // A calc() below 0 is 0 (css-values-4 §10.12).
        fun AbsoluteMount.Side.size() = of(room, density).coerceAtLeast(0) + around
        val upTo = most?.let { minOf(stretched, it.size()) } ?: stretched
        return least?.let { maxOf(upTo, it.size()) } ?: upTo
    }

    companion object {
        val NONE = AbsoluteLimits(null, null, 0f, emptySet())
        private val LOGICAL = setOf("MinInlineSize", "MaxInlineSize", "MinBlockSize", "MaxBlockSize")

        fun across(child: IRComponent, isBorderBox: Boolean) =
            read(child, isBorderBox, listOf("Left", "Right"), "Inline", setOf("MinWidth", "MinInlineSize"), setOf("MaxWidth", "MaxInlineSize"))

        fun down(child: IRComponent, isBorderBox: Boolean) =
            read(child, isBorderBox, listOf("Top", "Bottom"), "Block", setOf("MinHeight", "MinBlockSize"), setOf("MaxHeight", "MaxBlockSize"))

        private fun word(child: IRComponent, type: String) =
            ValueExtractors.extractKeyword(child.properties.lastOrNull { it.type == type }?.data)?.lowercase()

        /** Null when a limit is there and cannot be told in px. */
        private fun read(child: IRComponent, isBorderBox: Boolean, sides: List<String>, axis: String, min: Set<String>, max: Set<String>): AbsoluteLimits? {
            val all = min + max
            // A logical limit turns with the writing mode of the box: which axis it is for is not known here.
            if (child.properties.any { it.type in LOGICAL } && (word(child, "WritingMode") ?: "horizontal_tb").replace('-', '_') != "horizontal_tb") return null
            val said = child.properties.filter { it.type in all && word(child, it.type) !in setOf("none", "auto") }
            if (said.none { (extractLength(it.data) as? LengthValue.Exact)?.px != 0.0 || it.type in max }) return NONE
            // A block of its own may set another limit.
            if (child.media.any { m -> m.properties.any { it.type in all } }) return null
            fun side(types: Set<String>): Pair<Boolean, AbsoluteMount.Side?> {
                val p = said.lastOrNull { it.type in types } ?: return true to null
                val side = when (val length = extractLength(p.data)) {
                    is LengthValue.Exact -> AbsoluteMount.Side(length.px.toFloat(), 0f)
                    is LengthValue.Relative -> if (length.unit == LengthUnit.PERCENT) AbsoluteMount.Side(0f, (length.value / 100).toFloat()) else null
                    is LengthValue.Calc -> AbsoluteMount.math(child, p.type)
                    else -> null
                }
                return (side != null) to side
            }
            val (knowsLeast, least) = side(min)
            val (knowsMost, most) = side(max)
            val bands = bands(child, isBorderBox, sides, axis)
            return if (knowsLeast && knowsMost && bands != null) AbsoluteLimits(least, most, bands, all) else null
        }

        /** Margins, and around a content box padding and borders too; null when one of them is not in px or logical. */
        private fun bands(child: IRComponent, isBorderBox: Boolean, sides: List<String>, axis: String): Float? {
            val inside = if (isBorderBox) emptyList() else sides.map { "Padding$it" } + sides.filter { word(child, "Border${it}Style") !in setOf(null, "none", "hidden") }.map { "Border${it}Width" }
            val logical = listOf("Margin$axis") + if (isBorderBox) emptyList() else listOf("Padding$axis", "Border$axis")
            if (child.properties.any { p -> logical.any { p.type.startsWith(it) } && !p.type.endsWith("Color") && word(child, p.type) != "auto" }) return null
            return (sides.map { "Margin$it" } + inside).sumOf { type ->
                val p = child.properties.lastOrNull { it.type == type }
                when (val length = p?.let { extractLength(it.data) }) {
                    // An auto margin is 0 here: it takes what the limit leaves.
                    null, LengthValue.Auto -> if (p == null && type.startsWith("Border")) return null else 0.0
                    is LengthValue.Exact -> if (length.px < 0) return null else length.px
                    else -> return null
                }
            }.toFloat()
        }
    }
}
