package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Positioned boxes of one z-level paint in document order (CSS 2.1 appendix E,
 * step 8). The page layer of the lift is above everything else, so a box that
 * comes LATER in the document but stays in its tree was painted under the lifted
 * one. Two shapes can be put right without measuring anything:
 *
 *  1. a later sibling INSIDE an absolute box, next to a lifted `fixed` one
 *     (filter-effects/backdrop-filter-fixed-clip: the filtered box must see the
 *     red one below it). The outer box is split in two roots: the box with what
 *     comes before, then the lifted box, then the box again, empty and unpainted,
 *     around the later siblings, so that its position and its clip still apply;
 *  2. a later ROOT without insets, on a page with nothing in the flow above it
 *     (backdrop-filter-edge-pixels-2). Its static position is the page corner;
 *     with that written as insets it joins the page layer, in document order.
 *
 * Everything else keeps today's order. Twin: SwiftUI PaintAfterLift.swift.
 */
object PaintAfterLift {

    fun rewrite(roots: List<IRComponent>): List<IRComponent> {
        val lifted = CanvasRootHoist.collectCanvasHoisted(roots).filter { zAuto(it) }.map { it.id }.toSet()
        if (lifted.isEmpty()) return roots
        return roots.flatMapIndexed { i, root ->
            splitAround(root, lifted) ?: listOf(atThePageCorner(root, roots.take(i), lifted))
        }
    }

    // ── 1. the split ─────────────────────────────────────────────────────────

    private fun splitAround(root: IRComponent, lifted: Set<String>): List<IRComponent>? {
        if (root.id !in lifted) return null
        // Exactly one lifted box below the root; more would need more layers.
        val path = pathTo(root, lifted) ?: return null
        val inside = path.last()
        val chain = path.dropLast(1)
        if (!chain.all(::isBareFrame) || CanvasRootHoist.collectCanvasHoisted(root.children.orEmpty(), hasPositionedAncestor = true).size != 1) return null
        // Per level, what comes after the path: positioned boxes move up a layer.
        val later = chain.mapIndexed { d, box ->
            box.children.orEmpty().dropWhile { it.id != path[d + 1].id }.drop(1)
        }
        val moved = later.flatten().filter { outOfFlow(it) }
        if (moved.isEmpty() || !moved.all(::zAuto) || !later.flatten().all { it in moved || isPlainFlow(it) }) return null
        // The frames between must stand still when their later siblings are gone.
        if (chain.drop(1).withIndex().any { (d, box) -> chain[d].children?.first()?.id != box.id }) return null
        val gone = moved.map { it.id }.toSet() + inside.id
        return listOf(without(root, gone), inside, frameAround(chain, later, moved))
    }

    /** Root to lifted box, both included; null when there is none below [box]. */
    private fun pathTo(box: IRComponent, lifted: Set<String>): List<IRComponent>? {
        for (child in box.children.orEmpty()) {
            if (child.id in lifted) return listOf(box, child)
            pathTo(child, lifted)?.let { return listOf(box) + it }
        }
        return null
    }

    /** An out-of-flow box of a known size that carries nothing but its place, its clip and a background. */
    private fun isBareFrame(c: IRComponent): Boolean =
        outOfFlow(c) && c._text.isNullOrEmpty() && c.pseudos == null && c.selectors.isEmpty() && c.media.isEmpty() &&
            hasPx(c, "Width") && hasPx(c, "Height") &&
            c.properties.all { it.type in FRAME || it.type.startsWith("Background") }

    private val FRAME = setOf("Position", "Top", "Right", "Bottom", "Left", "Width", "Height",
        "OverflowX", "OverflowY", "BoxSizing")

    /** Flow content below the lifted box in paint order too: nothing in it is positioned or stacked. */
    internal fun isPlainFlow(c: IRComponent): Boolean =
        c.properties.none { it.type in STACKED } && c.children.orEmpty().all(::isPlainFlow)

    private val STACKED = setOf("Position", "Opacity", "Transform", "Translate", "Rotate", "Scale", "Filter",
        "BackdropFilter", "MixBlendMode", "ClipPath", "MaskImage", "Isolation", "WillChange", "Perspective")

    private fun without(c: IRComponent, ids: Set<String>): IRComponent {
        val kids = c.children.orEmpty().filterNot { it.id in ids }.map { without(it, ids) }
        return c.copy(children = kids.ifEmpty { null })
    }

    /** The chain once more, unpainted, holding only the [moved] boxes. A new id: the first copy keeps the old one. */
    private fun frameAround(chain: List<IRComponent>, later: List<List<IRComponent>>, moved: List<IRComponent>): IRComponent {
        var inner: IRComponent? = null
        for (d in chain.indices.reversed()) {
            val kids = listOfNotNull(inner) + later[d].filter { it in moved }
            if (kids.isEmpty()) continue
            inner = chain[d].copy(id = chain[d].id + "#later", isMade = true, children = kids,
                properties = chain[d].properties.filter { it.type in FRAME })
        }
        return requireNotNull(inner) { "splitAround checked that a box moves" }
    }

    // ── 2. the page corner ───────────────────────────────────────────────────

    private fun atThePageCorner(root: IRComponent, before: List<IRComponent>, lifted: Set<String>): IRComponent {
        if (!CanvasRootHoist.rendersInFlowAsStaticPosition(root.properties, hasPositionedAncestor = false)) return root
        if (!zAuto(root) || before.none { it.id in lifted }) return root
        if (!before.all { outOfFlow(it) || isEmptyBody(it) }) return root
        fun zero(type: String) = IRProperty(type, JsonObject(mapOf("px" to JsonPrimitive(0))))
        return root.copy(properties = root.properties + zero("Top") + zero("Left"))
    }

    /** The body's own component when it takes no room: no size, and no margin, border or padding but 0. */
    private fun isEmptyBody(c: IRComponent): Boolean =
        c.role == "body-root" && c.children.isNullOrEmpty() && c._text.isNullOrEmpty() && c.pseudos == null &&
            c.properties.none { it.type in SIZES } &&
            c.properties.filter { it.type.startsWith("Margin") || it.type.startsWith("Padding") || it.type.endsWith("Width") }
                .all { (it.data as? JsonObject)?.let { d -> ValueExtractors.extractDp(d)?.value } == 0f }

    private val SIZES = setOf("Height", "MinHeight", "BlockSize", "MinBlockSize", "WritingMode", "Direction")

    // ── reading the wire ─────────────────────────────────────────────────────

    private fun outOfFlow(c: IRComponent) = keyword(c, "Position") in setOf("ABSOLUTE", "FIXED")

    private fun zAuto(c: IRComponent) = c.properties.none { it.type == "ZIndex" }

    private fun hasPx(c: IRComponent, type: String) =
        (c.properties.lastOrNull { it.type == type }?.data as? JsonObject)?.containsKey("px") == true

    private fun keyword(c: IRComponent, type: String): String? =
        (c.properties.lastOrNull { it.type == type }?.data as? JsonPrimitive)?.contentOrNull?.uppercase()
}
