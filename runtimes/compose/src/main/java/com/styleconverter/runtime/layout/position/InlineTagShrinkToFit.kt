// layout/position — wave 56 (lane L15, unit U1): a painted INLINE box is as
// wide as its text, never as wide as the page.
//
// THE DEFECT. The composed-WPT block fill (`blockFlowWidth`) emulates CSS 2.1
// §10.3.3, a rule for BLOCK-LEVEL boxes, but only atomic inlines opted out
// (AtomicInlineShrinkToFit). A plain `<span>green</span>` with a background
// therefore painted a bar across the whole 358px canvas where Chrome paints
// the word (css-values/attr-style-sharing-1 and -3 on both natives;
// css-pseudo/first-line-inherited-with-transition on Android, which also
// filled boxes that DECLARE `display: inline`).
//
// THE RULE. CSS 2.1 §10.3.1: width does not apply to an inline box; its
// background covers its own line content. The renderer models such a box as a
// small block, so the faithful width is wrap-content.
//
// THE GATE is about paint: the width of a box with no ink is invisible, and
// many frozen captures route through those boxes, so only a box whose own
// background or border can be SEEN is claimed. It must also be a text leaf
// (own glyphs, no children but `<br>`): a box around other boxes keeps the
// frozen fill, because its children resolve their widths against it.
//
// Twin: InlineTagShrinkToFit.swift (same gate, same answers).
package com.styleconverter.runtime.layout.position

// The decoded component: tag, text, children and declared properties.
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
// Shared keyword reader — both live wire shapes (bare string / {keyword}).
import com.styleconverter.runtime.core.types.ValueExtractors
// The fold that merges a box's inline members into one paragraph.
import com.styleconverter.runtime.typography.inline.InlineRunFold
// The runs list it reads.
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull

object InlineTagShrinkToFit {

    /** Phrasing elements the HTML UA sheet leaves at `display: inline`
     *  (html §15.3.4). Block tags and replaced/widget tags are absent. */
    private val INLINE_TAGS = setOf(
        "span", "a", "b", "i", "em", "strong", "u", "s", "small", "code", "kbd",
        "samp", "var", "cite", "dfn", "abbr", "q", "mark", "time", "data",
        "sub", "sup", "bdi", "bdo", "label", "ins", "del", "font",
    )

    /** The four physical sides, for the border walk below. */
    private val SIDES = listOf("Top", "Right", "Bottom", "Left")

    /**
     * True when [component] is a painted inline text leaf, whose used width
     * is its text.
     *
     * @param effective the inheritance-merged property list the renderer
     *   already holds (`text-align` and `direction` arrive from ancestors).
     * @param verticalWritingMode vertical flows keep their frozen geometry —
     *   the inline axis is the height there, which this width gate is not
     *   about.
     */
    fun hugs(
        component: IRComponent,
        effective: List<IRProperty>,
        verticalWritingMode: Boolean,
    ): Boolean {
        if (verticalWritingMode) return false
        if (!isInlineLevel(component)) return false
        // Own glyphs are what gives the box a width. Only the collapsible
        // ASCII spaces count as empty (css-text-3 §4.1.1): a no-break space
        // is a glyph with an advance and paints its background.
        if (component._text.orEmpty().all { it in " \t\n\r" }) return false
        return hasVisibleInk(component.properties) && startsAtLineStart(effective) &&
            flowsAsText(component)
    }

    /**
     * Is the box's whole content one run of text? A forced break only splits
     * lines. Wave 57 (L4 U4): inline members the fold merges into the paragraph
     * are text too (css-cascade/scope-visited: a painted link around a span
     * filled the page). Any other child is a box whose own width was resolved
     * against this one (banner).
     */
    private fun flowsAsText(component: IRComponent): Boolean {
        val kids = component.children.orEmpty()
        if (kids.all { it._tag == "br" }) return true
        val plan = InlineRunPlan.resolve(component.runs, kids) ?: return false
        // A child the runs do not name is drawn as a box of its own.
        return plan.unreferenced.isEmpty() && InlineRunFold.fold(
            entries = plan.entries, children = kids,
            hostProperties = component.properties, hostEffectiveLang = component.lang,
        ) is InlineRunFold.Outcome.Folded
    }

    /** Inline by declaration (`display: inline`), or by tag when the wire
     *  declares no display at all. Also read by VerticalInlineBox. */
    internal fun isInlineLevel(component: IRComponent): Boolean {
        // A `display` value the converter could not map rides as Generic
        // (display-flow-root-list-item-001's `flow-root list-item`): the
        // author DID set a display, so the tag default must not be assumed.
        if (component.properties.any { it.type == "Generic" && isDisplayFallback(it.data) }) return false
        return when (AtomicInlineShrinkToFit.declaredDisplay(component.properties)) {
            "INLINE" -> true
            null -> component._tag in INLINE_TAGS
            // Any other declared display (block, flex, …) is not inline.
            else -> false
        }
    }

    /** `{"propertyName": "display", …}` — an unmapped display declaration. */
    private fun isDisplayFallback(data: JsonElement): Boolean =
        ((data as? JsonObject)?.get("propertyName") as? JsonPrimitive)?.contentOrNull == "display"

    /** A background or a border side of the box's own that puts ink down. */
    private fun hasVisibleInk(properties: List<IRProperty>): Boolean {
        // Last declaration wins, the order the cascade leaves in the list.
        fun last(type: String): JsonElement? = properties.lastOrNull { it.type == type }?.data
        // An image layer (gradient, url) paints over the box.
        if (last("BackgroundImage") != null) return true
        // Only a RESOLVED colour with alpha counts: `unset` paints nothing.
        if (last("BackgroundColor")?.let { (alpha(it) ?: 0f) > 0f } == true) return true
        return SIDES.any { side ->
            // css-backgrounds-3 §3.2: no style (or none/hidden) = no border.
            val style = ValueExtractors.extractKeyword(last("Border${side}Style"))?.uppercase()
            style != null && style != "NONE" && style != "HIDDEN" &&
                // An absent colour is `currentcolor`, which is ink; a
                // declared alpha-0 one is a spacer (boundary-shaping-005).
                (alpha(last("Border${side}Color")) ?: 1f) > 0f
        }
    }

    /** sRGB alpha of a resolved wire colour (absent alpha = opaque), or null
     *  when the wire carries no resolved colour. */
    private fun alpha(data: JsonElement?): Float? {
        val srgb = (data as? JsonObject)?.get("srgb") as? JsonObject ?: return null
        return (srgb["a"] as? JsonPrimitive)?.floatOrNull ?: 1f
    }

    /** Is the line's content placed at the LEFT edge? A hugging box sits at
     *  its parent's left; `text-align: center|right` (or a right-to-left
     *  line) places the glyphs elsewhere, which today's filled box gets right
     *  for the text — so those keep it (css-text-3 §7.1). */
    private fun startsAtLineStart(effective: List<IRProperty>): Boolean {
        fun keyword(type: String): String? =
            ValueExtractors.extractKeyword(effective.lastOrNull { it.type == type }?.data)?.uppercase()
        return keyword("TextAlign") in setOf(null, "START", "LEFT") && keyword("Direction") != "RTL"
    }
}
