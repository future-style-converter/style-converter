package com.styleconverter.runtime.typography.text

// Wave 57 (lane L6) — where the two flow axes of a VERTICAL box start, as
// physical sides. One table for every layout that has to turn its axes
// (flex: VerticalFlexAxes, tables: VerticalTableFlow).
//
// SwiftUI twin: StyleEngine/typography/writing/VerticalFlowSides.swift.

import com.styleconverter.runtime.core.ir.IRProperty

/** The start sides of a vertical box (css-writing-modes-4 §6.3, table). */
data class VerticalFlowSides(
    /** Blocks (rows, flex lines) run from the right: `-rl` modes. */
    val blockStartRight: Boolean,
    /** Text runs from the bottom: used direction rtl, or ltr in `sideways-lr`. */
    val inlineStartBottom: Boolean,
    /** The DECLARED `direction`: the one Compose mirrors a horizontal layout's
     *  row by, so what VerticalFlexAxes has to allow for, even under `upright`. */
    val rtl: Boolean,
) {
    companion object {
        /** The sides for the used [properties], or null in a horizontal mode. */
        fun of(properties: List<IRProperty>): VerticalFlowSides? {
            val config = TextExtractor.extractWritingModeConfig(properties.map { it.type to it.data })
            if (!config.isVertical) return null
            val mode = config.writingMode
            val rtl = config.direction == DirectionValue.RTL
            // css-writing-modes-4 §5.1: `text-orientation: upright` makes the USED
            // direction ltr, in vertical-rl / vertical-lr only (the property has
            // no effect in the sideways modes).
            val upright = config.textOrientation == TextOrientationValue.UPRIGHT &&
                (mode == WritingModeValue.VERTICAL_RL || mode == WritingModeValue.VERTICAL_LR)
            // `sideways-lr` turns its lines counter-clockwise: ltr runs upwards.
            val upwards = mode == WritingModeValue.SIDEWAYS_LR
            return VerticalFlowSides(
                blockStartRight = mode == WritingModeValue.VERTICAL_RL ||
                    mode == WritingModeValue.SIDEWAYS_RL,
                inlineStartBottom = (rtl && !upright) != upwards,
                rtl = rtl,
            )
        }
    }
}
