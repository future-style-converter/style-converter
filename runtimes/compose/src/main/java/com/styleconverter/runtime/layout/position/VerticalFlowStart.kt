package com.styleconverter.runtime.layout.position

// Wave 56 (lane L16, U5a) — where content STARTS in a vertical container.
//
// An absolutely positioned box whose insets are all `auto` sits at its static
// position: where it would have been placed in normal flow (css-position-3
// §3.5.3). In a horizontal container that is the top-left corner, which is what
// the positioned-container branch assumes for everybody. In a vertical one the
// blocks stack sideways, so `vertical-rl` starts at the top RIGHT and
// `sideways-lr` at the BOTTOM left (css-writing-modes-4 §2.1, §3.2).
// text-decoration-inset-012 and -013 — one absolute heading in such a block —
// drew their heading at the top left on both natives.
//
// Swift twin: StyleEngine/layout/position/VerticalFlowStart.swift.

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.typography.text.TextExtractor
import com.styleconverter.runtime.typography.text.WritingModeValue

internal object VerticalFlowStart {

    /** The container corner flow starts from; false/false is the top left. */
    data class Corner(val right: Boolean, val bottom: Boolean)

    // Displays that lay their children out by their own rules (flex and grid
    // have their own static-position lanes); block containers are ours.
    private val BLOCK_DISPLAYS = setOf("BLOCK", "FLOW_ROOT", "INLINE_BLOCK", "LIST_ITEM")

    /**
     * The start corner of a writing mode, or null for a horizontal one.
     * Block start picks left or right, inline start picks top or bottom.
     */
    fun corner(mode: WritingModeValue, rtl: Boolean): Corner? {
        val right = when (mode) {
            // Horizontal containers keep every existing lane.
            WritingModeValue.HORIZONTAL_TB -> return null
            // The -rl modes stack their blocks from the right edge.
            WritingModeValue.VERTICAL_RL, WritingModeValue.SIDEWAYS_RL -> true
            // The -lr modes from the left edge.
            WritingModeValue.VERTICAL_LR, WritingModeValue.SIDEWAYS_LR -> false
        }
        // Lines run downwards, except in sideways-lr where they run upwards;
        // `direction: rtl` reverses either.
        return Corner(right, bottom = (mode == WritingModeValue.SIDEWAYS_LR) != rtl)
    }

    /**
     * The corner for the out-of-flow children of this container, or null when
     * the container is not one this rule covers.
     *
     * @param properties the container's inheritance-merged declarations
     * @param inFlowChildren how many children take part in its flow: any of
     *   them moves the static position away from the corner
     * @param hasText its own text would do the same
     */
    fun containerCorner(properties: List<IRProperty>, inFlowChildren: Int, hasText: Boolean): Corner? {
        // Only an empty flow leaves the static position at the very start.
        if (inFlowChildren > 0 || hasText) return null
        if (!isRelative(properties) || !isDefiniteBlock(properties)) return null
        val wm = TextExtractor.extractWritingModeConfig(properties.map { it.type to it.data })
        return corner(wm.writingMode, wm.isRtl)
    }

    /** Is the box `position: relative`? The positioned-container branch also
     *  takes a box with a transform, which keeps its lane. */
    fun isRelative(properties: List<IRProperty>): Boolean =
        PositionExtractor.extractPositionConfig(properties.map { it.type to it.data }).type == PositionType.RELATIVE

    /** A block container with a declared size on both axes: without one the
     *  far edges are not known when the child is placed. */
    fun isDefiniteBlock(properties: List<IRProperty>): Boolean {
        val display = properties.lastOrNull { it.type == "Display" }
            ?.let { ValueExtractors.extractKeyword(it.data) }?.uppercase()?.replace('-', '_')
        if (display != null && display !in BLOCK_DISPLAYS) return false
        // `auto` is a keyword on this wire; anything else is a length.
        return listOf("Width", "Height").all { type ->
            properties.lastOrNull { it.type == type }
                ?.let { ValueExtractors.extractKeyword(it.data)?.lowercase() != "auto" } ?: false
        }
    }

    /** Is this child absolute with every inset `auto`? One declared inset and
     *  the ordinary inset anchoring owns the box. */
    fun isStatic(child: List<IRProperty>): Boolean =
        PositionExtractor.extractPositionConfig(child.map { it.type to it.data }).type == PositionType.ABSOLUTE &&
            !OutOfFlowContainingBlock.declaresAnyInset(child)

    /** The left edge of a [size]-px box in a [container]-px one. */
    fun originPx(container: Int, size: Int, atEnd: Boolean): Int = if (atEnd) container - size else 0

    /**
     * The mount: measure the child free on its width — the block axis, where an
     * absolute box takes the size of its content — and against the container's
     * height, its available inline size (css-position-3 §4.3); then place it in
     * [corner]. Margins are part of the measured child, so they push it away
     * from the corner exactly as they do in flow.
     */
    fun mount(corner: Corner): Modifier = Modifier.layout { measurable, constraints ->
        val placeable = measurable.measure(
            Constraints(maxHeight = if (constraints.hasBoundedHeight) constraints.maxHeight else Constraints.Infinity))
        // The overlay fills the container, so its maximum IS the container;
        // an unbounded axis has no far edge and falls back to the child.
        val w = if (constraints.hasBoundedWidth) constraints.maxWidth else placeable.width
        val h = if (constraints.hasBoundedHeight) constraints.maxHeight else placeable.height
        layout(w, h) {
            // Physical sides on purpose: `place` never mirrors under rtl.
            placeable.place(
                x = originPx(w, placeable.width, corner.right),
                y = originPx(h, placeable.height, corner.bottom))
        }
    }
}
