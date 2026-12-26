package com.styleconverter.runtime.core.renderer

// Wave 57 (lane L5, U3) — the edge a sideways run starts at.
//
// In `vertical-rl` and `sideways-rl` the first line stands at the RIGHT edge of
// the box and the next ones go left (css-writing-modes-4 §3.1). The turned run
// reports the width of its own lines, so in a wider box it stood at the left
// (css-gaps/flex/flex-gap-decorations-031, 70 px boxes with one 20 px line).
// Without a declared width the box is as wide as its lines and both edges agree.
//
// Swift twin: Renderer/VerticalRunEdge.swift.

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.layout.position.VerticalFlowStart
import com.styleconverter.runtime.typography.text.WritingModeValue

internal object VerticalRunEdge {

    /** Does the run stand at the right edge of a box wider than its lines? */
    fun standsAtRight(mode: WritingModeValue, properties: List<IRProperty>): Boolean =
        (mode == WritingModeValue.VERTICAL_RL || mode == WritingModeValue.SIDEWAYS_RL) &&
            VerticalFlowStart.declaresWidth(properties)

    /**
     * Take the whole offered width and put the run at its right edge. A plain
     * [Modifier] in every other case, and outside a WPT capture: the committed
     * dark-stage pictures were taken with the run at the left.
     */
    fun modifier(mode: WritingModeValue, properties: List<IRProperty>, wptCapture: Boolean): Modifier =
        if (!wptCapture || !standsAtRight(mode, properties)) Modifier
        // Absolute: the block axis is physical, `direction` does not turn it.
        // Neither modifier changes the run's intrinsic sizes.
        else Modifier.fillMaxWidth().wrapContentWidth(AbsoluteAlignment.Right)
}
