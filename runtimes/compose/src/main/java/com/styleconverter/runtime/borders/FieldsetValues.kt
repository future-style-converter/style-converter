package com.styleconverter.runtime.borders

// Wave 57 (lane L12, U2) — the numbers a fieldset needs before it is laid
// out: the UA style sheet's own declarations (HTML §15.3.13 "The fieldset and
// legend elements"), the widths of its bands, and the width of a box whose
// content is all fixed. Twin of iOS StyleEngine/borders/FieldsetValues.swift;
// the two must read alike.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.core.types.extractLength
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal object FieldsetValues {

    /** The four physical sides, in the order CSS lists them. */
    val SIDES = listOf("Top", "Right", "Bottom", "Left")

    /** The keyword of the last [type] declaration, upper case, or null. */
    fun keyword(props: List<IRProperty>, type: String): String? =
        ValueExtractors.extractKeyword(props.lastOrNull { it.type == type }?.data)
            ?.uppercase()?.replace('-', '_')                                    // "fit-content" → "FIT_CONTENT"

    /** The px length of the last [type] declaration; null when it has none. */
    fun px(props: List<IRProperty>, type: String): Double? {
        val data = props.lastOrNull { it.type == type }?.data ?: return null
        return (extractLength(data) as? LengthValue.Exact)?.px                  // %, em, keywords: not static
    }

    /** A px length in the wire's own shape. */
    fun length(type: String, value: Double) = IRProperty(type, JsonObject(mapOf("px" to JsonPrimitive(value))))

    /** A px size (`Width` / `Height`) in the wire's own shape. */
    fun size(type: String, value: Double) =
        IRProperty(type, JsonObject(mapOf("type" to JsonPrimitive("length"), "px" to JsonPrimitive(value))))

    /** The used border width of one side: 0 without a visible style (CSS 2.1
     *  §8.5.3), 3px (`medium`) for a style without a width. */
    fun border(props: List<IRProperty>, side: String): Double {
        val style = keyword(props, "Border${side}Style")
        if (style == null || style == "NONE" || style == "HIDDEN") return 0.0
        return px(props, "Border${side}Width") ?: 3.0
    }

    /** The used padding of one side. */
    fun padding(props: List<IRProperty>, side: String): Double = px(props, "Padding$side") ?: 0.0

    /** Border plus padding of both sides of one axis. */
    fun bands(props: List<IRProperty>, first: String, last: String): Double =
        border(props, first) + border(props, last) + padding(props, first) + padding(props, last)

    /** Does the list use flow-relative longhands (`padding-inline-start`, …)?
     *  Their side depends on the writing mode, which this file does not read. */
    fun hasLogical(props: List<IRProperty>): Boolean = props.any { p ->
        val boxed = p.type.startsWith("Padding") || p.type.startsWith("Border") || p.type.startsWith("Margin")
        boxed && ("Inline" in p.type || "Block" in p.type)
    }

    /** Does one `Contain` declaration hold any of [words]? */
    private fun contains(p: IRProperty, words: Set<String>): Boolean =
        (p.data as? JsonArray)?.any { (it as? JsonPrimitive)?.contentOrNull in words } == true

    /** Size containment on both axes (css-contain-2 §3.1). */
    fun containsSize(p: IRProperty): Boolean = contains(p, setOf("SIZE", "STRICT"))

    /** The content does not count for the box's width (css-contain-3 §3.2). */
    fun containsInlineSize(props: List<IRProperty>): Boolean {
        val p = props.lastOrNull { it.type == "Contain" } ?: return false
        return containsSize(p) || contains(p, setOf("INLINE_SIZE"))
    }

    /**
     * [declared] with the UA sheet's declarations under it:
     * `margin: 0 2px; padding: .35em .75em .625em; border: 2px groove`.
     * `all` resets them, and a stretched content-box fieldset keeps its size
     * (the stretch does not subtract the padding it would gain).
     */
    fun withFieldsetDefaults(declared: List<IRProperty>): List<IRProperty> {
        if (declared.any { it.type == "All" }) return declared
        val out = declared.toMutableList()
        fun add(p: IRProperty) {                                                // an author declaration wins
            if (declared.none { it.type == p.type }) out += p
        }
        add(length("MarginLeft", 2.0))
        add(length("MarginRight", 2.0))
        // em of the element's own font size; an inherited one is not visible here.
        val em = px(declared, "FontSize") ?: 16.0
        val outOfFlow = keyword(declared, "Position") in setOf("ABSOLUTE", "FIXED")
        if (!outOfFlow || keyword(declared, "BoxSizing") == "BORDER_BOX") {
            add(length("PaddingTop", 0.35 * em))
            add(length("PaddingRight", 0.75 * em))
            add(length("PaddingBottom", 0.625 * em))
            add(length("PaddingLeft", 0.75 * em))
        }
        for (side in SIDES) {
            // Any border longhand of a side came from an author's shorthand: no UA border there.
            if (declared.any { it.type.startsWith("Border$side") }) continue
            add(length("Border${side}Width", 2.0))
            add(IRProperty("Border${side}Style", JsonPrimitive("GROOVE")))
            // `ThreeDFace`, as Chrome resolves it.
            val channel = JsonPrimitive(239.0 / 255.0)
            val srgb = JsonObject(mapOf("r" to channel, "g" to channel, "b" to channel))
            add(IRProperty("Border${side}Color", JsonObject(mapOf("srgb" to srgb))))
        }
        return out
    }

    /**
     * The border-box width of a box whose content has fixed widths only, or
     * null when it holds text, a widget or a width that layout must find.
     */
    fun staticWidth(c: IRComponent): Double? {
        val props = c.properties
        val band = bands(props, "Left", "Right")
        px(props, "Width")?.let { return if (keyword(props, "BoxSizing") == "BORDER_BOX") it else it + band }
        if (containsInlineSize(props)) return band                              // its content does not count
        if (!c._text.isNullOrEmpty() || c.pseudos != null || c.attrs != null) return null
        var widest = 0.0
        for (child in c.children.orEmpty()) {
            val w = staticWidth(child) ?: return null
            val margins = (px(child.properties, "MarginLeft") ?: 0.0) + (px(child.properties, "MarginRight") ?: 0.0)
            widest = maxOf(widest, w + margins)
        }
        return widest + band
    }
}
