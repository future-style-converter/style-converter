package com.styleconverter.runtime.table

// Wave 60, round 3. CSS 2.1 §17.4: the box around a table and its caption is as wide as the
// grid; the caption is a block in it, whose text breaks there. So the caption never asks for
// more than its longest word, or a long one would widen the table.

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.unit.Constraints
import com.styleconverter.runtime.core.ir.IRComponent

internal object CaptionWidth : LayoutModifier {

    fun modifier(box: IRComponent): Modifier =
        if (TableBoxTree.roleOf(box, useUaTagDefaults = true) == TableBoxTree.Role.CAPTION) this else Modifier

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult =
        measurable.measure(constraints).let { p -> layout(p.width, p.height) { p.place(0, 0) } }

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int =
        measurable.minIntrinsicWidth(height)
}
