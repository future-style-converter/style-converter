package com.styleconverter.runtime.spacing

// ── Wave 60 — the collapse plan of a block container on a page ───────────
// (collapse-plan-gives-up-for-whole-block)
//
// WHY. blockCollapsePlanFor gave up on the WHOLE container as soon as one child was
// outside its two-margin model: an inline child, a child taken out of flow, a removed
// one, a negative margin, an <hr>, or a nested block whose own first margin comes out
// through its edge. All margins of the container then stacked (32px between two
// paragraphs, not 16). On ordinary pages nearly every container has such a child. Here
// only the PAIR that cannot be judged keeps its margins; the others collapse.
//
// RULES (CSS 2.1 §8.3.1), one walk over the children in render order:
//  - out of flow or removed: no box, looked past;
//  - an empty block: its margins join the set that is being collected;
//  - a block: its top margin joins the set and ends it. The set is the largest positive
//    margin plus the most negative one, and becomes the gap;
//  - a line (own text, an inline-level child) and a child whose margins cannot be read
//    here end the set where they stand and keep what they declare;
//  - a set that touches an open edge of the container leaves through it (the plan's
//    hoist band), unless it is negative: then it stays inside. The margin of a
//    block that goes below a float before it does not leave either (wave 64): clearance
//    takes it up (§9.5.2).
// A nested block's margin is the one its own plan ends with, so a chain of any depth is
// one set. The nested block must then not paint its band itself:
// CollapsedMargin.ownsBands.
//
// Refused, by name in the log: a floated child of a block that FloatFlowHost did not take.
//
// Twin: StyleEngine/spacing/BlockMarginRun.swift on SwiftUI, same rules, same reasons.

import com.styleconverter.runtime.core.ir.AnonymousLine
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.renderer.ContentsUnboxing
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.layout.position.AncestorLift
import com.styleconverter.runtime.core.types.ValueExtractors

internal object BlockMarginRun {

    /** What a child is to the margins around it. */
    private sealed interface Part {
        /** No box in the flow. */
        data object Gone : Part
        /** Its own margins meet: the largest. */
        data class Empty(val margin: Float) : Part
        /** Ends the set, keeps its own margins. */
        data object Line : Part
        data class Block(val top: Float, val bottom: Float, val ownsBands: Boolean) : Part
    }

    /** A set of adjoining margins. */
    private data class Joined(val most: Float = 0f, val least: Float = 0f) {
        val px get() = most + least
        operator fun plus(margin: Float) = Joined(maxOf(most, margin), minOf(least, margin))
    }

    /** The plan, or the reason of a refusal, or neither when no margin is there. */
    data class Answer(val plan: BlockCollapsePlan?, val refusal: String? = null)

    /**
     * @param text the places of the container's own lines (TextAmongBlocks.breaks).
     * @param own the container's own margins.
     */
    fun plan(container: IRComponent, text: Set<Int>, own: CollapsedMargin, open: BlockMarginCollapse.HoistGates,
             within: UaBlockEdgeContext): Answer {
        val children = container.children.orEmpty()
        // A host of FloatFlowLayout counts its margins as if the floats were not there (§9.5).
        if (!container.flowsAroundFloats && children.any(::isFloated)) return Answer(null, "floated child")
        val parts = children.map { part(it, container, within) }
        val top = FloatArray(parts.size)
        val bottom = FloatArray(parts.size)
        val untouched = mutableSetOf<Int>()
        var set = Joined()
        var atTop = open.top              // nothing solid above yet, and the edge is open
        var bearer = -1                   // who carries the set when a line ends it
        var bearsBelow = false            // on its bottom (a block) or on its top (an empty box)
        var hoistTop = 0f
        // A line, or the closed end of the container: the set stays where it is.
        // Wave 62: the markers of absolute boxes in this set, each with the margin above it (§10.6.4).
        val marks = mutableMapOf<Int, Float>()
        fun settle() {
            // Behind the box that carries the set a marker stands below all of it already.
            marks.forEach { (i, px) -> top[i] = if (i > bearer && bearer >= 0) px - set.px else px }
            marks.clear()
            if (bearer < 0) return
            if (bearsBelow) bottom[bearer] = set.px else top[bearer] = set.px
        }
        fun line() {
            settle()
            set = Joined(); bearer = -1; atTop = false
        }
        parts.forEachIndexed { i, part ->
            if (i in text) line()
            when (part) {
                Part.Gone -> if (AncestorLift.isPlace(children[i]) && !atTop) marks[i] = set.px else untouched += i
                is Part.Empty -> {
                    set += part.margin
                    if (bearer < 0) { bearer = i; bearsBelow = false }
                }
                Part.Line -> { line(); untouched += i }
                is Part.Block -> {
                    // The gap is painted above this block, so below the markers in it.
                    marks.forEach { (m, px) -> top[m] = px }
                    marks.clear()
                    // Clearance puts its border edge at the end of the float, so nothing is left of a margin that met the
                    // container's (§9.5.2).
                    if (atTop && clearsFloat(children, i)) { atTop = false; set = Joined() } else set += part.top
                    if (atTop && set.least == 0f) hoistTop = band(set.px, own.topPx) else top[i] = set.px
                    set = Joined() + part.bottom
                    bearer = i; bearsBelow = true; atTop = false
                }
            }
        }
        // Without a block there is only what EmptyBlockMargins answers alone.
        if (parts.none { it is Part.Block }) return Answer(null)
        var hoistBottom = 0f
        if (parts.size in text || !open.bottom || set.least < 0f) settle()
        else {
            marks.forEach { (i, px) -> top[i] = px }
            if (bearer >= 0) hoistBottom = band(set.px, own.bottomPx)
        }
        if (parts.none { it is Part.Block && (it.top != 0f || it.bottom != 0f || it.ownsBands) || it is Part.Empty && it.margin != 0f }) return Answer(null)
        return Answer(BlockCollapsePlan(hoistTop, hoistBottom, parts.mapIndexed { i, p ->
            CollapsedMargin(top[i], bottom[i], ownsBands = p is Part.Block && p.ownsBands) }, untouched))
    }

    /** Does `clear` move the child at [i] below a float before it? */
    private fun clearsFloat(children: List<IRComponent>, i: Int): Boolean {
        fun side(c: IRComponent, type: String) = ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == type }?.data)?.uppercase()
        val clear = side(children[i], "Clear") ?: return false
        return clear != "NONE" && children.take(i).any { isFloated(it) && (clear == "BOTH" || side(it, "Float") == clear) }
    }

    /** What the set adds to the container's own margin when it joins it. */
    private fun band(set: Float, own: Float) = maxOf(set, own) - own

    /** The margins [child] brings into its parent, before they meet the others'; null when it keeps and draws its own
     *  (a float, a line, or one whose margins cannot be read). */
    fun sides(child: IRComponent, parent: IRComponent, within: UaBlockEdgeContext): CollapsedMargin? = when (val part = part(child, parent, within)) {
        Part.Gone, Part.Line -> null
        is Part.Empty -> CollapsedMargin(part.margin, part.margin)
        is Part.Block -> CollapsedMargin(part.top, part.bottom, ownsBands = part.ownsBands)
    }

    private fun part(child: IRComponent, parent: IRComponent, within: UaBlockEdgeContext): Part {
        if (AncestorLift.isPlace(child) || AnonymousLine.display(child) == "NONE" || ComponentRenderer.isOutOfFlowChild(child.properties) || isFloated(child)) return Part.Gone
        if (InlineLevel.holds(child) || bucketsDeclareMargins(child)) return Part.Line
        EmptyBlockMargins.collapsed(child, parent)?.let { return Part.Empty(it) }
        val own = edges(child, within) ?: return Part.Line
        // The margins that come out of a nested block, beyond its own; the same tree the renderer plans with.
        val box = ContentsUnboxing.resolve(child)
        val nested = if (ComponentRenderer.stacksBlocks(box)) ComponentRenderer.blockCollapsePlanFor(box, true, within).plan else null
        val above = nested?.hoistTopPx ?: 0f
        val below = nested?.hoistBottomPx ?: 0f
        return Part.Block(own.topPx + above, own.bottomPx + below, ownsBands = above > 0f || below > 0f)
    }

    private fun isFloated(c: IRComponent) = !ComponentRenderer.isOutOfFlowChild(c.properties) && AnonymousLine.display(c) != "NONE" &&
        c.properties.lastOrNull { it.type == "Float" }?.let { ValueExtractors.extractKeyword(it.data)?.uppercase() }.let { it != null && it != "NONE" }

    private fun bucketsDeclareMargins(c: IRComponent) =
        (c.selectors.asSequence().flatMap { it.properties } + c.media.asSequence().flatMap { it.properties })
            .any { it.type.startsWith("Margin") && it.type != "MarginTrim" }

    /** The child's own block margins: px, negative ones too, `auto` as 0 (§10.6.3). */
    private fun edges(child: IRComponent, within: UaBlockEdgeContext): CollapsedMargin? {
        within.edges(child, enabled = true)?.let { return it }
        val margin = MarginExtractor.extract(child.properties.map { it.type to it.data }).resolve(isRtl = false)
        fun px(value: MarginValue?): Float? = when (value) {
            null, MarginValue.Auto -> 0f
            is MarginValue.Length -> (value.value as? LengthValue.Exact)?.px?.toFloat()
        }
        val top = px(margin.top) ?: return null
        val bottom = px(margin.bottom) ?: return null
        // An edge the author left alone has the sheet's margin.
        val sheet = within.edges(child.copy(properties = child.properties.filterNot { it.type.startsWith("Margin") }), enabled = true)
        val names = child.properties.map { it.type }
        return CollapsedMargin(
            if ("MarginTop" in names || "MarginBlockStart" in names) top else sheet?.topPx ?: 0f,
            if ("MarginBottom" in names || "MarginBlockEnd" in names) bottom else sheet?.bottomPx ?: 0f)
    }
}
