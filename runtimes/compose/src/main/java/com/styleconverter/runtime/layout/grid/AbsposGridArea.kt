package com.styleconverter.runtime.layout.grid

// Wave 57 (lane L11, U5) — where an absolutely positioned child of a grid
// container stands: its GRID AREA and its alignment inside it.
//
// css-grid-1 §9.1: when the grid container is the child's containing block,
// the child's grid lines pick the containing block's edges; an `auto` line is
// the padding edge. Insets and the static position both work from that area.
// §9.2: otherwise the static position uses the container's content box, and
// the lines do not count (…-staticpos-align-self-002 against -001).
// The runtime ignored the lines, so every mark of the WPT family
// css-grid/abspos/grid-abspos-staticpos-* stood in the whole grid.
//
// Only plain numeric lines over px tracks are read; anything else keeps the
// whole box, as before. AbsposGridTracks (wave 59) turns `fr` and `auto` tracks
// and the names of areas into those first. All numbers are CSS px measured from the content box's
// start edges, so they can be compared 1:1 with the twin,
// AbsposGridArea.swift (AbsposGridAreaTest / AbsposGridAreaTests).

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.layout.flexbox.AbsposStaticAlignment
import com.styleconverter.runtime.layout.position.CanvasRootHoist
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlin.math.roundToInt

object AbsposGridArea {

    private val LEFT_INSETS = setOf("Left", "InsetInlineStart")
    private val TOP_INSETS = setOf("Top", "InsetBlockStart")

    /**
     * One logical axis of the area. [from] and [to] are distances from the
     * content box's START edge; [to] null = the content box's end edge.
     */
    data class Span(
        val from: Double = 0.0, val to: Double? = null,
        val beyondEnd: Double = 0.0,    // an `auto` end line is the padding edge: this far past the content box
        val onLines: Boolean = false,   // do the child's grid lines set it?
    )

    /** The plan for one PHYSICAL axis (x or y). */
    data class Axis(
        val span: Span,
        val factor: Double,             // 0 start · ½ center · 1 end, in the container's direction
        val safe: Boolean,              // css-align-3 §4.4: start when the child does not fit
        val reversed: Boolean,          // the container's start edge is the right / bottom one
        val insetOwned: Boolean = false, // css-position-3 §3.5: the child's own inset places it …
        val insetAnchor: Double? = null, // … from this edge of its area; null = from where it always did
    ) {
        /** Distance of the child's start side from the content box's start edge. */
        fun fromStart(child: Double, content: Double): Double {
            val end = span.to ?: (content + span.beyondEnd)
            val free = end - span.from - child                      // negative: the child overflows
            if (safe && free < 0) return span.from
            return span.from + free * factor
        }

        /** The same position as a left / top coordinate in the content box. */
        fun low(child: Double, content: Double): Double {
            val s = if (insetOwned) insetAnchor ?: 0.0 else fromStart(child, content)
            return if (reversed) content - s - child else s
        }
    }

    /** Both physical axes. */
    data class Plan(val x: Axis, val y: Axis)

    /**
     * @param container the grid container's MERGED declarations: `direction`
     *   and `writing-mode` inherited from an ancestor are in this list.
     * @param child the absolutely positioned child's own declarations.
     * @param hostRtl does the box stand in a right-to-left layout? It counts
     *   only when no element declares a direction: the host app's own locale.
     */
    fun plan(
        container: List<IRProperty>, child: List<IRProperty>, columnGap: Double, rowGap: Double,
        hostRtl: Boolean = false,
    ): Plan {
        val mode = keyword(container, "WritingMode")
        val vertical = isVertical(mode)
        // A declaration wins: `ltr` inside an rtl ancestor stays ltr.
        val rtl = keyword(container, "Direction")?.let { it == "RTL" } ?: hostRtl
        // Writing mode and direction inherit: an absent own value is the container's.
        val childMode = keyword(child, "WritingMode") ?: mode.orEmpty()
        val childRtl = (keyword(child, "Direction") ?: if (rtl) "RTL" else "LTR") == "RTL"
        // The child's own start side on each physical axis (for self-start / self-end).
        val childXFromRight = if (isVertical(childMode)) childMode.endsWith("RL") else childRtl
        val childYFromBottom = isVertical(childMode) && childRtl

        val inlineSpan = span(container, child, "GridTemplateColumns", "GridColumnStart", "GridColumnEnd",
            columnGap, "JustifyContent", if (vertical) "Top" to "Bottom" else if (rtl) "Right" to "Left" else "Left" to "Right")
        val blockSpan = span(container, child, "GridTemplateRows", "GridRowStart", "GridRowEnd",
            rowGap, "AlignContent", if (vertical) (if (mode!!.endsWith("RL")) "Right" to "Left" else "Left" to "Right") else "Top" to "Bottom")

        fun axis(inline: Boolean): Axis {
            val x = inline != vertical                               // horizontal text: inline is x
            val reversed = if (inline) rtl else vertical && mode!!.endsWith("RL")
            val childReversed = if (x) childXFromRight else childYFromBottom
            val (factor, safe) = alignment(container, child, inline, x, reversed, childReversed)
            val area = if (inline) inlineSpan else blockSpan
            // An inset counts from the area's edge. Only `left` / `top` do so
            // here: `right` and `bottom` keep the anchor they had (no page
            // combines them with grid lines).
            val startInset = child.any { it.type in if (x) LEFT_INSETS else TOP_INSETS }
            val owned = AbsposStaticAlignment.hasCrossInset(child, vertical = !x)
            val anchor = area.from.takeIf { startInset && !reversed && area.onLines }
            // An inset child of a vertical-rl grid also keeps its old corner, the left one.
            return Axis(area, factor, safe, reversed && (inline || !owned), owned, anchor)
        }
        return if (vertical) Plan(x = axis(inline = false), y = axis(inline = true))
        else Plan(x = axis(inline = true), y = axis(inline = false))
    }

    /** `justify-self` / `align-self` with its `*-items` fallback → factor and safety. */
    private fun alignment(
        container: List<IRProperty>, child: List<IRProperty>, inline: Boolean,
        x: Boolean, reversed: Boolean, childReversed: Boolean,
    ): Pair<Double, Boolean> {
        val own = selfValue(child, if (inline) "JustifySelf" else "AlignSelf", if (inline) "justify-self" else "align-self")
        // css-align-3 §6.1: only `auto` takes the container's value. An own
        // `normal` or `stretch` does not, and behaves as start on this box.
        val value = own?.takeIf { it != "AUTO" }
            ?: selfValue(container, if (inline) "JustifyItems" else "AlignItems", if (inline) "justify-items" else "align-items")
            ?: "NORMAL"
        val words = value.split(' ')
        val safe = "SAFE" in words
        val flipped = childReversed != reversed                      // the child starts at the other side
        return when (words.last()) {
            "CENTER", "ANCHOR_CENTER" -> 0.5 to safe
            "END", "FLEX_END" -> 1.0 to safe
            "SELF_START" -> (if (flipped) 1.0 else 0.0) to safe
            "SELF_END" -> (if (flipped) 0.0 else 1.0) to safe
            // Physical on a horizontal inline axis, start on a vertical one (§4.2).
            "LEFT" -> (if (x && reversed) 1.0 else 0.0) to safe
            "RIGHT" -> (if (x && !reversed) 1.0 else 0.0) to safe
            // §4.2 names `safe end` for `last baseline`, but the static position never
            // applies the safety: Chrome and the reference pages (a plain `alignEnd`)
            // let a mark that does not fit pass the start edge.
            "LAST_BASELINE" -> 1.0 to false
            // start, flex-start, normal, stretch, baseline.
            else -> 0.0 to safe
        }
    }

    /** One axis of the area; the whole content box when the lines cannot or must not be used. */
    private fun span(
        container: List<IRProperty>, child: List<IRProperty>, template: String, startType: String, endType: String,
        gap: Double, distribution: String, sides: Pair<String, String>,
    ): Span {
        // §9.1 needs the grid container to be the containing block.
        if (!CanvasRootHoist.establishesContainingBlock(container)) return Span()
        val start = data(child, startType); val end = data(child, endType)
        if (start == null && end == null) return Span()
        // A distributed track group starts elsewhere; no page combines the two.
        if (keyword(container, distribution) !in setOf(null, "NORMAL", "START", "FLEX_START", "STRETCH")) return Span()
        val tracks = tracks(data(container, template)) ?: return Span()
        val from = edge(start, tracks, gap, isEnd = false) ?: return Span()
        val to = edge(end, tracks, gap, isEnd = true) ?: return Span()
        val padStart = pixels(data(container, "Padding" + sides.first))
        val padEnd = pixels(data(container, "Padding" + sides.second))
        return Span(
            // An `auto` line is the padding edge.
            from = if (from.isNaN()) -padStart else from,
            to = if (to.isNaN()) null else to,
            beyondEnd = if (to.isNaN()) padEnd else 0.0,
            onLines = true,
        )
    }

    /** Position of one line; NaN = `auto`; null = a kind of line this helper does not read. */
    private fun edge(line: JsonElement?, tracks: List<Double>, gap: Double, isEnd: Boolean): Double? {
        val obj = line as? JsonObject
        val type = (obj?.get("type") as? JsonPrimitive)?.content ?: (line as? JsonPrimitive)?.content
        if (line == null || type.equals("auto", ignoreCase = true)) return Double.NaN
        if (type != "number") return null                            // span N, a name: not read
        val n = (obj?.get("number") as? JsonPrimitive)?.intOrNull ?: return null
        val index = if (n < 0) tracks.size + 1 + n else n - 1        // tracks before the line
        // §9.1: a line outside the explicit grid counts as `auto`.
        if (index !in 0..tracks.size) return Double.NaN
        val sum = tracks.take(index).sum()
        // The gap lies after an end line and before a start line.
        return sum + gap * (if (isEnd) (index - 1).coerceAtLeast(0) else index.coerceAtMost((tracks.size - 1).coerceAtLeast(0)))
    }

    /** The template as px, `repeat(n, …)` written out; null when a track has no fixed size. */
    private fun tracks(data: JsonElement?): List<Double>? {
        val out = mutableListOf<Double>()
        for (track in data as? JsonArray ?: return null) {
            val obj = track as? JsonObject ?: return null
            val times = (obj["repeat"] as? JsonPrimitive)?.intOrNull
            if (times != null) {
                val inner = tracks(obj["tracks"]) ?: return null
                repeat(times) { out += inner }
            } else out += (obj["px"] as? JsonPrimitive)?.doubleOrNull ?: return null
        }
        return out
    }

    private fun data(list: List<IRProperty>, type: String): JsonElement? = list.lastOrNull { it.type == type }?.data

    /** A px length, 0 for every other unit (none of the area pages uses one). */
    private fun pixels(data: JsonElement?): Double = ((data as? JsonObject)?.get("px") as? JsonPrimitive)?.doubleOrNull ?: 0.0

    internal fun isVertical(container: List<IRProperty>): Boolean = isVertical(keyword(container, "WritingMode"))

    private fun isVertical(mode: String?): Boolean = mode?.startsWith("VERTICAL") == true

    /** UPPER_SNAKE keyword of the last declaration of [type]. */
    private fun keyword(list: List<IRProperty>, type: String): String? = data(list, type)?.let(::word)

    private fun word(data: JsonElement): String? {
        val obj = data as? JsonObject
        // {"type":"raw","value":"safe end"} · {"type":"center"} · "CENTER"
        val text = ValueExtractors.extractKeyword(data) ?: (obj?.get("type") as? JsonPrimitive)?.content
        return text?.trim()?.uppercase()?.replace('-', '_')?.replace(Regex("\\s+"), " ")
    }

    /** An alignment value from the typed property, else from the Generic carrier of `safe …`. */
    private fun selfValue(list: List<IRProperty>, type: String, css: String): String? {
        val generic = list.lastOrNull {
            it.type == "Generic" && ((it.data as? JsonObject)?.get("propertyName") as? JsonPrimitive)?.content == css
        }?.data as? JsonObject
        return (keyword(list, type) ?: (generic?.get("rawValue") as? JsonPrimitive)?.let(::word))
            ?.replace("LAST BASELINE", "LAST_BASELINE")
    }

    /**
     * Measures the child at its own size and draws it at the plan's place in
     * the box this modifier fills (the container's content box). It reports
     * that box, so the child cannot size its containing block.
     */
    fun measure(plan: Plan): Modifier = measure { _, _ -> plan }

    /** The same for a plan that depends on the content box's width and height, in CSS px. */
    fun measure(planFor: (Double, Double) -> Plan): Modifier = Modifier.layout { measurable, constraints ->
        val placeable = measurable.measure(Constraints())            // css-position-3 §2.1: own size, may overflow
        val w = constraints.maxWidth; val h = constraints.maxHeight
        val scale = 1.dp.toPx().toDouble()                           // the plan is in CSS px
        val plan = planFor(w / scale, h / scale)
        layout(w, h) {
            placeable.place(                                         // physical: not mirrored under rtl
                x = (plan.x.low(placeable.width / scale, w / scale) * scale).roundToInt(),
                y = (plan.y.low(placeable.height / scale, h / scale) * scale).roundToInt(),
            )
        }
    }
}
