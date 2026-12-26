package com.styleconverter.runtime.layout.flexbox

// Wave 59 (lane L6) — the used size of a float-filled item in a
// `flex-flow: column wrap` container (css-flexbox/align-self-016).
//
// THE RULE. css-flexbox-1 §9.2 step 3 takes an item's main size (here its
// height) with the item fitted into the CONTAINER. §9.4 then makes the line as
// wide as its widest item and fits the item into the LINE (steps 7 and 11);
// its height is not looked at again. In a line wider than the container, two
// 100px floats in a 100px container therefore stand side by side in a box
// that keeps the 200px they needed on top of each other. The runtimes size an
// item once, so it came out half as tall. An item that stretches is as wide as
// the line, any other as its content: SwiftUI never stretched one, Compose
// always, and only up to the container.
//
// THE GATE. Only what the document proves: a container with a width, all items
// in one line (it has no height, or one they fit in, §9.3), items whose widths
// are declared or come from equally tall left floats (an empty box is 0 wide),
// and no other declaration that could size a box (without a width not even `height: auto`). One
// item outside this refuses the whole container. An item with text is left
// alone: its width is known only after the layout.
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

    /** Declarations with no size of their own ([keepsStretch] reads AlignSelf); any other one refuses the box. */
    private val PAINT = setOf("Display", "AlignSelf", "BackgroundColor", "BackgroundImage")

    /** [container] with the sizes above declared on its items, or [container] itself. */
    fun resolved(container: IRComponent): IRComponent {
        val children = container.children ?: return container
        if (keyword(container, "Display") !in setOf("FLEX", "INLINE_FLEX") ||
            keyword(container, "FlexDirection") != "COLUMN" || keyword(container, "FlexWrap") != "WRAP" ||
            container.properties.any { it.type in SIZING }) return container
        val available = px(container, "Width") ?: return container
        val items = children.map { Item.of(it) ?: return container }
        val heights = items.map { it.height(it.fit(available)) }
        if (!isOneLine(container, heights)) return container
        val widest = items.maxOfOrNull { it.fit(available) } ?: return container
        // §9.4 step 9: only `align-content: normal | stretch` widens the line to the container.
        val line = if (value(container, "AlignContent") in STRETCH) max(available, widest) else widest
        val sized = children.indices.map { i ->
            val item = items[i]
            val width = if (keepsStretch(container, children[i])) line else item.fit(line)
            val height = heights[i]
            val used = listOf(length("Width", width)) +
                (if (height != null && height != item.height(width)) listOf(length("Height", height)) else emptyList())
            if (item.width != null) children[i] else children[i].copy(properties = children[i].properties + used)
        }
        return if (sized.indices.all { sized[it] === children[it] }) container else container.copy(children = sized)
    }

    /** §9.3: a column breaks only at a height of its own, and not while the items fit in it. */
    private fun isOneLine(container: IRComponent, heights: List<Double?>): Boolean {
        if (container.properties.none { it.type == "Height" }) return true
        val room = px(container, "Height") ?: return false
        return container.properties.none { it.type == "RowGap" } && null !in heights && heights.sumOf { it!! } <= room
    }

    private val STRETCH = setOf(null, "AUTO", "NORMAL", "STRETCH")

    /** The declared keyword, null when there is none. */
    private fun value(c: IRComponent, type: String): String? =
        if (c.properties.none { it.type == type }) null else keyword(c, type) ?: "UNREAD"

    /** css-align-3 §6.2: `align-self: auto` is the container's `align-items`, whose initial value stretches. */
    private fun keepsStretch(container: IRComponent, item: IRComponent): Boolean {
        val own = value(item, "AlignSelf")
        return (if (own == null || own == "AUTO") value(container, "AlignItems") else own) in STRETCH
    }

    /**
     * One item: a declared [width], or the widths of its [floats], all [floatHeight] tall.
     * [ownHeight] is the declared height of an item without floats.
     */
    private class Item(val width: Double?, val floats: List<Double>, val floatHeight: Double, val ownHeight: Double?) {

        /** css-sizing-3 §5.1 fit-content; a declared width stays. */
        fun fit(space: Double): Double = width ?: min(floats.sum(), max(floats.maxOrNull() ?: 0.0, space))

        /** The height of the floats in rows of [space] (CSS 2.1 §9.5.1: next to each other while they fit); null: not known. */
        fun height(space: Double): Double? {
            if (floats.isEmpty()) return ownHeight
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
                    return if (plain) Item(declared, emptyList(), 0.0, px(box, "Height")) else null
                }
                val floats = box.children.orEmpty()
                if (keyword(box, "Display") !in setOf(null, "BLOCK")) return null
                // An empty box: as high as declared, and as wide as the line when it stretches.
                if (floats.isEmpty()) return px(box, "Height")
                    ?.takeIf { box.properties.all { it.type in PAINT || it.type == "Height" } }
                    ?.let { Item(null, floats = emptyList(), 0.0, it) }
                if (box.properties.any { it.type !in PAINT }) return null
                if (!floats.all(::isPlainFloat)) return null
                val widths = floats.map { px(it, "Width") ?: return null }
                val heights = floats.map { px(it, "Height") ?: return null }
                return if (heights.distinct().size == 1) Item(null, widths, heights[0], null) else null
            }

            /** A left float whose outer size is its `width` and `height`: no bands, or bands inside a border box. */
            private fun isPlainFloat(f: IRComponent): Boolean {
                val inside = keyword(f, "BoxSizing") == "BORDER_BOX" && fits(f, "Width", "Left", "Right") && fits(f, "Height", "Top", "Bottom")
                return keyword(f, "Float") == "LEFT" && f.pseudos == null && f.properties.all { p ->
                    p.type in PAINT || p.type in setOf("Float", "Width", "Height") ||
                        inside && (p.type == "BoxSizing" || p.type.startsWith("Border") || p.type.startsWith("Padding"))
                }
            }

            /** Is [size] at least the padding and the border on both [sides]? A border box is never smaller (css-sizing-3 §3.3). */
            private fun fits(f: IRComponent, size: String, vararg sides: String): Boolean {
                val bands = sides.flatMap { listOf("Padding$it", "Border${it}Width") }.filter { t -> f.properties.any { it.type == t } }
                return bands.sumOf { px(f, it) ?: return false } <= (px(f, size) ?: return false)
            }
        }
    }

    /** On the container: another box model, a turned block axis, limits. */
    private val SIZING = setOf("MinHeight", "MaxHeight", "BlockSize", "MinBlockSize", "MaxBlockSize",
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
