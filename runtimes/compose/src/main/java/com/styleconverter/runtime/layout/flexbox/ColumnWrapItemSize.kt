package com.styleconverter.runtime.layout.flexbox

// Wave 59 (lane L6) — the used size of a float-filled item in a
// `flex-flow: column wrap` container (css-flexbox/align-self-016).
//
// THE RULE. css-flexbox-1 §9.2 step 3 takes an item's main size (here its
// height) with the item fitted into the CONTAINER. §9.4 then makes the line as
// wide as its widest item and fits the item into the LINE (steps 7 and 11);
// its height is not looked at again. (A stretched item takes the whole
// line.) In a line wider than the container, two
// 100px floats in a 100px container therefore stand side by side in a box
// that keeps the 200px they needed on top of each other. The runtimes size an
// item once, so it came out half as tall.
//
// THE GATE. Only what the document proves: a container with a width and no
// height (then there is one line, §9.3), items whose widths are declared or
// come from equally tall left floats, and no other declaration that could size
// a box. Only an item whose two fits differ is rewritten.
//
// Twin: StyleEngine/layout/flexbox/ColumnWrapItemSize.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlin.math.max
import kotlin.math.min

internal object ColumnWrapItemSize {

    /** Declarations with no size of their own ([stretches] reads AlignSelf); any other one refuses the box. */
    private val PAINT = setOf("Display", "AlignSelf", "BackgroundColor", "BackgroundImage")

    /** [container] with the sizes above declared on its items, or [container] itself. */
    fun resolved(container: IRComponent): IRComponent {
        val children = container.children ?: return container
        if (keyword(container, "Display") !in setOf("FLEX", "INLINE_FLEX") ||
            keyword(container, "FlexDirection") != "COLUMN" || keyword(container, "FlexWrap") != "WRAP" ||
            container.properties.any { it.type in SIZING }) return container
        val available = px(container, "Width") ?: return container
        val items = children.map { Item.of(it) ?: return container }
        val line = max(available, items.maxOfOrNull { it.fit(available) } ?: return container)
        val sized = children.indices.map { i ->
            val item = items[i]
            val width = when {
                item.floats.isEmpty() -> available
                stretches(container, children[i]) -> line
                else -> item.fit(line)
            }
            if (item.height(item.fit(available)) == item.height(width)) children[i]
            else children[i].copy(properties = children[i].properties +
                length("Width", width) + length("Height", item.height(item.fit(available))))
        }
        return if (sized.indices.all { sized[it] === children[it] }) container else container.copy(children = sized)
    }

    /** css-align-3 §6.2: `align-self: auto` is the container's `align-items`, whose initial value stretches. */
    private fun stretches(container: IRComponent, item: IRComponent): Boolean {
        fun value(c: IRComponent, type: String) =
            if (c.properties.none { it.type == type }) null else keyword(c, type) ?: "UNREAD"
        val own = value(item, "AlignSelf")
        val used = if (own == null || own == "AUTO") value(container, "AlignItems") ?: "NORMAL" else own
        return used == "NORMAL" || used == "STRETCH"
    }

    /** One item: a declared [width], or the widths of its [floats], all [floatHeight] tall. */
    private class Item(val width: Double?, val floats: List<Double>, val floatHeight: Double) {

        /** css-sizing-3 §5.1 fit-content; a declared width stays. */
        fun fit(space: Double): Double = width ?: min(floats.sum(), max(floats.maxOrNull() ?: 0.0, space))

        /** The height of the floats in rows of [space] (CSS 2.1 §9.5.1: next to each other while they fit). */
        fun height(space: Double): Double {
            var rows = 0
            var left = 0.0
            for (w in floats) {
                if (rows == 0 || w > left) { rows++; left = space }
                left -= w
            }
            return rows * floatHeight
        }

        companion object {
            /** Null when the document does not prove the size. */
            fun of(box: IRComponent): Item? {
                if (!box._text.isNullOrBlank() || box.pseudos != null) return null
                val declared = px(box, "Width")
                if (declared != null) {
                    val plain = box.properties.all { it.type in PAINT || it.type == "Width" || it.type == "Height" }
                    return if (plain) Item(declared, emptyList(), 0.0) else null
                }
                val floats = box.children.orEmpty()
                if (floats.isEmpty() || box.properties.any { it.type !in PAINT } ||
                    keyword(box, "Display") !in setOf(null, "BLOCK")) return null
                if (floats.any { f ->
                        keyword(f, "Float") != "LEFT" || f.pseudos != null ||
                            f.properties.any { it.type !in PAINT && it.type !in setOf("Float", "Width", "Height") }
                    }) return null
                val widths = floats.map { px(it, "Width") ?: return null }
                val heights = floats.map { px(it, "Height") ?: return null }
                return if (heights.distinct().size == 1) Item(null, widths, heights[0]) else null
            }
        }
    }

    /** On the container: a height (more than one line), another box model, a turned block axis, limits. */
    private val SIZING = setOf("Height", "MinHeight", "MaxHeight", "BlockSize", "MinBlockSize", "MaxBlockSize",
        "MinWidth", "MaxWidth", "InlineSize", "MinInlineSize", "MaxInlineSize", "BoxSizing", "AspectRatio",
        "WritingMode")

    private fun keyword(c: IRComponent, type: String): String? =
        ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == type }?.data)
            ?.uppercase()?.replace('-', '_')

    private fun px(c: IRComponent, type: String): Double? =
        ((c.properties.lastOrNull { it.type == type }?.data as? JsonObject)?.get("px") as? JsonPrimitive)?.doubleOrNull

    private fun length(type: String, px: Double) =
        IRProperty(type, JsonObject(mapOf("type" to JsonPrimitive("length"), "px" to JsonPrimitive(px))))
}
