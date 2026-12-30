package com.styleconverter.runtime.typography.inline

// Wave 58 (lane L11, U4) — what ClampCut reads off an element of a clamped block. A value of a shape that is not read
// here is refused (ClampRefused), never guessed. Twin of iOS StyleEngine/typography/inline/ClampReads.swift.

import com.styleconverter.runtime.typography.FontSizeOrigin
import com.styleconverter.runtime.core.renderer.LengthText
import com.styleconverter.runtime.core.renderer.FontUnits
import com.styleconverter.runtime.core.renderer.ComputedFont
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.layout.position.InlineTagShrinkToFit
import com.styleconverter.runtime.typography.MonospaceUAFontSize
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull

/** The lines of a clamped element cannot be proven: it keeps the height cap. */
internal class ClampRefused(reason: String) : Exception(reason)

internal object ClampReads {

    /** Declarations that move glyphs or lines in a way the count does not know. */
    val UNCOUNTED = setOf("LetterSpacing", "WordSpacing", "TextIndent", "TextTransform", "WritingMode", "Float",
        "ColumnCount", "ColumnWidth", "TabSize", "MaxLines", "Position", "Transform", "Zoom")
    val WORD_BREAKING = setOf("WordBreak", "OverflowWrap", "LineBreak", "Hyphens")

    /** Elements without a font size, a content or a layout of their own in the UA sheet. */
    val PLAIN_TAGS = setOf("div", "p", "section", "article", "main", "span", "a", "b", "i", "em", "strong", "u", "s", "mark")
    private val INERT = setOf("normal", "none", "static", "relative", "horizontal-tb", "auto")

    fun inert(p: IRProperty): Boolean = ValueExtractors.extractDp(p.data)?.value == 0f ||
        ValueExtractors.extractKeyword(p.data)?.lowercase()?.replace('_', '-') in INERT

    /** A block of lines, or an inline text; anything else has a layout of its own. */
    fun guard(c: IRComponent) {
        val display = LineBoxChildMetrics.keyword(c.properties, "Display")
        if (display !in setOf(null, "block", "flow_root", "inline", "inline_block", "list_item")) throw ClampRefused("display: $display")
        if (c.pseudos != null || c.markerText != null) throw ClampRefused("generated content")
        if (ComponentRenderer.isOutOfFlowChild(c.properties)) throw ClampRefused("a positioned box")
        c.properties.forEach { if (it.type in UNCOUNTED && !inert(it)) throw ClampRefused(it.type) }
    }

    fun isBreak(c: IRComponent) = c._tag == "br" || c.role == "line-break"

    fun isInline(c: IRComponent) = isBreak(c) || c._tag == "wbr" ||
        InlineTagShrinkToFit.isInlineLevel(c) || LineBoxChildMetrics.keyword(c.properties, "Display") == "inline_block"

    /** Text and children in document order; a list that does not name every child is not provable. */
    fun piecesOf(c: IRComponent): List<InlineRunPlan.Entry> {
        val kids = c.children.orEmpty()
        val plan = InlineRunPlan.resolve(c.runs, kids)
        if (plan != null) return if (plan.unreferenced.isEmpty()) plan.entries else throw ClampRefused("a child without a place")
        return listOfNotNull(c._text?.takeIf { it.isNotEmpty() }?.let { InlineRunPlan.Entry.Text(it) }) +
            kids.indices.map { InlineRunPlan.Entry.Child(it) }
    }

    fun keywordOf(p: List<IRProperty>, type: String): String? = LineBoxChildMetrics.keyword(p, type)?.replace('_', '-')

    fun isMono(p: List<IRProperty>) = MonospaceUAFontSize.appliesToFamily(p.lastOrNull { it.type == "FontFamily" }?.data)

    /** px, or em of the parent's size; null for a shape not read here. No declaration: the parent's size. */
    fun fontPx(p: List<IRProperty>, parentPx: Float): Float? {
        val data = p.lastOrNull { it.type == "FontSize" }?.data ?: return parentPx
        ValueExtractors.extractDp(data)?.let { return it.value }
        return unit(data, "EM")?.let { it * parentPx }
    }

    /**
     * `continue: collapse; max-height: 3lh` (css-overflow-4 §5.2) hides the lines that do not fit into the box: here the
     * third is the last. Only for a leaf with whole lines of its own line-height.
     */
    fun collapsedLines(c: IRComponent, inherited: List<IRProperty>): Int? {
        val p = c.properties
        if (keywordOf(p, "Continue") != "collapse") return null
        if (!c.children.isNullOrEmpty() || p.any { it.type == "BoxSizing" || it.type == "BlockEllipsis" }) return null
        val lines = count(p.lastOrNull { it.type == "MaxHeight" }?.data, "LH", c, inherited) ?: return null
        return Math.round(lines).takeIf { kotlin.math.abs(lines - it) < 0.001f }
    }

    fun isBorderBox(p: List<IRProperty>): Boolean = keywordOf(p, "BoxSizing")?.replace('_', '-') == "border-box"

    /** How many of the font's unit [name] a length holds: ComputedLengths has made pixels of `38.1ch` (wave 61). */
    fun count(data: JsonElement?, name: String, c: IRComponent, inherited: List<IRProperty>): Float? {
        unit(data, name)?.let { return it }
        val px = ValueExtractors.extractDp(data)?.value ?: return null
        val around = fontPx(inherited, 16f)?.toDouble() ?: return null
        val above = ComputedFont(around, FontSizeOrigin.isAbsolute(inherited.lastOrNull { it.type == "FontSize" }?.data), isMono(inherited))
        val units = FontUnits(around, inherited, FontUnits.Host(isPage = true, fontFiles = null)).below(above.of(c, LengthText.Bases(around)).px, c.properties)
        return units.pixelsPer(name.lowercase())?.takeIf { it > 0 }?.let { (px / it).toFloat() }
    }

    /** The number of a `{…{"v": 1.5, "u": "EM"}}` length in [name] units. */
    fun unit(data: JsonElement?, name: String): Float? {
        var o = data as? JsonObject ?: return null
        while (o["original"] is JsonObject) o = o["original"] as JsonObject
        if ((o["u"] as? JsonPrimitive)?.contentOrNull != name) return null
        return (o["v"] as? JsonPrimitive)?.floatOrNull
    }

    /** Left and right padding, border and margin in px; null when one is of unknown length. */
    fun inlineBands(p: List<IRProperty>): Float? = listOf("PaddingLeft", "PaddingRight", "BorderLeftWidth",
        "BorderRightWidth", "MarginLeft", "MarginRight").sumOf { type ->
        val d = p.lastOrNull { it.type == type }?.data ?: return@sumOf 0.0
        (ValueExtractors.extractDp(d)?.value ?: return null).toDouble()
    }.toFloat()
}
