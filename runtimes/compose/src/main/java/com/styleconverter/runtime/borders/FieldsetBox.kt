package com.styleconverter.runtime.borders

// Wave 57 (lane L12, U2) — HTML §15.3.13: the first <legend> child of a
// <fieldset> is its RENDERED legend. It is shrink-to-fit, sits centred on the
// top border, and the border is not painted behind it. The native runtimes
// drew a fieldset as a plain div: no frame of its own, and the legend below
// the border.
//
// A pure rewrite, WPT capture only, called where a component's children have
// just been unboxed. A fieldset without a legend only gains the UA sheet's
// declarations. One with a legend becomes
//
//     box (margins, exact size)  >  frame  >  [legend, content]
//
// where FieldsetFrame draws the frame's bands around the two. Shapes this
// rewrite cannot size return null and are logged; they render as before.
// Twin of iOS StyleEngine/borders/FieldsetBox.swift.

import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonPrimitive

internal object FieldsetBox {

    /** The role of the generated frame; see [isFrame]. */
    const val FRAME_ROLE = "fieldset-frame"

    /**
     * Is [c] the frame this rewrite generates, which FieldsetFrame draws? The
     * role is only a word a document could carry too, and FieldsetFrame takes
     * exactly a legend and a content; anything else is drawn as an ordinary box.
     */
    fun isFrame(c: IRComponent, log: (String) -> Unit = { refuse(c, it) }): Boolean {
        if (c.role != FRAME_ROLE) return false                                  // the cheap test first
        if (c.children?.size == 2) return true
        log("a frame without exactly a legend and a content")
        return false
    }

    /** Widths that shrink to the content. */
    private val SHRINK_KEYWORDS = setOf("FIT_CONTENT", "MAX_CONTENT", "MIN_CONTENT")

    /** The declarations that the box keeps in another form, or not at all. */
    private val SIZE_TYPES = setOf("Width", "Height", "MinWidth", "BoxSizing")

    private val SIDE_MARGINS = setOf("MarginLeft", "MarginRight")

    /** What moves from the fieldset to its frame. */
    private fun isBand(type: String): Boolean =
        type.startsWith("Border") || type.startsWith("Padding") || type == "BackgroundColor"

    /**
     * [unboxed] drawn as a fieldset, or null when it is none (or unsupported).
     * [hasBox] is false for a `display: contents` element: unboxing already
     * stripped the declaration that says so.
     */
    fun resolve(unboxed: IRComponent, hasBox: Boolean): IRComponent? {
        if (unboxed._tag != "fieldset" || !hasBox) return null                  // the cheap test first
        // A state or media bucket could change any of the values read below.
        if (unboxed.selectors.isNotEmpty() || unboxed.media.isNotEmpty()) return refuse(unboxed, "buckets")
        if (FieldsetValues.hasLogical(unboxed.properties)) return refuse(unboxed, "logical sides")
        val props = FieldsetValues.withFieldsetDefaults(unboxed.properties)
        val index = unboxed.children.orEmpty().indexOfFirst(::isRenderedLegend)
        // Without a legend: the UA box alone; its tag says "already done".
        if (index < 0) return unboxed.copy(properties = props, _tag = "div")
        return framed(unboxed, props, index)
    }

    /** Only an in-flow legend with a box of its own is the rendered one
     *  (unboxing keeps a `display: contents` legend that has a pseudo-element). */
    private fun isRenderedLegend(c: IRComponent): Boolean =
        c._tag == "legend" &&
            FieldsetValues.keyword(c.properties, "Position") !in setOf("ABSOLUTE", "FIXED") &&
            FieldsetValues.keyword(c.properties, "Float") in setOf(null, "NONE") &&
            FieldsetValues.keyword(c.properties, "Display") !in setOf("NONE", "CONTENTS")

    /** The fieldset as box > frame > [legend, content]. */
    private fun framed(c: IRComponent, props: List<IRProperty>, index: Int): IRComponent? {
        unsupported(props)?.let { return refuse(c, it) }
        val rest = c.children.orEmpty().toMutableList()
        val legend = legendBox(rest.removeAt(index))
        for (side in listOf("Top", "Bottom")) {                                 // it would move the border too
            if ((FieldsetValues.px(legend.properties, "Margin$side") ?: 0.0) != 0.0) return refuse(c, "legend margin")
        }
        val content = contentBox(c, props, rest, legend)
        // The box: everything that is not a band, with a border-box size.
        val box = props.filter { !isBand(it.type) && it.type !in SIZE_TYPES }.toMutableList()
        box.removeAll { it.type == "Contain" && FieldsetValues.containsInlineSize(listOf(it)) }  // used up below
        val borderBox = FieldsetValues.keyword(props, "BoxSizing") == "BORDER_BOX"
        val width = FieldsetValues.px(props, "Width")
        if (width != null) {
            val band = if (borderBox) 0.0 else FieldsetValues.bands(props, "Left", "Right")
            box += FieldsetValues.size("Width", width + band)
        } else if (shrinks(props)) {
            val w = shrunkWidth(props, legend, content) ?: return refuse(c, "content-sized width")
            box += FieldsetValues.size("Width", w)
        }
        val frame = props.filter { isBand(it.type) || it.type == "Color" }.toMutableList()
        if (box.none { it.type == "Width" }) {
            // An auto width fills the parent minus the margins (CSS 2.1
            // §10.3.3); the frame does that sum, so the margins move to it.
            frame += box.filter { it.type in SIDE_MARGINS }
            box.removeAll { it.type in SIDE_MARGINS }
        }
        FieldsetValues.px(props, "Height")?.let { h ->
            val band = if (borderBox) 0.0 else FieldsetValues.bands(props, "Top", "Bottom")
            val used = FieldsetValues.size("Height", h + band)
            box += used
            frame += used                                                       // the bottom border's place
        }
        val frameBox = IRComponent(
            id = c.id + "#frame", name = c.name + "#frame", properties = frame,
            children = listOf(legend, content), role = FRAME_ROLE,
        )
        return c.copy(properties = box, children = listOf(frameBox), _text = null, runs = null, pseudos = null, _tag = "div")
    }

    /** The legend with the UA padding; size containment empties its auto width. */
    private fun legendBox(legend: IRComponent): IRComponent {
        val props = legend.properties.toMutableList()
        for (side in listOf("Left", "Right")) {
            if (props.none { it.type == "Padding$side" || it.type == "All" }) props += FieldsetValues.length("Padding$side", 2.0)
        }
        if (FieldsetValues.containsInlineSize(props) && props.none { it.type == "Width" }) {
            props.removeAll { it.type == "BoxSizing" }
            props += IRProperty("BoxSizing", JsonPrimitive("CONTENT_BOX"))
            props += FieldsetValues.size("Width", 0.0)
        }
        return legend.copy(properties = props)
    }

    /** The anonymous content box: the fieldset's padding around all the rest. */
    private fun contentBox(c: IRComponent, props: List<IRProperty>, rest: List<IRComponent>, legend: IRComponent) =
        com.styleconverter.runtime.typography.inline.TextRanges.taken(source = c, box = IRComponent(
            id = c.id + "#content", name = c.name + "#content",
            // A fieldset is a formatting context of its own.
            properties = props.filter { it.type.startsWith("Padding") } + IRProperty("Display", JsonPrimitive("FLOW_ROOT")) + held(props, rest),
            children = rest.ifEmpty { null }, _text = c._text, _tag = "div",
            runs = c.runs?.filter { it.child != legend.name },                   // the legend left the line
            pseudos = c.pseudos, paintOrder = c.paintOrder?.let { all -> idsIn(legend).let { gone -> all.filterNot { it.id in gone } } },
        ))

    /**
     * Wave 62: the absolute children of a positioned fieldset count from its padding box, and the generated box has the
     * margins inside and no border: this box has the right three sides. Its top lies below the legend, not below the border.
     */
    private fun held(props: List<IRProperty>, rest: List<IRComponent>): List<IRProperty> =
        if (FieldsetValues.keyword(props, "Position") in setOf("RELATIVE", "STICKY") &&
            rest.any { FieldsetValues.keyword(it.properties, "Position") == "ABSOLUTE" }) listOf(IRProperty("Position", JsonPrimitive("RELATIVE")))
        else emptyList()

    private fun idsIn(c: IRComponent): Set<String> = c.children.orEmpty().flatMapTo(hashSetOf(c.id), ::idsIn)

    /** Does the box take its width from its content? */
    private fun shrinks(props: List<IRProperty>): Boolean =
        FieldsetValues.keyword(props, "Width") in SHRINK_KEYWORDS ||
            FieldsetValues.keyword(props, "Float") !in setOf(null, "NONE") ||
            FieldsetValues.keyword(props, "Display") == "INLINE_BLOCK"

    /** The border-box width of a shrink-to-fit fieldset, if its content is fixed. */
    private fun shrunkWidth(props: List<IRProperty>, legend: IRComponent, content: IRComponent): Double? {
        val band = FieldsetValues.bands(props, "Left", "Right")
        if (FieldsetValues.containsInlineSize(props)) return band               // css-contain-3 §3.2
        val l = FieldsetValues.staticWidth(legend) ?: return null
        val inner = FieldsetValues.staticWidth(content) ?: return null
        val borders = FieldsetValues.border(props, "Left") + FieldsetValues.border(props, "Right")
        return maxOf(l + band, inner + borders)                                 // `content` holds the padding
    }

    /** Why a fieldset with a legend cannot be framed, or null. */
    private fun unsupported(props: List<IRProperty>): String? {
        val display = FieldsetValues.keyword(props, "Display") ?: "BLOCK"
        if (display !in setOf("BLOCK", "FLOW_ROOT", "INLINE_BLOCK")) return "display $display"
        if (FieldsetValues.keyword(props, "Position") in setOf("ABSOLUTE", "FIXED")) return "out of flow"
        if (FieldsetValues.keyword(props, "Direction") == "RTL") return "direction rtl"
        val otherRound = FieldsetRound.of(props) == null && props.any { it.type.endsWith("Radius") && FieldsetValues.px(props, it.type) != 0.0 }
        for (p in props) {
            // The frame draws straight bands over one colour, or one round line (FieldsetRound).
            if (p.type == "BackgroundImage" || p.type == "BoxShadow" || p.type.endsWith("Radius") && otherRound) return p.type
            if (p.type in setOf("MaxWidth", "MinHeight", "MaxHeight")) return p.type
            if (p.type == "Contain" && FieldsetValues.containsSize(p)) return "contain: size"   // no content height
            if (p.type == "MinWidth" && FieldsetValues.px(props, "MinWidth") != 0.0) return p.type
            if (p.type == "Width" || p.type == "Height") {                      // px, auto or a shrink keyword
                val word = FieldsetValues.keyword(props, p.type)
                val known = FieldsetValues.px(props, p.type) != null || word == "AUTO"
                if (!known && !(p.type == "Width" && word in SHRINK_KEYWORDS)) return p.type
            }
        }
        return null
    }

    /** Logged, never silent: the fieldset renders as an ordinary block. */
    private fun refuse(c: IRComponent, why: String): IRComponent? {
        PropertyTracker.logUnhandled("Fieldset", "${c.id} drawn as a plain block: $why")
        return null
    }
}
