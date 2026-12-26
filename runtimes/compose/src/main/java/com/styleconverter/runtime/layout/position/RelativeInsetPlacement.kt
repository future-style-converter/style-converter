package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors

/**
 * The inline insets of a `position: relative` box where the direction decides (wave 58, lane L44).
 * Twin of iOS `StyleEngine/layout/position/RelativeOffsetPlacement.swift`.
 *
 * [PositionApplier] moves the box by a physical offset and reads `inset-inline-start` as left and
 * `left` before `right`. Both are the left-to-right answers. Under right-to-left
 *  - `inset-inline-start` is the RIGHT inset (css-logical-1 §4.3), by the box's own direction;
 *  - of `left` and `right` together `right` wins (CSS 2.1 §9.4.3), by the container's direction.
 * So the insets are rewritten to the one physical side that counts, before anything reads them;
 * percentages stay percentages and shadows and backdrops see the same offset.
 */
internal object RelativeInsetPlacement {

    /** [properties] with at most one physical inline inset, or the same list where nothing changes. */
    fun resolve(properties: List<IRProperty>, ownRtl: Boolean, containerRtl: Boolean): List<IRProperty> {
        if (!ownRtl && !containerRtl) return properties
        if (ValueExtractors.extractKeyword(value(properties, "Position"))?.uppercase() != "RELATIVE") return properties
        // In vertical text the inline axis is not left to right: not modelled here.
        val vertical = ValueExtractors.extractKeyword(value(properties, "WritingMode"))
            ?.uppercase()?.startsWith("HORIZONTAL") == false
        if (vertical) return properties
        val left = inset(properties, "Left") ?: inset(properties, if (ownRtl) "InsetInlineEnd" else "InsetInlineStart")
        val right = inset(properties, "Right") ?: inset(properties, if (ownRtl) "InsetInlineStart" else "InsetInlineEnd")
        val used = when {
            left != null && (right == null || !containerRtl) -> left.copy(type = "Left")
            right != null -> right.copy(type = "Right")
            else -> return properties
        }
        val others = properties.filterNot { it.type in INLINE_INSETS }
        // A box with that one inset alone keeps its list.
        return if (others.size == properties.size - 1 && used in properties) properties else others + used
    }

    private val INLINE_INSETS = setOf("Left", "Right", "InsetInlineStart", "InsetInlineEnd")

    private fun value(properties: List<IRProperty>, type: String) = properties.lastOrNull { it.type == type }?.data

    /** The side as PositionConfig would read it: `auto` and what has no number are no inset. */
    private fun inset(properties: List<IRProperty>, type: String): IRProperty? =
        properties.lastOrNull { it.type == type }?.takeIf { ValueExtractors.extractDp(it.data) != null }
}
