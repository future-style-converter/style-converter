package com.styleconverter.runtime.typography.inline

// Wave 59 (lane L4) — an inline box with edges and nothing on its line, alone in its block. CSS 2.1 §9.4.2: a padding, a
// border or a margin makes a line box; Chrome takes only the edges ALONG the line (left, right), and so does this file.
// §10.6.1 and §10.8.1: the line is as high as `line-height` and the vertical edges move nothing. It was drawn as a block:
// filter-effects/backdrop-filter-backdrop-root-clip-path-2 (`display: inline; padding: 100px`, only an absolute child) made
// its parent 400 px high where Chrome has 220, and was as wide as the parent.
//
// The box becomes a block of the content area with zero content width, pulled over the line's edges by negative margins,
// inside a block that keeps those margins to itself. With edges above and below alone there is no line: the box paints
// nothing, and only what is taken out of the flow inside it stays.
// Twin of iOS StyleEngine/typography/inline/EmptyInlineBox.swift. LoneInlineBox does the same for a box with text.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.layout.position.InlineTagShrinkToFit
import com.styleconverter.runtime.typography.LineHeightNormal
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlin.math.floor

internal object EmptyInlineBox {

    /** Tags that draw something of their own without text or children. */
    private val REPLACED = setOf("img", "input", "button", "select", "textarea", "video", "canvas", "svg", "iframe", "object", "br", "wbr")

    /** Has no effect on an inline box (§10.3.1, §10.6.1, §8.3), or is replaced by the numbers below. */
    private val DROPPED = setOf(
        "Display", "Width", "Height", "MinWidth", "MinHeight", "MaxWidth", "MaxHeight", "BoxSizing", "MarginTop", "MarginBottom",
    )

    private val HOLDING = setOf(
        "Transform", "Translate", "Rotate", "Scale", "Perspective", "WillChange", "Contain", "Opacity", "ClipPath",
        "MaskImage", "Filter", "BackdropFilter", "MixBlendMode",
    )

    /** What a box without a line does not paint or take up. */
    private val INK = listOf("Padding", "Border", "Background", "Outline", "BoxShadow")

    /**
     * [parent] with its only child, such a box, as a block; the same instance for every other parent.
     * [toPage]: is this absolute box drawn over the page and not here (CanvasRootHoist)?
     */
    fun resolve(
        parent: IRComponent, inherited: List<IRProperty>, face: LoneInlineBox.Face = LoneInlineBox.REGISTERED,
        toPage: (IRComponent) -> Boolean = { false },
    ): IRComponent {
        val c = parent.children?.singleOrNull() ?: return parent
        if (!parent._text.isNullOrEmpty() || !c._text.isNullOrEmpty() || c._tag in REPLACED || c.pseudos != null) return parent
        if (!InlineTagShrinkToFit.isInlineLevel(c) || leavesFlow(c) || !c.children.orEmpty().all { leavesFlow(it) }) return parent
        val display = LineBoxChildMetrics.keyword(parent.properties, "Display")
        if (display != null && display !in setOf("block", "flow_root", "list_item")) return parent   // no line boxes
        val box = boxed(c, inherited.filter { i -> parent.properties.none { it.type == i.type } } + parent.properties, face, toPage) ?: return parent
        return parent.copy(children = listOf(box))
    }

    private fun boxed(c: IRComponent, down: List<IRProperty>, face: LoneInlineBox.Face, toPage: (IRComponent) -> Boolean): IRComponent? {
        val style = down.filter { i -> c.properties.none { it.type == i.type } } + c.properties
        if (LineHeightNormal.isDeclaredNormal(style)) return null
        fun edge(side: String): Float? = listOf("Padding$side", "Border${side}Width").map { type ->
            val d = c.properties.lastOrNull { it.type == type }?.data ?: return@map 0f
            ValueExtractors.extractDp(d)?.value ?: return null
        }.sum()
        val top = edge("Top") ?: return null
        val bottom = edge("Bottom") ?: return null
        val along = (edge("Left") ?: return null) + (edge("Right") ?: return null)
        if (along <= 0f && !hasMargin(c, "Left") && !hasMargin(c, "Right")) {
            // No line. A block without any edge is empty as it is.
            return if (top + bottom > 0f) withoutLine(c) else null
        }
        val strutFont = ClampReads.fontPx(down, 16f) ?: return null
        val font = ClampReads.fontPx(c.properties, strutFont) ?: return null
        val root = LineBoxRootMetrics(font, font, null, null, null)
        val line = LineBoxChildMetrics.lineBoxPx(style, font, root) ?: return null
        // The line is never lower than the parent's own style asks for (the strut); a lower box is not placed here.
        if (line < (LineBoxChildMetrics.lineBoxPx(down, strutFont, root.copy(fontSizePx = strutFont)) ?: return null)) return null
        val area = face.measure(style, font)?.first ?: return null
        // §10.8.1: half the leading above, Blink floors it.
        val half = floor((line - area) / 2f)
        val block = IRProperty("Display", JsonPrimitive("BLOCK"))
        val inner = c.copy(slot = null, properties = c.properties.filterNot { it.type in DROPPED } + listOf(
            block, px("Width", 0f), px("Height", area), px("MarginTop", half - top), px("MarginBottom", line - area - half - bottom),
        ))
        // The margins move the box, not what is placed elsewhere: absolute children it does not hold go before it,
        // where the line starts, with what they inherit from it.
        val (lifted, kept) = c.children.orEmpty().partition { !holdsChildren(c) && isAbsolute(it) }
        val handed = if (lifted.isEmpty()) emptyList()
            else c.properties.filter { it.type in ComponentRenderer.INHERITED_PROPERTY_TYPES }
        return IRComponent(
            id = c.id + "-line", name = c.name + "-line", slot = c.slot,
            children = if (lifted.isEmpty()) listOf(inner) else lifted.map { if (toPage(it)) it else overTheLine(it) } + inner.copy(children = kept.ifEmpty { null }),
            properties = listOf(IRProperty("Display", JsonPrimitive("FLOW_ROOT"))) + handed, isMade = true,
        )
    }

    /** The place of a box that made no line: nothing high, nothing wide, no ink. */
    private fun withoutLine(c: IRComponent): IRComponent = c.copy(
        properties = c.properties.filterNot { p -> p.type in DROPPED || INK.any { p.type.startsWith(it) } } +
            listOf(IRProperty("Display", JsonPrimitive("BLOCK")), px("Width", 0f), px("Height", 0f)),
    )

    /** Is there a margin on that side? Its length does not matter; `auto` is 0 on an inline box (§10.3.1). */
    private fun hasMargin(c: IRComponent, side: String): Boolean {
        val data = c.properties.lastOrNull { it.type == "Margin$side" }?.data ?: return false
        val length = ValueExtractors.extractDp(data)?.value
        return if (length != null) length != 0f else LineBoxChildMetrics.keyword(c.properties, "Margin$side") != "auto"
    }

    private fun px(type: String, v: Float) = IRProperty(type, buildJsonObject { put("px", JsonPrimitive(v)) })

    /** Is the box the containing block of its absolute children, or drawn as one picture with them? */
    private fun holdsChildren(c: IRComponent): Boolean =
        (LineBoxChildMetrics.keyword(c.properties, "Position") ?: "static") != "static" || c.properties.any { it.type in HOLDING }

    /**
     * [c] in a positioned box of its own at the start of the line. A block gives an absolute child a line of its
     * height unless it is positioned itself; this one has nothing else in it and is 0 high (OutOfFlowOnlyBox).
     * It is painted over the block (Appendix E step 8), though it stands before it; the order counts in here alone.
     */
    private fun overTheLine(c: IRComponent): IRComponent = IRComponent(
        id = c.id + "-place", name = c.name + "-place", children = listOf(c), isMade = true,
        properties = listOf(
            IRProperty("Display", JsonPrimitive("BLOCK")), IRProperty("Position", JsonPrimitive("RELATIVE")),
            c.properties.lastOrNull { it.type == "ZIndex" } ?: IRProperty("ZIndex", buildJsonObject { put("value", JsonPrimitive(1)) }),
        ),
    )

    private fun isAbsolute(c: IRComponent): Boolean =
        LineBoxChildMetrics.keyword(c.properties, "Position") in setOf("absolute", "fixed")

    private fun leavesFlow(c: IRComponent): Boolean =
        isAbsolute(c) ||
            (LineBoxChildMetrics.keyword(c.properties, "Float") ?: "none") != "none"
}
