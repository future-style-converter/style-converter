package com.styleconverter.runtime.content

// Wave 60, round 10. A `::before` with a negative z-index goes under everything up to the nearest stacking context
// (CSS 2.2 appendix E): it shows as the ground of a note when no box on the way paints one, and is hidden when one does.
// The runtime draws the generated box inside its host, over every ground. So a box that lies under an opaque one is not
// made at all. [Room]: how far the generated box may reach out of its host and still be under that ground.
//
// What is not known to be covered is drawn as before. Twin: StyleEngine/content/PseudoUnderGround.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.placement.ItemPlacementExtractor
import com.styleconverter.runtime.core.types.LengthUnit
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.core.types.extractLength
import com.styleconverter.runtime.layout.position.StackingContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull

internal object PseudoUnderGround {

    /** From the edges of an opaque ground to those of a box, in px: left, top, right, bottom. */
    class Room(val sides: List<Double>)

    private val SIDES = listOf("Left", "Top", "Right", "Bottom")
    private val ITEMS = setOf("FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID")
    private val NONE = Room(List(4) { 0.0 })

    /** A strip along an edge is no higher than the line it stands in. */
    private const val LINE = 16.0

    /** Effects that take the box out of its insets, or paint outside of it. */
    private val MOVES = listOf("Margin", "Transform", "Translate", "Rotate", "Scale", "BoxShadow", "Outline", "Filter")

    private fun word(box: IRComponent, type: String) =
        ValueExtractors.extractKeyword(box.properties.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')

    /** The ground over the negative layers of [box], which stands in [parent] with [above] round it; null when there is none. */
    fun over(box: IRComponent, parent: IRComponent?, above: Room?): Room? {
        // The ground of a stacking context lies under its negative layers. A flex or grid item is one with a z-index alone.
        if (StackingContext.isRoot(box.properties) || parent != null && word(parent, "Display") in ITEMS &&
            ItemPlacementExtractor.zIndex(box.properties) != null) return null
        // The ground of the body belongs to the page (css-backgrounds-3 §2.11.2).
        if (box.role != "body-root" && isOpaque(box)) return NONE
        // An absolute, shifted or floating box may stand outside of the ground.
        if (above == null || word(box, "Position") in setOf("ABSOLUTE", "FIXED") || word(box, "Float") !in setOf(null, "NONE") ||
            box.properties.any { it.type in SIDES || it.type.startsWith("Inset") }) return null
        return Room(above.sides.mapIndexed { i, room -> room + minOf(0.0, px(box, "Margin${SIDES[i]}")) })
    }

    /** The same for what stands in [box]. */
    fun inside(box: IRComponent, over: Room?): Room? =
        over?.let { Room(it.sides.mapIndexed { i, room -> room + px(box, "Padding${SIDES[i]}") }) }

    /** Does the generated box [claim] lie under that ground as a whole? */
    fun hides(claim: PseudoGeneratedBox.Claim, over: Room?): Boolean {
        val p = claim.properties
        if (over == null || (ItemPlacementExtractor.zIndex(p) ?: 0) >= 0 || claim.text.isNotEmpty() ||
            p.lastOrNull { it.type == "Position" }?.let { ValueExtractors.extractKeyword(it.data)?.uppercase() } != "ABSOLUTE" ||
            p.any { q -> MOVES.any(q.type::startsWith) || q.type.startsWith("Inset") }) return false
        fun length(type: String) = p.lastOrNull { it.type == type }?.let { extractLength(it.data) }?.takeIf { it !is LengthValue.Auto }
        fun reaches(i: Int): Boolean = when (val v = length(SIDES[i])) {
            null -> true
            is LengthValue.Exact -> v.px >= -over.sides[i]
            is LengthValue.Relative -> v.value >= 0
            else -> false
        }
        fun fits(size: String, start: String, end: String): Boolean = when (val v = length(size)) {
            null -> true
            is LengthValue.Relative -> if (v.unit == LengthUnit.PERCENT) v.value <= 100 - 100 * listOf(start, end).count { length(it).let { s -> s is LengthValue.Relative && s.value > 0 } }
                else v.unit == LengthUnit.EM && v.value <= 1 && size == "Height"
            is LengthValue.Exact -> size == "Height" && v.px <= LINE
            else -> false
        }
        return SIDES.indices.all(::reaches) && fits("Width", "Left", "Right") && fits("Height", "Top", "Bottom")
    }

    private fun px(box: IRComponent, type: String): Double =
        (box.properties.lastOrNull { it.type == type }?.let { extractLength(it.data) } as? LengthValue.Exact)?.px ?: 0.0

    /** A plain colour without transparency, or a gradient of such colours over the whole box. */
    private fun isOpaque(box: IRComponent): Boolean {
        if (word(box, "Display") in setOf("CONTENTS", "NONE") || word(box, "Visibility") == "HIDDEN" ||
            box.properties.any { it.type == "BackgroundClip" && ValueExtractors.extractKeyword(it.data)?.uppercase()?.replace('-', '_') != "BORDER_BOX" }) return false
        val colour = box.properties.lastOrNull { it.type == "BackgroundColor" }?.let { ValueExtractors.extractColor(it.data) }
        if (colour != null && colour.alpha == 1f) return true
        val picture = box.properties.lastOrNull { it.type == "BackgroundImage" }?.data ?: return false
        return "gradient" in picture.toString() && "url" !in picture.toString() && isSolid(picture) &&
            box.properties.none { it.type in setOf("BackgroundSize", "BackgroundRepeat", "BackgroundPositionX", "BackgroundPositionY") }
    }

    private fun isSolid(e: JsonElement): Boolean = when (e) {
        is JsonArray -> e.all(::isSolid)
        // A colour that is not resolved (`transparent`, `var()`) may let through what is under it.
        is JsonObject -> ((e["a"] as? JsonPrimitive)?.doubleOrNull ?: 1.0) == 1.0 && e.values.all(::isSolid)
        is JsonPrimitive -> listOf("transparent", "var(", "rgba", "currentcolor").none { it in e.content.lowercase() }
    }
}
