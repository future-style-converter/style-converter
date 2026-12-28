package com.styleconverter.runtime.table

// Wave 60, round 7. The old way to put a word in the middle: `display: table; height: 64px` around one
// `display: table-cell; vertical-align: middle`, or such a cell with a height alone. Its row and its table are
// anonymous (CSS 2.1 §17.2.1), and without them nobody gave the cell the height of the table
// (§17.5.3): the word stood at the top, or was not drawn. Here they are written out, and the cells
// of that one row get the height. Only with `middle` or `bottom`: at the top nothing is missing.
// Twin: StyleEngine/table/LoneCell.swift on SwiftUI.

import com.styleconverter.runtime.core.ir.AnonymousLine
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal object MiddleCell {

    private val BLOCKS = setOf(null, "BLOCK", "LIST_ITEM", "FLOW_ROOT")
    private val SIDES = listOf("PaddingTop", "PaddingBottom", "BorderTopWidth", "BorderBottomWidth")
    private val ACROSS = listOf("PaddingLeft", "PaddingRight", "BorderLeftWidth", "BorderRightWidth")

    fun applied(root: IRComponent): IRComponent {
        val children = root.children ?: return root
        val walked = children.map(::applied)
        val box = if (walked.indices.all { walked[it] === children[it] }) root else root.copy(children = walked)
        val flow = walked.filterNot { ComponentRenderer.isOutOfFlowChild(it.properties) }
        if (flow.size != walked.size || flow.isEmpty() || !box._text.isNullOrBlank() || flow.any { AnonymousLine.display(it) != "TABLE_CELL" } ||
            flow.none(::isLowered) || (listOf(box) + flow).any { it.selectors.isNotEmpty() || it.media.isNotEmpty() || it.pseudos != null }) return box
        val display = AnonymousLine.display(box)
        return when {
            display == "TABLE" -> {
                val height = px(box, "Height") ?: return box
                val inner = if (isBorderBox(box)) height - SIDES.sumOf { px(box, it) ?: 0.0 } else height
                box.copy(properties = box.properties.filter { it.type != "Height" }, runs = null,
                    children = listOf(anonymous(box, "#row", "TABLE_ROW", flow.map { tall(it, inner) })))
            }
            display in BLOCKS && flow.size == 1 && px(flow[0], "Height") != null -> box.copy(runs = null, children = listOf(
                anonymous(box, "#table", "TABLE", listOf(anonymous(box, "#row", "TABLE_ROW", flow))).let { table ->
                    // The table is as wide as the one cell says it is.
                    val width = px(flow[0], "Width") ?: return@let table
                    table.copy(properties = table.properties + length("Width", width + if (isBorderBox(flow[0])) 0.0 else ACROSS.sumOf { px(flow[0], it) ?: 0.0 }))
                }))
            else -> box
        }
    }

    private fun tall(cell: IRComponent, height: Double): IRComponent {
        if (px(cell, "Height") != null) return cell
        val own = height - if (isBorderBox(cell)) 0.0 else SIDES.sumOf { px(cell, it) ?: 0.0 }
        return cell.copy(properties = cell.properties + length("Height", own.coerceAtLeast(0.0)))
    }

    private fun length(type: String, px: Double) = IRProperty(type, JsonObject(mapOf("type" to JsonPrimitive("length"), "px" to JsonPrimitive(px))))

    private fun isLowered(c: IRComponent) =
        ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == "VerticalAlign" }?.data)?.uppercase() in setOf("MIDDLE", "BOTTOM")

    private fun isBorderBox(c: IRComponent) =
        ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == "BoxSizing" }?.data)?.uppercase()?.replace('-', '_') == "BORDER_BOX"

    private fun px(c: IRComponent, type: String) = ValueExtractors.extractDp(c.properties.lastOrNull { it.type == type }?.data)?.value?.toDouble()

    private fun anonymous(parent: IRComponent, suffix: String, display: String, kids: List<IRComponent>) = IRComponent(
        id = parent.id + suffix, name = parent.name + suffix, properties = listOf(IRProperty("Display", JsonPrimitive(display))),
        children = kids, role = TableBodyForest.ANONYMOUS_ROLE)
}
