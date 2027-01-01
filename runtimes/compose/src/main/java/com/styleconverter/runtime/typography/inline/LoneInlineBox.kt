package com.styleconverter.runtime.typography.inline

// Wave 58 (lane L11, U5) — an inline element that is alone on its line. CSS 2.1 §10.6.1 and §10.8.1: its background and
// borders are painted around the CONTENT AREA (the font's ascent and descent), while the line is as high as its
// `line-height`; vertical edges of an inline box move nothing. Where the paragraph fold refuses the line, the element is
// drawn as a block of its own, and that block was painted `line-height` high (css-pseudo/first-line-line-height-001: a
// band of 80 px instead of 47) with its borders added to the line (css-color/currentcolor-003).
//
// The element is put into a block that carries the rest of the line above and below it, and its own line-height becomes
// the content area. Only for text that surely fits one line: every other case is left alone.
// Twin of iOS StyleEngine/typography/inline/LoneInlineBox.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.ir.IRRun
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.layout.position.InlineTagShrinkToFit
import com.styleconverter.runtime.spacing.ChUnitMetrics
import com.styleconverter.runtime.typography.LineHeightNormal
import com.styleconverter.runtime.typography.MonospaceUAFontSize
import com.styleconverter.runtime.typography.TypographyExtractor
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlin.math.floor

internal object LoneInlineBox {

    /** Content area and widest character of a face, px; null when the platform cannot say. */
    fun interface Face { fun measure(style: List<IRProperty>, fontPx: Float): Pair<Float, Float>? }

    /** The registered face: Blink's rounded ascent + descent; a monospace cell, else a bound no glyph passes. */
    internal val REGISTERED = Face { style, fontPx ->
        val family = TypographyExtractor.extractTypographyConfig(style.map { it.type to it.data }).fontFamily
        val area = ChUnitMetrics.measure(family, fontPx, inlineAxisUpright = true)
        val cell = if (ClampReads.isMono(style)) ChUnitMetrics.measure(family, fontPx) else fontPx * 1.15f
        if (area == null || cell == null) null else area to cell
    }

    /** [parent] with every such child boxed; the same instance when there is none. */
    fun resolve(parent: IRComponent, inherited: List<IRProperty>, containingWidthPx: Float?, face: Face = REGISTERED): IRComponent {
        val kids = parent.children ?: return parent
        if (kids.none { it._text != null && it.children.isNullOrEmpty() && InlineTagShrinkToFit.isInlineLevel(it) }) return parent
        val display = LineBoxChildMetrics.keyword(parent.properties, "Display")
        if (display != null && display !in setOf("block", "flow_root", "list_item")) return parent   // no line boxes
        val plan = InlineRunPlan.resolve(parent.runs, kids)
        val pieces = when {
            plan == null -> if (parent._text.isNullOrEmpty()) kids.indices.map { InlineRunPlan.Entry.Child(it) } else return parent
            plan.unreferenced.isNotEmpty() -> return parent
            else -> plan.entries
        }
        // Lines the paragraph fold takes are drawn there.
        if (plan != null && InlineRunFold.fold(plan.entries, kids, parent.properties, parent.lang) is InlineRunFold.Outcome.Folded) return parent
        val down = merged(inherited, parent.properties)
        val declared = parent.properties.lastOrNull { it.type == "Width" }?.data
        val width = if (declared != null) ValueExtractors.extractDp(declared)?.value
            else containingWidthPx?.let { w -> ClampReads.inlineBands(parent.properties)?.let { w - it } }
        if (width == null) return parent
        val out = kids.toMutableList()
        pieces.forEachIndexed { i, piece ->
            val at = (piece as? InlineRunPlan.Entry.Child)?.index ?: return@forEachIndexed
            if (endsLine(pieces.getOrNull(i - 1), kids) && endsLine(pieces.getOrNull(i + 1), kids))
                boxed(kids[at], down, width, face)?.let { out[at] = it }
        }
        return if (out.indices.any { out[it] !== kids[it] }) parent.copy(children = out) else parent
    }

    /** Is there no more of this line on that side: an edge of the block, a break, or a block-level box? */
    private fun endsLine(p: InlineRunPlan.Entry?, kids: List<IRComponent>): Boolean = when (p) {
        null -> true
        is InlineRunPlan.Entry.Text -> false
        is InlineRunPlan.Entry.Child -> kids[p.index].let { it._tag == "br" || it.role == "line-break" || !ClampReads.isInline(it) }
    }

    private fun boxed(c: IRComponent, inherited: List<IRProperty>, widthPx: Float, face: Face): IRComponent? {
        val text = c._text ?: return null
        val style = merged(inherited, c.properties)
        if (!InlineTagShrinkToFit.hugs(c, style, verticalWritingMode = false) || '\n' in text) return null
        if (c.selectors.isNotEmpty() || c.media.isNotEmpty() || c.pseudos != null) return null
        if (c.properties.any { it.type in ClampReads.UNCOUNTED && !ClampReads.inert(it) } || LineHeightNormal.isDeclaredNormal(style)) return null
        val font = ClampReads.fontPx(c.properties, ClampReads.fontPx(inherited, 0f)?.takeIf { it > 0f }
            ?: MonospaceUAFontSize.resolveSp(style) ?: 16f) ?: return null
        val (area, cell) = face.measure(style, font) ?: return null
        val sides = ClampReads.inlineBands(c.properties) ?: return null
        if (text.length * cell + sides > widthPx) return paragraph(c, inherited)
        val root = LineBoxRootMetrics(font, font, null, null, null)
        val line = LineBoxChildMetrics.lineBoxPx(style, font, root) ?: return null
        // The parent's own text style is on every line too (the strut): a higher one would decide the line.
        val strutFont = ClampReads.fontPx(inherited, 16f) ?: return null
        val strut = LineBoxChildMetrics.lineBoxPx(inherited, strutFont, root.copy(fontSizePx = strutFont)) ?: return null
        if (line < strut) return null
        fun edge(side: String): Float? = listOf("Padding$side", "Border${side}Width").map { type ->
            val d = c.properties.lastOrNull { it.type == type }?.data ?: return@map 0f
            ValueExtractors.extractDp(d)?.value ?: return null
        }.sum()
        // §10.8.1: half the leading above, Blink floors it; the box's own edges reach into it.
        val half = floor((line - area) / 2f)
        val above = half - (edge("Top") ?: return null)
        val below = line - area - half - (edge("Bottom") ?: return null)
        if (above < 0f || below < 0f) return paragraph(c, inherited)
        if (above == 0f && below == 0f) return null                                        // fills its line
        fun px(type: String, v: Float) = IRProperty(type, buildJsonObject { put("px", JsonPrimitive(v)) })
        val drop = setOf("LineHeight", "MarginTop", "MarginBottom", "MarginBlockStart", "MarginBlockEnd")
        val inner = c.copy(properties = c.properties.filterNot { it.type in drop } + px("LineHeight", area))
        return IRComponent(
            id = c.id, name = c.name, slot = c.slot, children = listOf(inner.copy(slot = null)),
            properties = listOf(IRProperty("Display", JsonPrimitive("BLOCK")), px("PaddingTop", above), px("PaddingBottom", below)),
        )
    }

    /**
     * Wave 59 (lane L3): a box that needs several lines, or reaches over its one line, cannot be a block: it
     * becomes the one member of an anonymous paragraph (§9.2.1.1) and MemberBox paints it, line by line
     * (css-text/hanging-punctuation/hanging-punctuation-inline-bound-001 was one solid block behind four lines).
     */
    private fun paragraph(c: IRComponent, inherited: List<IRProperty>): IRComponent? {
        if (c.properties.none { it.type.startsWith("Padding") || it.type.startsWith("Border") && it.type.endsWith("Style") }) return null
        val block = IRComponent(
            id = c.id + "-line", name = c.name + "-line", slot = c.slot, lang = c.lang, children = listOf(c.copy(slot = null)),
            runs = listOf(IRRun(child = c.name)), properties = listOf(IRProperty("Display", JsonPrimitive("BLOCK"))), isMade = true,
        )
        val folded = InlineRunFold.fold(listOf(InlineRunPlan.Entry.Child(0)), block.children!!, merged(inherited, block.properties), c.lang)
        return block.takeIf { (folded as? InlineRunFold.Outcome.Folded)?.boxes?.isNotEmpty() == true }
    }

    /** What an element with [own] declarations hands down or uses. */
    private fun merged(inherited: List<IRProperty>, own: List<IRProperty>) =
        inherited.filter { i -> own.none { it.type == i.type } } + own
}
