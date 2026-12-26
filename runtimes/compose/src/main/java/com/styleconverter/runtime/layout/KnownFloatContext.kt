package com.styleconverter.runtime.layout

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull

/**
 * A page-level block formatting context whose every box is known in px, laid out
 * here once instead of by the stack of the renderer (wave 59, lane L8, U4).
 *
 * FloatClearance corrects a stack; it cannot say that a context of automatic
 * height ends at the bottom of its lowest float (CSS 2.1 §10.6.7), that a line is
 * shortened by a float (§9.5), nor place anything that follows content in the
 * flow. With all sizes known none of that needs a measure: [KnownFloatFlow] does
 * the block layout, the root gets its height, and its painted boxes become
 * absolute children in the paint order of Appendix E (blocks, floats, lines,
 * positioned). CSS2/floats-clear/adjoining-float-nested-forced-clearance-003.
 *
 * Only what FloatClearance refuses comes here, and one unknown size, text or
 * property leaves the box as it is. Twin: SwiftUI KnownFloatContext.swift.
 */
object KnownFloatContext {

    fun rewrite(roots: List<IRComponent>): List<IRComponent> {
        // The page's text settings would change the height of a line.
        if (roots.any { r -> r.role == "body-root" && r.properties.any { it.type in PAGE_TEXT } }) return roots
        return roots.map { solved(it) ?: it }
    }

    private fun solved(root: IRComponent): IRComponent? {
        val kids = root.children?.takeIf { it.isNotEmpty() } ?: return null
        if (!isBox(root, ROOT) || !isContext(root) || keyword(root, "Position") !in setOf(null, "RELATIVE")) return null
        if (!holdsFloat(root) || FloatClearance.resolve(root) != null) return null
        val width = px(root, "Width") ?: return null
        val flow = KnownFloatFlow()
        val end = flow.children(kids, 0f, width, 0f) ?: return null
        // §10.6.7: down to the bottom margin edge of the last block or of a float below it.
        val height = maxOf(end.y + collapse(end.held), flow.floatBottom())
        // The part of a line below its baseline depends on the font: it must not decide the height.
        if (flow.leastSure + collapse(end.held) > height || !flow.placePositioned(width, height)) return null
        val slot = kids.first().slot
        return root.copy(
            properties = root.properties.filterNot { it.type == "Position" } +
                IRProperty("Position", JsonPrimitive("RELATIVE")) + pixels("Height", height),
            children = flow.painted().map { it.copy(slot = slot) })
    }

    /** §9.4.1, the two ways a page-level box in flow is a formatting context here. */
    private fun isContext(c: IRComponent) = keyword(c, "Display") == "FLOW_ROOT" ||
        listOf("OverflowX", "OverflowY").any { keyword(c, it) !in setOf(null, "VISIBLE") }

    private fun holdsFloat(c: IRComponent): Boolean =
        c.children.orEmpty().any { keyword(it, "Float") !in setOf(null, "NONE") || holdsFloat(it) }

    /** A div or anonymous box without text, conditions or generated content that declares only [types]. */
    internal fun isBox(c: IRComponent, types: Set<String>, tags: Set<String?> = setOf(null, "div")) =
        c._tag in tags && c._text.isNullOrEmpty() && c.runs.isNullOrEmpty() && c.pseudos == null &&
            c.selectors.isEmpty() && c.media.isEmpty() && c.markerText == null &&
            c.properties.all { it.type in types && (it.type !in LENGTHS || px(c, it.type) != null) }

    /** §8.3.1: the largest positive margin plus the most negative one. */
    internal fun collapse(margins: List<Float>) =
        (margins.maxOrNull() ?: 0f).coerceAtLeast(0f) + (margins.minOrNull() ?: 0f).coerceAtMost(0f)

    internal fun pixels(type: String, v: Float) =
        IRProperty(type, JsonObject(mapOf("type" to JsonPrimitive("length"), "px" to JsonPrimitive(v))))

    internal fun px(c: IRComponent, type: String): Float? {
        val o = c.properties.lastOrNull { it.type == type }?.data as? JsonObject ?: return null
        if ((o["type"] as? JsonPrimitive)?.contentOrNull == "percentage") return null
        return (o["px"] as? JsonPrimitive)?.floatOrNull
    }

    internal fun keyword(c: IRComponent, type: String): String? =
        ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')

    private val ROOT = setOf("OverflowX", "OverflowY", "Display", "Width", "BackgroundColor", "Position",
        "MarginTop", "MarginRight", "MarginBottom", "MarginLeft")
    private val PAGE_TEXT = setOf("FontSize", "LineHeight", "WritingMode", "Direction", "TextAlign")
    private val LENGTHS = setOf("Width", "Height", "Top", "Right", "Bottom", "Left",
        "MarginTop", "MarginRight", "MarginBottom", "MarginLeft")
}
