package com.styleconverter.runtime.core.renderer

// ── Wave 61 — what ComputedLengths had to leave on the composed tree ─────
//
// Once the box is drawn: `vw` and the like in every place a length stands, also inside
// calc(), and the units of a font that a file of the document brought. The same functions
// run again on the merged declarations, now with the size of the page and the registered
// fonts.
//
// `lh` on `line-height` itself is the parent's and is not known here; it stays.
//
// Twin: Renderer/LateLengths.swift on SwiftUI.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.variables.DynamicValueResolver
import com.styleconverter.runtime.spacing.UaBlockMarginFontBasis
import com.styleconverter.runtime.typography.MonospaceUAFontSize
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal object LateLengths {

    /** [properties], inherited ones too, with pixels wherever they are known now; the same list when nothing waits. */
    fun resolved(properties: List<IRProperty>, variables: Map<String, String>, ctx: DynamicValueResolver.Context): List<IRProperty> {
        if (properties.none { isOpen(it.data) }) return properties
        val host = FontUnits.Host(ctx.isPage, fontFiles = null)
        val inherited = ctx.parentFontSizePx.toDouble()
        val above = LengthText.Bases(inherited, font = FontUnits(inherited, properties, host),
            page = ctx.viewportWidthPx.toDouble() to ctx.viewportHeightPx.toDouble(), variables = variables)
        val sized = properties.map { ComputedLengths.stepped(it, above) }
        // `font-family: monospace` alone is 13px, as TypographyExtractor paints it.
        val em = MonospaceUAFontSize.resolveSp(sized)?.toDouble() ?: UaBlockMarginFontBasis.ownFontSizePx(sized, inherited.toFloat())?.takeIf { it.isFinite() }?.toDouble() ?: inherited
        val lined = ComputedLine.resolved(sized, above.copy(em = em, font = FontUnits(em, sized, host)), above)
        val bases = above.copy(em = em, font = FontUnits(em, lined, host))
        val out = lined.map { if (isOpen(it.data)) ComputedLengths.withPixels(it, bases) else it }
        return if (out.indices.all { out[it] === properties[it] }) properties else out
    }

    private val INSETS = setOf("Top", "Right", "Bottom", "Left", "InsetBlockStart", "InsetBlockEnd", "InsetInlineStart", "InsetInlineEnd")
    private val FONT_UNITS = setOf("CH", "EX", "CAP", "IC", "LH")

    /** [child] with pixels on the insets (css-position-3 §3) in units of its font, for the slot of an absolute box, which
     *  reads the declarations before the child resolves them. The same instance when it has none. */
    fun withReadableInsets(child: IRComponent, inherited: List<IRProperty>, isPage: Boolean): IRComponent {
        fun waits(p: IRProperty) = p.type in INSETS && ((p.data as? JsonObject)?.get("original") as? JsonObject)?.let { LengthWire.text(it, "u")?.uppercase() } in FONT_UNITS
        if (child.properties.none(::waits)) return child
        val size = DynamicValueResolver.fontSizePxOf(inherited) ?: DynamicValueResolver.DEFAULT_FONT_SIZE_PX
        val merged = ComponentRenderer.mergeInherited(child.properties, inherited)
        val known = resolved(merged, emptyMap(), DynamicValueResolver.Context(parentFontSizePx = size, isPage = isPage)).associateBy { it.type }
        return child.copy(properties = child.properties.map { if (waits(it)) known[it.type] ?: it else it })
    }

    /** [roots] of a page once more, when its font files are registered: a parent reads the `flex-basis` and the margins
     *  of its children before they resolve them. The same list when nothing waits. */
    fun page(roots: List<IRComponent>): List<IRComponent> =
        if (roots.none(::waitsForFont)) roots else roots.map { ComputedLengths.resolved(it, FontUnits.Host(isPage = true, fontFiles = null)) }

    private fun waitsForFont(box: IRComponent): Boolean = box.properties.any { countsFromFont(it.data) } || box.children.orEmpty().any(::waitsForFont)

    private fun countsFromFont(data: JsonElement?): Boolean = when (data) {
        null, JsonNull -> false
        is JsonPrimitive -> data.isString && '(' in data.content && FONT_UNIT.containsMatchIn(data.content)
        is JsonArray -> data.any(::countsFromFont)
        is JsonObject -> "px" !in data && (data["original"] as? JsonObject)?.let { LengthWire.text(it, "u") } in FONT_UNITS || data.values.any(::countsFromFont)
    }

    private val FONT_UNIT = Regex("[0-9.](ch|ex|cap|ic|lh)(?![a-z0-9_-])", RegexOption.IGNORE_CASE)

    /** Could there be a length without pixels in it? Asked for every property of every box that is drawn. */
    private fun isOpen(data: JsonElement?): Boolean = when (data) {
        null, JsonNull -> false
        is JsonPrimitive -> data.isString && '(' in data.content
        is JsonArray -> data.any(::isOpen)
        is JsonObject -> {
            val written = data["original"] as? JsonObject
            when {
                "srgb" in data -> false
                "px" !in data && written != null && "v" in written && LengthWire.text(written, "u") != "PERCENT" -> true
                else -> data.values.any(::isOpen)
            }
        }
    }
}
