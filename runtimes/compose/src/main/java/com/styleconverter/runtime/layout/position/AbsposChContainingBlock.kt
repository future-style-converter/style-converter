package com.styleconverter.runtime.layout.position

// The size of a `ch`-sized box, published to its absolutely positioned children.
//
// `DynamicValueResolver.childContainingBlock` reads px and percentages only: it
// is pure, and `ch` needs the measured advance of "0" in the box's own font. A
// `height: 10ch` container therefore published an unknown height, and a child
// with `top: 0; bottom: 0` was never stretched — css-values/ch-unit-001 showed
// a red 102×101 square with a green 51×20 strip. The box itself was already
// drawn at the right size, by the sizing path; this file asks that same path.

import com.styleconverter.runtime.StyleApplier
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.extractLength
import com.styleconverter.runtime.core.variables.ContainingBlock
import com.styleconverter.runtime.core.variables.ContainingBlockBands
import com.styleconverter.runtime.spacing.resolveToDp
import com.styleconverter.runtime.spacing.usesChUnit

internal object AbsposChContainingBlock {

    /**
     * [block] with the `ch` axes filled in on the ABSPOS-ONLY channels
     * ([ContainingBlock.absWidthPx] / [ContainingBlock.absHeightPx]): in-flow
     * percentages already resolve in the layout pass and must not change.
     * Same instance when neither axis is a `ch` length (nearly every box).
     *
     * @param properties the publisher's merged, resolved properties — `ch`
     *   depends on the inherited font and writing mode.
     */
    fun filling(block: ContainingBlock, properties: List<IRProperty>): ContainingBlock {
        // Cheap test first: only an axis the px reader left unknown can be `ch`.
        val width = if (block.widthPx == null) chLength(properties, "Width", "InlineSize") else null
        val height = if (block.heightPx == null) chLength(properties, "Height", "BlockSize") else null
        if (width == null && height == null) return block
        // A border-box size still contains its bands; taking them off belongs to
        // childContainingBlock, so such a box stays unknown rather than wrong.
        if (ContainingBlockBands.subtracts(properties, wptCaptureMode = true)) return block
        // The very context the box's own frame is resolved with: measured "0",
        // rounded up to a whole device pixel, so parent and child edges meet.
        val ctx = StyleApplier.buildSpacingContext(StyleApplier.extractConfig(properties.map { it.type to it.data }), wptCaptureMode = true)
        fun px(v: LengthValue?): Float? = v?.let { resolveToDp(it, ctx).value }?.takeIf { it.isFinite() && it > 0f }
        return block.copy(absWidthPx = px(width) ?: block.absWidthPx, absHeightPx = px(height) ?: block.absHeightPx)
    }

    /** The first of [types] that is declared, when it is a `ch` length. */
    private fun chLength(properties: List<IRProperty>, vararg types: String): LengthValue? =
        types.firstNotNullOfOrNull { type -> properties.firstOrNull { it.type == type } }
            ?.let { extractLength(it.data) }?.takeIf { usesChUnit(it) }
}
