package com.styleconverter.runtime.layout

// Wave 61 (repair R2) — a height in calc() under a height that only the layout knows.
//
// A stretched item of a flex row has a definite height (css-flexbox-1 §9.8), and so has the area of a grid item
// (css-grid-1 §9). `height: 50%` is read by the layout (SizingApplier); `calc(50% - 8px)` was `auto`, because the
// declarations are resolved before anything is measured. The share is taken here instead, in front of the box, and
// the box fills it. Nothing proposed: as high as its content, as css-sizing-3 §5.2.1 has it.
//
// Twin: StyleEngine/layout/LineShare.swift on SwiftUI, where a percentage needs it, too.

import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.variables.ContainingBlock
import com.styleconverter.runtime.core.variables.LengthShare
import com.styleconverter.runtime.sizing.BoxSizingKeyword
import com.styleconverter.runtime.sizing.ExactWidthOverflow
import com.styleconverter.runtime.sizing.SizingConfig
import com.styleconverter.runtime.sizing.SizingExtractor
import com.styleconverter.runtime.spacing.MarginApplier
import com.styleconverter.runtime.spacing.MarginExtractor
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.math.roundToInt

/**
 * @param margins of the box and @param band padding and borders of a content box, both in CSS px.
 * @param isItem a flex or grid container gives an item room for its margins, a block has taken them off already.
 */
internal data class LineShare(val text: String, val margins: Float, val band: Float, val isItem: Boolean) : LayoutModifier {

    /** What a box with this height takes of [room] CSS px; null: the content decides. */
    fun height(room: Float): Float? = LengthShare.px(text, if (isItem) room else room + margins)
        ?.let { it.coerceAtLeast(0f) + if (isItem) margins else 0f }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val wanted = if (constraints.hasBoundedHeight) height(constraints.maxHeight / density) else null
        if (wanted == null) return measurable.measure(constraints).let { layout(it.width, it.height) { it.placeRelative(0, 0) } }
        // Inside, 100% leaves the band out of the height it reports (PercentContentBoxBand).
        val room = (wanted * density).roundToInt()
        val (child, _) = ExactWidthOverflow.measureSpec(room, 0, constraints.maxHeight)
        val placeable = measurable.measure(constraints.copy(minHeight = child, maxHeight = child))
        val all = (placeable.height + band * density).roundToInt()
        return layout(placeable.width, all.coerceIn(constraints.minHeight, constraints.maxHeight)) { placeable.placeRelative(0, 0) }
    }

    companion object {
        private val HEIGHTS = setOf("Height", "BlockSize")
        private val FULL = JsonObject(mapOf("type" to JsonPrimitive("percentage"), "value" to JsonPrimitive(100.0)))

        /** The share a box asks for in a [block] whose height the layout knows and nobody here. */
        fun of(box: IRComponent, block: ContainingBlock, isItem: Boolean): LineShare? {
            if (!block.heightInLayout || block.heightPx != null) return null
            val text = ((box.properties.lastOrNull { it.type in HEIGHTS }?.data as? JsonObject)?.get("expr") as? JsonPrimitive)?.content ?: return null
            // A variable has no value here; without a share the resolver reads it.
            if ('%' !in text || "var(" in text || LengthShare.px(text, 100f) == null) return null
            val pairs = box.properties.map { it.type to it.data }
            val margins = MarginApplier.resolvedInsets(MarginExtractor.extract(pairs))
            return LineShare(text, margins.top.value + margins.bottom.value, band(SizingExtractor.extractSizingConfig(pairs, wptCaptureMode = true)), isItem)
        }

        private fun band(sizing: SizingConfig): Float = if (sizing.boxSizing == BoxSizingKeyword.CONTENT_BOX) sizing.contentBoxInflateY else 0f

        /** [box] as high as the room it is given. */
        fun filling(box: IRComponent): IRComponent =
            box.copy(properties = box.properties.filter { it.type !in HEIGHTS } + IRProperty("Height", FULL))
    }
}
