package com.styleconverter.runtime.layout

// Wave 60 (floats, step S3). What the calculator reads of a box whose text goes around
// floats: its children in order, each as one of four kinds. No component in here.
//
// Twin: layout/FloatFlowPlan.swift on SwiftUI, same names.

/** Margins, or border and padding together, in CSS px. */
internal data class FloatFlowEdges(val top: Double = 0.0, val right: Double = 0.0, val bottom: Double = 0.0, val left: Double = 0.0) {
    val across: Double get() = left + right
    val down: Double get() = top + bottom
}

/**
 * One child of the host.
 *
 * @property insets border and padding: from the border box to the corner the child's own lines start at.
 * @property width border-box width when the child has one of its own; null takes what is left.
 * @property side where `auto` side margins put a box of its own width in the room there is: 0, 0.5 or 1.
 */
internal data class FloatItem(
    val id: String, val kind: Kind, val margins: FloatFlowEdges = FloatFlowEdges(), val insets: FloatFlowEdges = FloatFlowEdges(),
    val clear: FloatClear = FloatClear.NONE, val width: Double? = null, val side: Double = 0.0,
    /** `shape-outside` of a float. */
    val shape: FloatShape.Source? = null,
) {
    sealed interface Kind {
        /** Out of the flow, at one side. */
        data class Float(val edge: FloatEdge) : Kind
        /** A plain block: full width under the floats, only its lines get shorter. */
        data object Block : Kind
        /** A formatting context, a table or a picture: the whole box stands beside the floats (§9.5). */
        data object Box : Kind
        /** Drawn by code that cannot shorten its lines: it starts below the floats, and says why. */
        data class Below(val reason: String) : Kind
    }

    val isFloat: Boolean get() = kind is Kind.Float
}

/**
 * @property topIsOpen the first block's top margin leaves the host (CSS 2.1 §8.3.1), so floats in front of it
 *   start level with that block and not above it.
 * @property heldMargin a margin of the block above the first item, still to be collapsed.
 */
internal data class FloatFlowPlan(
    val hostID: String, val items: List<FloatItem>, val topIsOpen: Boolean = false, val heldMargin: Double = 0.0,
)
