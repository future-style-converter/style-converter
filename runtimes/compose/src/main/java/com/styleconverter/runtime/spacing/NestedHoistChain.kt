package com.styleconverter.runtime.spacing

// NestedHoistChain — wave 56, lane L12 (U2): does a nested block container
// really let a margin out through one of its edges?
//
// CSS 2.1 §8.3.1 margins collapse through any number of unpadded, unbordered
// block edges. ComponentRenderer.blockCollapsePlanFor models ONE level, so it
// refuses (bails B10 / B11) every container holding such a nested container.
// That refusal is only needed when the nested edge has a margin to let out.
// Measured: css-cascade/scope-implicit-005-print is
// `div > [p, div > template > div(100x100)]`. No box below the inner div has a
// margin, yet the bail threw away the plan and with it the `<p>`'s 16px UA
// margins, so text and square were painted 16-32px too high on both natives.
//
// The walk answers "false" only for a chain it can PROVE margin-free; every
// value or shape it cannot prove answers "true", which keeps the old bail.
//
// Twin: runtimes/swiftui/.../StyleEngine/spacing/NestedHoistChain.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.core.types.extractLength

object NestedHoistChain {

    // Block sizes that keep a box's two edges apart when they are positive
    // (§8.3.1: "zero or auto computed height", "min-height of zero").
    private val HEIGHT_TYPES = setOf("Height", "BlockSize", "MinHeight", "MinBlockSize")

    // Elements that paint their own content without any text or children on the
    // wire: they have extent although the IR leaf looks empty.
    private val REPLACED_TAGS = setOf(
        "img", "svg", "canvas", "video", "iframe", "object", "embed", "hr",
        "input", "button", "select", "textarea", "progress", "meter",
    )

    /**
     * True unless every margin that could leave [container] through the given
     * edge is provably zero.
     *
     * @param container a child already classified as an open-edged block
     *   container (ComponentRenderer.isNestedHoistChainChild).
     * @param edgeIsTop which edge touches the outer container.
     * @param within the context [container] sits in, for its UA margins' em.
     * @param isOpenContainer the renderer's own classifier, passed in so the
     *   two can never disagree about what "open-edged container" means.
     */
    fun edgeCarriesMargin(
        container: IRComponent,
        edgeIsTop: Boolean,
        within: UaBlockEdgeContext,
        isOpenContainer: (IRComponent, Boolean) -> Boolean,
    ): Boolean {
        // The children inherit from the container, not from what is above it.
        val inner = within.inside(container)
        // Walk inwards from the edge: only boxes with nothing solid between
        // them and the edge have margins adjoining it.
        val children = container.children.orEmpty()
        // The container's own text ends the walk where it stands (wave 57, L9
        // U7): a line box. Null cannot happen here, isOpenContainer asked first.
        val textAt = TextAmongBlocks.breaks(container) ?: return true
        for (i in if (edgeIsTop) children.indices else children.indices.reversed()) {
            // Text on the edge's side of this child: nothing further adjoins.
            if ((if (edgeIsTop) i else i + 1) in textAt) return false
            val child = children[i]
            // A removed or out-of-flow box has no margin in this chain (§8.3.1
            // is about in-flow boxes) and separates nothing: look past it.
            if (hasNoFlowBox(child)) continue
            // The child's own two margins, UA defaults included. A value the
            // static fold cannot read (auto / negative / %) is unprovable.
            // enabled = true: this is only asked in WPT capture, where the plan
            // folds the same UA defaults.
            val own = inner.edges(child, enabled = true) ?: return true
            if ((if (edgeIsTop) own.topPx else own.bottomPx) > 0f) return true
            // Follow the chain down through a further open-edged container.
            if (isOpenContainer(child, edgeIsTop) &&
                edgeCarriesMargin(child, edgeIsTop, inner, isOpenContainer)
            ) return true
            // A solid child ends the walk: nothing beyond it touches the edge.
            if (separatesEdges(child, container)) return false
            // A box that may be empty lets its far margin through as well.
            if (own.topPx > 0f || own.bottomPx > 0f) return true
        }
        // Nothing solid was found, so the whole container may be empty and the
        // OUTER siblings' margins would meet across it. The pairwise fold
        // cannot express that either: keep the bail.
        return true
    }

    /** `display: none`, a float, or an absolutely / fixed positioned box. */
    internal fun hasNoFlowBox(c: IRComponent): Boolean {
        val float = keyword(c, "Float")
        return keyword(c, "Display") == "NONE" ||
            (float != null && float != "NONE") ||
            keyword(c, "Position") in setOf("ABSOLUTE", "FIXED")
    }

    /** True when [c] provably has something between its top and bottom edge. */
    private fun separatesEdges(c: IRComponent, parent: IRComponent?): Boolean =
        // A line of text is a line box, which ends adjacency (§8.3.1).
        !c._text.isNullOrEmpty() ||
            // So is a list marker or generated text (wave 57, L9 U5).
            GeneratedLineBox.isIn(c, parent) ||
            // Replaced content and form controls have a box of their own.
            c._tag?.lowercase() in REPLACED_TAGS ||
            // A positive definite height or min-height.
            c.properties.any { it.type in HEIGHT_TYPES && isPositivePx(it) } ||
            // Padding, border or a formatting-context boundary. The height
            // types are left out of this question: they were judged by value
            // above, while the gate reads their mere presence.
            closesAnEdge(c) ||
            // Any in-flow descendant that does so.
            c.children.orEmpty().any { !hasNoFlowBox(it) && separatesEdges(it, c) }

    /** One of the two hoist gates is shut for a reason other than height. */
    private fun closesAnEdge(c: IRComponent): Boolean {
        val gates = BlockMarginCollapse.hoistGates(
            c.properties.filter { it.type !in HEIGHT_TYPES }.map { it.type to it.data }
        )
        return !gates.top || !gates.bottom
    }

    /** An exact length above zero (percentages and calc prove nothing here). */
    private fun isPositivePx(p: IRProperty): Boolean =
        (extractLength(p.data) as? LengthValue.Exact)?.let { it.px > 0.0 } == true

    /** A property's keyword, upper-cased with underscores, or null. */
    private fun keyword(c: IRComponent, type: String): String? =
        c.properties.firstOrNull { it.type == type }?.data
            ?.let { ValueExtractors.extractKeyword(it) }?.uppercase()?.replace('-', '_')
}
