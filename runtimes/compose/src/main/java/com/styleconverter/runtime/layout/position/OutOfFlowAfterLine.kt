package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull

/**
 * Absolute boxes and a float that come after the text of a page-level box.
 *
 * The renderer stacks the runs of a box that also holds other boxes, so the white
 * space between two out-of-flow boxes became a line, a float after text started
 * under the text, and the two natives disagreed about the absolute box. The rules:
 *  - an absolute box without insets stands where it would stand in the flow
 *    (CSS 2.1 §10.6.4). A block-level one ends the line and stands below it; an
 *    inline one after a `<br>` starts the next line. That line begins at the left
 *    content edge: the padding of an inline host is on its first line only (§8.6);
 *  - a line that holds only collapsible white space has no height (§9.4.2);
 *  - a float moves up to the top of the line it is met on when it fits beside the
 *    text already there, and the line is shortened (§9.5.1);
 *  - positioned boxes are painted over floats (Appendix E).
 *
 * A page-level box is not a containing block here, so these boxes become roots of
 * their own, still at their static position: the float in front of its host, the
 * absolute boxes behind it. CSS2/abspos/between-float-and-text and CSS2/abspos/
 * hypothetical-inline-alone-on-second-line. Twin: SwiftUI OutOfFlowAfterLine.swift.
 */
object OutOfFlowAfterLine {

    fun rewrite(roots: List<IRComponent>): List<IRComponent> {
        // The page's own text settings reach every root; the measures below do not read them.
        if (roots.any { r -> r.role == "body-root" && r.properties.any { it.type in PAGE_TEXT } }) return roots
        return roots.flatMapIndexed { i, host ->
            // What follows would stand beside a float that hangs below its host; that is not modelled.
            val last = roots.drop(i + 1).all(::isAbsolute)
            val open = i == 0 || (px(roots[i - 1], "MarginBottom") ?: 0f) >= 0f
            split(host, floatAllowed = last && open) ?: listOf(host)
        }
    }

    private fun split(host: IRComponent, floatAllowed: Boolean): List<IRComponent>? {
        val runs = host.runs ?: return null
        val kids = host.children ?: return null
        val inline = InlineTagShrinkToFit.isInlineLevel(host)
        if (host.role == "body-root" || !plain(host) || !(inline || host._tag in BLOCK_TAGS)) return null
        if (host.properties.any { it.type !in HOST && it.type !in ComponentRenderer.INHERITED_PROPERTY_TYPES }) return null
        if (!known(host, "MarginTop", "MarginLeft", "PaddingLeft")) return null
        if (keyword(host, "WritingMode") !in HORIZONTAL || keyword(host, "Direction") !in LTR) return null
        if (keyword(host, "Display") !in DISPLAY || keyword(host, "WhiteSpace") !in NORMAL_SPACE) return null

        // Text, then perhaps one forced break, then only out-of-flow boxes and white space.
        val text = StringBuilder()
        var broken = false
        val out = mutableListOf<IRComponent>()
        for (run in runs) {
            val words = run.text
            if (words != null) {
                if (out.isEmpty() && !broken) text.append(words)
                else if (!blank(words)) return null
                continue
            }
            val kid = kids.firstOrNull { it.name == run.child || it.id == run.child } ?: return null
            when {
                kid._tag == "br" && !broken && out.isEmpty() -> broken = true
                isAbsolute(kid) || floats(kid) -> out += kid
                else -> return null
            }
        }
        if (blank(text) || out.isEmpty() || out.size + (if (broken) 1 else 0) != kids.size) return null

        val before = mutableListOf<IRComponent>()
        val after = mutableListOf<IRComponent>()
        val marginLeft = if (inline) 0f else px(host, "MarginLeft") ?: 0f
        val edge = marginLeft + if (inline) 0f else px(host, "PaddingLeft") ?: 0f
        var indent = 0f
        for (box in out) {
            if (!plain(box)) return null
            if (floats(box)) {
                if (!floatAllowed || broken || before.isNotEmpty() || inline) return null
                val top = px(host, "MarginTop") ?: 0f
                indent = floatWidth(box) ?: return null
                // The place must be free beside the text on the smallest page, and no positive margin collapses.
                val em = if (host.properties.none { it.type == "FontSize" }) 16f else px(host, "FontSize") ?: return null
                if (top > 0f || edge + indent + text.length * em > (px(host, "Width") ?: SMALLEST_PAGE)) return null
                val lifted = box.properties.filterNot { it.type == "Float" } + IRProperty("Position", JsonPrimitive("ABSOLUTE"))
                before += moved(box.copy(properties = lifted), host, edge, top) ?: return null
            } else {
                if (keyword(box, "Position") != "ABSOLUTE" || CanvasRootHoist.hasAnyInset(box.properties)) return null
                // An inline one on the line of the text stands behind the last letter: not known here.
                if (InlineTagShrinkToFit.isInlineLevel(box) && (!broken || keyword(host, "TextAlign") !in START)) return null
                after += moved(box, host, edge, 0f) ?: return null
            }
        }
        // §9.5: the line starts at the right edge of the float; it is one line, so an indent says it.
        if (indent != 0f && host.properties.any { it.type == "TextIndent" }) return null
        val line = host.copy(
            children = null, runs = null, _text = text.trimEnd(*SPACES).toString(),
            properties = if (indent == 0f) host.properties else host.properties + pixels("TextIndent", indent))
        return before + line + after
    }

    /** [box] as a root: the edge of its host added to its margins, and what it inherited from it. */
    private fun moved(box: IRComponent, host: IRComponent, left: Float, top: Float): IRComponent? {
        // `auto` is 0 here (§10.3.7); a percentage or an em needs the layout.
        if (!known(box, "MarginTop", "MarginLeft")) return null
        val kept = box.properties.filterNot { it.type == "MarginTop" || it.type == "MarginLeft" }
        val placed = kept + pixels("MarginTop", (px(box, "MarginTop") ?: 0f) + top) +
            pixels("MarginLeft", (px(box, "MarginLeft") ?: 0f) + left)
        val inherited = host.properties.filter { it.type in ComponentRenderer.INHERITED_PROPERTY_TYPES }
        return box.copy(slot = null, properties = ComponentRenderer.mergeInherited(placed, inherited))
    }

    /** The margin box of an empty px-sized left float, or null for any other. */
    private fun floatWidth(box: IRComponent): Float? {
        if (keyword(box, "Float") != "LEFT" || !box.children.isNullOrEmpty() || !blank(box._text.orEmpty())) return null
        if (box.properties.any { it.type !in FLOAT || (it.type.startsWith("Margin") && px(box, it.type) == null) }) return null
        if (px(box, "Height") == null) return null
        return (px(box, "Width") ?: return null) + (px(box, "MarginLeft") ?: 0f) + (px(box, "MarginRight") ?: 0f)
    }

    /** Nothing conditional or generated: those are read after this rewrite. */
    private fun plain(c: IRComponent) =
        c.selectors.isEmpty() && c.media.isEmpty() && c.pseudos == null && c.markerText == null

    private fun isAbsolute(c: IRComponent) = keyword(c, "Position") in setOf("ABSOLUTE", "FIXED")

    private fun floats(c: IRComponent) = !isAbsolute(c) && keyword(c, "Float") !in setOf(null, "NONE")

    /** Collapsible white space only; a no-break space is a letter (css-text-3 §4.1.1). */
    private fun blank(s: CharSequence) = s.all { it in SPACES }

    private fun pixels(type: String, v: Float) =
        IRProperty(type, JsonObject(mapOf("type" to JsonPrimitive("length"), "px" to JsonPrimitive(v))))

    /** Every declared one of [types] is a px length or `auto`. */
    private fun known(c: IRComponent, vararg types: String) =
        c.properties.none { it.type in types && px(c, it.type) == null && keyword(c, it.type) != "AUTO" }

    private fun px(c: IRComponent, type: String): Float? {
        val o = c.properties.lastOrNull { it.type == type }?.data as? JsonObject ?: return null
        if ((o["type"] as? JsonPrimitive)?.contentOrNull == "percentage") return null
        return (o["px"] as? JsonPrimitive)?.floatOrNull
    }

    private fun keyword(c: IRComponent, type: String): String? =
        ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')

    /** The narrowest phone in use, in CSS px: a float and a text that fit here fit on every page. */
    private const val SMALLEST_PAGE = 320f
    private val SPACES = charArrayOf(' ', '\t', '\n', '\r')
    private val BLOCK_TAGS = setOf(null, "div")
    private val DISPLAY = setOf(null, "BLOCK", "INLINE")
    private val HORIZONTAL = setOf(null, "HORIZONTAL_TB")
    private val LTR = setOf(null, "LTR")
    private val START = setOf(null, "START", "LEFT")
    private val PAGE_TEXT = setOf("FontSize", "WritingMode", "Direction", "WhiteSpace", "TextAlign", "TextIndent")
    private val NORMAL_SPACE = setOf(null, "NORMAL")
    /** What a host may declare besides inherited properties: nothing that moves the end of its last line. */
    private val HOST = setOf("Display", "Width", "BackgroundColor", "MarginTop", "MarginLeft", "PaddingLeft")
    private val FLOAT = setOf("Float", "Display", "Width", "Height", "BackgroundColor",
        "MarginTop", "MarginRight", "MarginBottom", "MarginLeft")
}
