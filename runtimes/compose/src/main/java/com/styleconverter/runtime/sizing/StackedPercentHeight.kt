package com.styleconverter.runtime.sizing

import androidx.compose.runtime.compositionLocalOf
import com.styleconverter.runtime.columns.MultiColumnExtractor
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.variables.ContainingBlock
import com.styleconverter.runtime.core.variables.DynamicValueResolver
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put

/**
 * Wave 64: the share of a block that does not stand first in its parent.
 *
 * `<main style="height:100%">` with two blocks of `height: 50%`: each is half of `<main>` (CSS 2.1 §10.5). A Column offers
 * the second one only what the first has left, and half of that is a quarter. Where the height of the parent is known, the
 * share becomes the px it stands for. SwiftUI needs no twin: its blocks get the whole height offered.
 *
 * @property ids the children whose share is turned into px.
 * @property overflows the blocks are higher than the parent together, so its height must not limit them (ZeroHeightOverflow).
 */
internal data class StackedPercentHeight(val ids: Set<String>, val overflows: Boolean) {

    companion object {
        val NONE = StackedPercentHeight(emptySet(), false)

        /** What the parent around says; each component says its own for its children. */
        val Local = compositionLocalOf { NONE }

        private val TYPES = setOf("Height", "BlockSize", "MinHeight", "MinBlockSize", "MaxHeight", "MaxBlockSize")
        private val BLOCK_FLOW = setOf(null, "BLOCK", "FLOW_ROOT", "LIST_ITEM", "INLINE_BLOCK")

        /** For [component] with the resolved list [properties], itself in [around]. */
        fun of(component: IRComponent, properties: List<IRProperty>, around: ContainingBlock, wptCaptureMode: Boolean): StackedPercentHeight {
            val flow = component.children.orEmpty().filter {
                ContentHeightFloor.keyword(it.properties, "Position") !in setOf("ABSOLUTE", "FIXED") &&
                    ContentHeightFloor.keyword(it.properties, "Display") != "NONE"
            }
            if (flow.size < 2 || flow.none { c -> c.properties.any { percent(it) != null } }) return NONE
            if (ContentHeightFloor.keyword(properties, "Display") !in BLOCK_FLOW || MultiColumnExtractor.makesColumns(properties)) return NONE
            if (ContentHeightFloor.keyword(properties, "WritingMode") !in setOf(null, "HORIZONTAL_TB")) return NONE
            // Floats and boxes on a line stand beside each other, each with the whole height.
            if (flow.any { ContentHeightFloor.keyword(it.properties, "Float") !in setOf(null, "NONE") ||
                    ContentHeightFloor.keyword(it.properties, "Display").orEmpty().startsWith("INLINE") }) return NONE
            val height = DynamicValueResolver.childContainingBlock(properties, around, wptCaptureMode).heightPx ?: return NONE
            val known = flow.map { it.copy(properties = inPx(it.properties, height)) }
            val content = ContentHeightFloor.withMargins(properties, known) ?: 0.0
            // A scroller and a clip lay out their content by their own rules.
            val open = listOf("OverflowX", "OverflowY").all { ContentHeightFloor.keyword(properties, it) in setOf(null, "VISIBLE") }
            // Half a px is rounding. Without a limit the first share has no whole to count from either.
            return if (open && content > height + 0.5) StackedPercentHeight(flow.mapTo(HashSet()) { it.id }, overflows = true)
            else StackedPercentHeight(flow.drop(1).mapTo(HashSet()) { it.id }, overflows = false)
        }

        /** [properties] with every height in per cent as px of [whole]. */
        fun inPx(properties: List<IRProperty>, whole: Float): List<IRProperty> = properties.map { p ->
            percent(p)?.let { share -> p.copy(data = buildJsonObject { put("type", "length"); put("px", whole * share / 100.0) }) } ?: p
        }

        private fun percent(p: IRProperty): Double? = (p.data as? JsonObject)
            ?.takeIf { p.type in TYPES && (it["type"] as? JsonPrimitive)?.content == "percentage" }
            ?.let { (it["value"] as? JsonPrimitive)?.doubleOrNull }
    }
}
