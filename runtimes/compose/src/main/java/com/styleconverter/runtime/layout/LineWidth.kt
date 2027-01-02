package com.styleconverter.runtime.layout

// ── Wave 60, round 3 — how wide is a block without a width? ──────────────
//
// `margin-left: 25%`, `padding: .5em 10%`, `width: calc(50% - 3px)`: a percentage counts
// from the width of the container (CSS 2.1 §8.3, §8.4, §10.2). The channel for it
// (ContainingBlock) knew declared widths only, and nearly no container of a page has one, so
// these margins were 0 and the calc() was dropped. A block that fills its line is as wide as
// its own container less its margins, borders and paddings (§10.3.3): from the top of the page
// down that is a sum, and it is made here.
//
// Only a box that fills (KnownWidth.Kind.FILLS). Items, cells, floats, columns and tables get
// their width from the layout: null, and the old rules hold.
// Twin: StyleEngine/layout/LineWidth.swift on SwiftUI.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.core.variables.DynamicValueResolver
import com.styleconverter.runtime.core.variables.ContainingBlock
import com.styleconverter.runtime.table.TableBoxTree
import com.styleconverter.runtime.table.TableSpanGrid
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal object LineWidth {

    /**
     * `width: 50%; margin-left: 25%`: the share is one of the container (CSS 2.1 §10.2). The layout takes it of
     * the room the margins leave, so beside side margins it becomes px here.
     */
    fun shareBesideMargins(properties: List<IRProperty>, block: ContainingBlock): List<IRProperty> {
        val line = block.widthPx ?: block.lineWidthPx ?: return properties
        val share = TableSpanGrid.percentage(properties.lastOrNull { it.type == "Width" }) ?: return properties
        val spaced = properties.any { p -> p.type in SIDE_MARGINS && (ValueExtractors.extractDp(p.data)?.value
            ?: (p.data as? JsonPrimitive)?.content?.toFloatOrNull() ?: 0f) != 0f }
        return if (!spaced) properties else properties.map { if (it.type != "Width") it else IRProperty("Width",
            JsonObject(mapOf("type" to JsonPrimitive("length"), "px" to JsonPrimitive(line * share.toFloat() / 100f)))) }
    }

    /**
     * Wave 64: `padding: 5%` and `margin: 5%` count from the container's width on all four sides (CSS 2.1 §8.3, §8.4).
     * Whoever adds them to the width of a content box reads px, so they become px here, where the container is known.
     */
    fun sidesInPx(properties: List<IRProperty>, block: ContainingBlock): List<IRProperty> {
        val line = block.widthPx ?: block.lineWidthPx ?: return properties
        fun share(p: IRProperty) = (p.data as? JsonPrimitive)?.takeIf { !it.isString && (p.type.startsWith("Padding") || p.type.startsWith("Margin")) }
            ?.content?.toFloatOrNull()
        if (properties.none { share(it) != null }) return properties
        return properties.map { p -> share(p)?.let { IRProperty(p.type, JsonObject(mapOf("px" to JsonPrimitive(line * it / 100f)))) } ?: p }
    }

    private val SIDE_MARGINS = setOf("MarginLeft", "MarginRight", "MarginInlineStart", "MarginInlineEnd")

    /** The content box of [component] itself, as far as it is known before the layout. */
    fun ownContentBox(component: IRComponent, properties: List<IRProperty>, parent: ContainingBlock, viewportPx: Float?,
                      composed: Boolean, isItem: Boolean): ContainingBlock {
        val declared = DynamicValueResolver.childContainingBlock(properties, parent, wptCaptureMode = true)
        // Its columns count for its children, and not for the box around them.
        val own = properties.filter { it.type != "ColumnCount" && it.type != "ColumnWidth" }
        val box = publish(declared, component, own, KnownWidth.kind(component, properties, composed, isItem), parent, viewportPx)
        return box.copy(widthPx = box.widthPx ?: box.lineWidthPx)
    }

    fun publish(
        block: ContainingBlock, component: IRComponent, properties: List<IRProperty>, kind: KnownWidth.Kind,
        parent: ContainingBlock, viewportPx: Float?,
    ): ContainingBlock {
        if (block.widthPx != null || kind != KnownWidth.Kind.FILLS && kind != KnownWidth.Kind.DECLARED) return block
        val base = parent.widthPx ?: parent.lineWidthPx ?: viewportPx?.takeIf { component.role == "body-root" } ?: return block
        if (TableBoxTree.roleOf(component, useUaTagDefaults = true) != TableBoxTree.Role.NONE) return block
        fun word(type: String) = ValueExtractors.extractKeyword(properties.lastOrNull { it.type == type }?.data)?.uppercase()
        if ((word("Float") ?: "NONE") != "NONE" || properties.any { it.type == "ColumnCount" || it.type == "ColumnWidth" }) return block

        /** Px of a length or a percentage of [base]; 0 for `auto` or none, null when it cannot be read. */
        fun px(vararg types: String): Float? {
            val p = properties.lastOrNull { it.type in types } ?: return 0f
            if (ValueExtractors.extractKeyword(p.data)?.uppercase() in setOf("AUTO", "NONE")) return 0f
            // The wire writes a percentage of a margin or padding as a bare number.
            (p.data as? JsonPrimitive)?.takeIf { !it.isString }?.content?.toFloatOrNull()?.let { return base * it / 100f }
            return ValueExtractors.extractDp(p.data)?.value
        }
        fun border(side: String) = if ((word("Border${side}Style") ?: "NONE") == "NONE") 0f else px("Border${side}Width") ?: 0f
        val inner = (px("PaddingLeft", "PaddingInlineStart") ?: return block) + (px("PaddingRight", "PaddingInlineEnd") ?: return block) +
            border("Left") + border("Right")
        val isBorderBox = word("BoxSizing")?.replace('-', '_') == "BORDER_BOX"
        val share = TableSpanGrid.percentage(properties.lastOrNull { it.type == "Width" })
        var width = if (kind == KnownWidth.Kind.DECLARED) {
            // `width: 80%` of a line that is known now; any other declared width without px stays unknown.
            base * (share ?: return block).toFloat() / 100f - if (isBorderBox) inner else 0f
        } else base - (px("MarginLeft", "MarginInlineStart") ?: return block) - (px("MarginRight", "MarginInlineEnd") ?: return block) - inner
        properties.lastOrNull { it.type == "MaxWidth" }?.let { limit ->
            val most = TableSpanGrid.percentage(limit)?.let { base * it.toFloat() / 100f } ?: ValueExtractors.extractDp(limit.data)?.value
            if (most != null) width = minOf(width, if (isBorderBox) most - inner else most)
        }
        return if (width > 0f) block.copy(lineWidthPx = width) else block
    }
}
