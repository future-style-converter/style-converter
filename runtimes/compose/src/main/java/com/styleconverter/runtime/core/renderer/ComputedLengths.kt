package com.styleconverter.runtime.core.renderer

// ── Wave 60 — em and rem lengths get their pixels once ───────────────────
// (margin-in-em-or-rem-stops-collapse, radius-in-rem-lost, image-size-in-rem-ignored)
// ── Wave 61 — of every property, and calc() too ──────────────────────────
//
// The converter sends `1.5rem`, `2em` and `calc(1em + 2px)` as they are, because only a
// runtime knows the font size they count from. A reader that did not know that gave up
// or dropped the value. Here every length of every property gets its pixels ONCE, on the
// composed tree, before anything else reads it (css-values-4 §6.1.1), in the shape the
// converter writes for the same length in px (LengthWire; text in LengthText, WrittenValue). The font
// size is ComputedFont's.
//
// The exceptions:
//  - `font-size` counts from the parent and says where it came from (FontSizeOrigin):
//    its pixels go on top, and em and % are left to the readers;
//  - `line-height` is ComputedLine's;
//  - text that is shown or names something ([SPOKEN]) is not a length;
//  - a custom property keeps its text: its em counts from the element that USES it
//    (LengthVariables);
//  - `%` and `vw` stay for the readers that know more. DynamicValueResolver runs the same
//    functions once more when the size of the page and the document's fonts are there.
//
// Twin: Renderer/ComputedLengths.swift on SwiftUI, same rules, same refusals.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.variables.CssVariableResolver
import com.styleconverter.runtime.core.variables.CssVariableScope
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal object ComputedLengths {

    /** The initial font size, and the root's (the page never re-declares it). */
    const val ROOT_PX = 16.0

    /** Properties whose text is no CSS value: words on the page, names of fonts. */
    private val SPOKEN = setOf(
        "Content", "Quotes", "FontFamily", "HyphenateCharacter", "ListStyleType", "TextEmphasisStyle", "StringSet", "BookmarkLabel",
        "GridTemplateAreas", "MarkerStart", "MarkerMid", "MarkerEnd")

    /** Properties whose bare text is an address, beside values that have lengths. */
    private val ADDRESSED = setOf("BackgroundImage", "MaskImage", "MaskBorderSource", "ClipPath")

    /** What a box hands to its children.
     *  @param isRemembered a state above may change the font: the boxes keep what they said (LengthsInForce). */
    internal class Around(val font: ComputedFont, val units: FontUnits, val container: Double? = null, val variables: Map<String, String> = emptyMap(),
        val isRemembered: Boolean = false)

    /** [root] and everything below it with pixels on its lengths; the same object when it has none. */
    fun resolved(root: IRComponent, host: FontUnits.Host = FontUnits.Host()): IRComponent = walk(root, Around(ComputedFont.ROOT, FontUnits(ROOT_PX, host = host)))

    /** @param holding declarations of the states and media blocks of [box] that hold (LengthsInForce): its lengths count
     *  from the font they give it. */
    internal fun walk(box: IRComponent, around: Around, holding: List<IRProperty> = emptyList()): IRComponent {
        val variables = if (box.variables.isNullOrEmpty()) around.variables else around.variables + box.variables
        val above = LengthText.Bases(around.font.px, around.container, around.units, variables = variables)
        /** What the lengths of [box] count from while [block], declarations of a state, win over its own. */
        fun basesIn(block: List<IRProperty>): Pair<LengthText.Bases, ComputedFont> {
            val font = around.font.of(box, above, block)
            val declared = if (block.isEmpty()) box.properties else box.properties + block
            val units = around.units.below(font.px, faceOfTag(box, font, around.font) + declared)
            val bases = above.copy(em = font.px, font = units)
            return bases.copy(font = units.below(font.px, ComputedLine.resolved(declared, bases, above))) to font
        }
        val (bases, font) = basesIn(holding)
        val lined = ComputedLine.resolved(box.properties, bases, above)
        val own = lined.map { withPixels(stepped(it, above), bases) }
        val remembers = around.isRemembered || LengthsInForce.isNeeded(box)
        val inner = if (holding.isEmpty()) own else own + holding.map { withPixels(it, bases) }
        val here = Around(font, bases.font ?: around.units, containerPx(inner) ?: around.container, variables, remembers)
        val kids = box.children?.map { walk(it, here) }
        // Most boxes have no such length: hand the same object on.
        val sameKids = kids == null || kids.indices.all { kids[it] === box.children!![it] }
        val sameProps = own.indices.all { own[it] === box.properties[it] }
        val out = if (sameKids && sameProps) box
            else box.copy(properties = if (sameProps) box.properties else own, children = if (sameKids) box.children else kids)
        val done = ComputedLengthsOfStates.resolved(out, box.properties, bases, above) { if (holding.isEmpty()) basesIn(it).first else bases }
        return if (remembers) LengthsInForce.remembering(box, done, around) else done
    }

    /** The sheet's face for the tag (HTML §15.3.4, §15.5): `code` is monospaced, a control is not. */
    private fun faceOfTag(box: IRComponent, font: ComputedFont, around: ComputedFont): List<IRProperty> =
        if (font.isMono == around.isMono || box.properties.any { it.type == "FontFamily" }) emptyList()
        else listOf(IRProperty("FontFamily", JsonArray(if (font.isMono) listOf(JsonPrimitive("monospace")) else emptyList())))

    /** The computed font size of [box], or null when it is not known here. */
    fun fontPx(box: IRComponent, inherited: Float?): Float? = ComputedFont(inherited?.toDouble()).of(box, LengthText.Bases(inherited?.toDouble())).px?.toFloat()

    /** [prop] with pixels wherever its value holds a length without them. */
    fun withPixels(prop: IRProperty, around: LengthText.Bases): IRProperty {
        if (prop.type == "FontSize") return withRemSize(prop)
        val bases = if (prop.type in OF_FONT) around.copy(share = around.em) else around
        val data = prop.data
        if (data == null || prop.type in SPOKEN) return prop
        ComputedNumbers.typed(prop, bases)?.let { return it }
        if (LengthVariables.holds(data)) return LengthVariables.resolved(prop, bases)
        val out = WrittenValue.typed(prop, bases)
            ?: if (prop.type in ADDRESSED) LengthWire.filledBesideAddresses(data, bases) else LengthWire.filled(data, bases)
        if (out === data) return prop
        // The converter names the pixels of a basis twice.
        if (prop.type == "FlexBasis") (out as? JsonObject)?.get("px")?.let {
            return IRProperty(prop.type, JsonObject(mapOf("value" to JsonObject(mapOf("px" to it)), "normalizedPixels" to it)))
        }
        return IRProperty(prop.type, out)
    }

    /** `word-spacing: 50%`, `text-underline-offset: 10%`: a percentage of the font size (css-text-4 §8.1, §8.2,
     *  css-text-decor-4 §2.3, §2.7). */
    private val OF_FONT = setOf("LetterSpacing", "WordSpacing", "TextDecorationThickness", "TextUnderlineOffset")

    /** `larger`, `smaller`, an expression and the units of the font with the pixels they come to beside the size
     *  around the element (css-fonts-4 §2.5): the tag's own size is no base. */
    fun stepped(prop: IRProperty, above: LengthText.Bases): IRProperty {
        if (prop.type != "FontSize") return prop
        val size = prop.data as? JsonObject ?: return prop
        val written = size["original"] as? JsonObject ?: return prop
        if ("px" in size) return prop
        val text = LengthWire.text(written, if (LengthWire.text(written, "type") == "relative") "keyword" else "expr")
        val px = (if (text == null) LengthText.fontUnitSize(size, above)
            else CssVariableResolver.resolve(text, CssVariableScope(above.variables))?.let { LengthText.fontSize(it, above.em, above) }) ?: return prop
        return IRProperty(prop.type, JsonObject(size + ("px" to LengthText.value(px))))
    }

    /** `font-size: 1.2rem` nests one level deeper and wants its pixels on top, like `24px`;
     *  the unit stays readable (FontSizeOrigin counts rem as absolute). */
    private fun withRemSize(prop: IRProperty): IRProperty {
        val size = prop.data as? JsonObject ?: return prop
        val outer = size["original"] as? JsonObject ?: return prop
        val written = outer["original"] as? JsonObject ?: return prop
        if ("px" in size || LengthWire.text(outer, "type") != "length" || LengthWire.text(written, "u")?.uppercase() != "REM") return prop
        val v = LengthWire.number(written, "v") ?: return prop
        return IRProperty(prop.type, JsonObject(size + ("px" to LengthText.value(v * ROOT_PX))))
    }

    private val FRAME = listOf("PaddingLeft", "PaddingRight", "BorderLeftWidth", "BorderRightWidth")

    /** What [containerPx] reads. */
    val OF_CONTAINER = FRAME + listOf("ContainerType", "Width", "InlineSize", "BoxSizing")

    /** The width that `cqw` and `cqi` count from below a box with these declarations
     *  (css-contain-3, container relative lengths), when it is written in px. */
    private fun containerPx(own: List<IRProperty>): Double? {
        fun word(type: String) = (own.lastOrNull { it.type == type }?.data as? JsonPrimitive)?.contentOrNull?.uppercase()?.replace('-', '_')
        if (word("ContainerType") !in setOf("INLINE_SIZE", "SIZE")) return null
        fun px(type: String) = (own.lastOrNull { it.type == type }?.data as? JsonObject)?.let { LengthWire.number(it, "px") }
        val width = px("Width") ?: px("InlineSize") ?: return null
        if (word("BoxSizing") != "BORDER_BOX") return width
        return (width - FRAME.sumOf { px(it) ?: 0.0 }).coerceAtLeast(0.0)
    }
}
