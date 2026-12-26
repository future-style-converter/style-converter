package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.spacing.UaBlockMarginFontBasis
import com.styleconverter.runtime.spacing.declaresUaChildBottom
import com.styleconverter.runtime.spacing.declaresUaChildTop
import com.styleconverter.runtime.spacing.uaVerticalBlockMargins
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Two things a NESTED box loses when it is lifted to the page, both of them in
 * CSS2/css21-errata/s-11-1-1b-005 (`p { position: absolute; top: 0 }`):
 *  - the browser margin of its tag. `top` places the MARGIN edge (CSS 2.1
 *    §10.6.4), so the paragraph starts 1em lower. Roots have this already
 *    (withUaBlockMarginOnHoistedRoot), flow children get it from their parent;
 *  - `left` and `right` both auto: the box stays at its static position on that
 *    axis (§10.3.7), which is where its parent's content starts, not the page's
 *    left edge. Written as a `left` in px when every ancestor's offset is known,
 *    otherwise the box keeps the edge, as before.
 * Twin: SwiftUI LiftedBoxStart.swift.
 */
object LiftedBoxStart {

    /** Tags the browser gives no inline margin or padding of their own. */
    private val PLAIN_TAGS = setOf(null, "div", "p", "section", "article", "main", "header", "footer")

    fun rewrite(roots: List<IRComponent>): List<IRComponent> {
        val top = roots.map { it.id }.toSet()
        val lifted = CanvasRootHoist.collectCanvasHoisted(roots).map { it.id }.toSet() - top
        if (lifted.isEmpty()) return roots
        return roots.map { deep(it, emptyList(), roots, lifted) }
    }

    private fun deep(c: IRComponent, chain: List<IRComponent>, roots: List<IRComponent>, lifted: Set<String>): IRComponent {
        val kids = c.children?.map { deep(it, chain + c, roots, lifted) }
        val added = if (c.id in lifted) blockMargins(c) + staticLeft(c, chain, roots) else emptyList()
        if (added.isEmpty() && (kids == null || kids.indices.all { kids[it] === c.children[it] })) return c
        return c.copy(properties = c.properties + added, children = kids)
    }

    private fun px(type: String, v: Float) = IRProperty(type, JsonObject(mapOf("px" to JsonPrimitive(v))))

    /** The tag's own margins; an author margin on either edge wins (css-cascade-4 §6.1). */
    private fun blockMargins(c: IRComponent): List<IRProperty> {
        val types = c.properties.map { it.type }
        if (declaresUaChildTop(types) || declaresUaChildBottom(types)) return emptyList()
        val (top, bottom) = uaVerticalBlockMargins(
            c._tag, UaBlockMarginFontBasis.ownFontSizePx(c.properties, sourceTag = c._tag))
        return if (top == 0f && bottom == 0f) emptyList() else listOf(px("MarginTop", top), px("MarginBottom", bottom))
    }

    private fun staticLeft(c: IRComponent, chain: List<IRComponent>, roots: List<IRComponent>): List<IRProperty> {
        val own = PositionExtractor.extractPositionConfig(c.properties.map { it.type to it.data })
        if (own.resolvedStart != null || own.resolvedEnd != null) return emptyList()
        // An inline box follows the text before it: not known here.
        if (InlineTagShrinkToFit.isInlineLevel(c)) return emptyList()
        val x = contentLeft(chain, roots) ?: return emptyList()
        return if (x == 0f) emptyList() else listOf(px("Left", x))
    }

    /** Page x of the content edge of the innermost box of [chain], or null when a box on the way is not a plain block. */
    private fun contentLeft(chain: List<IRComponent>, roots: List<IRComponent>): Float? {
        val body = roots.firstOrNull { it.role == "body-root" }
        val boxes = if (body == null || chain.firstOrNull()?.id == body.id) chain else listOf(body) + chain
        var x = 0f
        for (box in boxes) {
            val cell = keyword(box, "Display") == "TABLE_CELL"
            if (cell && !soleCellOfTheBody(box, body, roots)) return null
            if (!cell && !isPlainBlock(box, isBody = box.id == body?.id)) return null
            // CSS 2.1 §8.3: a table cell has no margins.
            for (side in listOf("MarginLeft", "BorderLeftWidth", "PaddingLeft")) {
                if (cell && side == "MarginLeft") continue
                if (side == "BorderLeftWidth" && keyword(box, "BorderLeftStyle") in setOf(null, "NONE", "HIDDEN")) continue
                val data = box.properties.lastOrNull { it.type == side }?.data ?: continue
                // Only `{"px": n}`: a bare number on the wire is a percentage.
                x += (data as? JsonObject)?.let { ValueExtractors.extractDp(it) }?.value ?: return null
            }
        }
        return x
    }

    private fun isPlainBlock(box: IRComponent, isBody: Boolean): Boolean {
        val display = keyword(box, "Display")
        val block = display == null || display == "BLOCK" || display == "FLOW_ROOT" || (isBody && display == "TABLE")
        return block && box._tag in PLAIN_TAGS && box.properties.none { it.type in SHIFTS }
    }

    /** Anything here can move the content edge by an amount this file does not work out. */
    private val SHIFTS = setOf("Float", "Direction", "WritingMode", "Transform", "Translate", "Zoom",
        "ColumnCount", "ColumnWidth", "MarginInlineStart", "PaddingInlineStart", "BorderInlineStartWidth", "JustifySelf")

    /** The one cell of a `display: table` body starts at the table's content edge (no border spacing). */
    private fun soleCellOfTheBody(box: IRComponent, body: IRComponent?, roots: List<IRComponent>): Boolean {
        if (body == null || keyword(body, "Display") != "TABLE") return false
        val spacing = body.properties.lastOrNull { it.type == "BorderSpacing" }?.data
        if (spacing != null && ValueExtractors.extractDp(spacing)?.value != 0f) return false
        return roots.none { it.id != body.id && it.id != box.id && !outOfFlow(it) } && roots.any { it.id == box.id }
    }

    private fun outOfFlow(c: IRComponent) = keyword(c, "Position") in setOf("ABSOLUTE", "FIXED")

    private fun keyword(c: IRComponent, type: String): String? =
        (c.properties.lastOrNull { it.type == type }?.data as? JsonPrimitive)?.contentOrNull?.uppercase()
}
