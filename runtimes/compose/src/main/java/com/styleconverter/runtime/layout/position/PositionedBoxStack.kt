package com.styleconverter.runtime.layout.position

// Wave 58 (lane L24, U8) — the in-flow children of a `position: relative` box
// stand below each other.
//
// `relative` moves a box after layout and leaves its inside a plain block
// container (CSS 2.1 §9.4.3). The renderer draws such a box as an overlay,
// which absolute children need, and laid the in-flow children on one spot too
// (WPT css-anchor-position/anchor-name-multicol-004: three stacked boxes, all
// at the top). SwiftUI stacks them already. A static box that holds absolute
// children because of its `transform` takes the same overlay and the same rule
// (anchor-position-multicol-002, -004).

import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.placement.ItemPlacementExtractor
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.layout.FloatLooseText
import com.styleconverter.runtime.lists.ListStyleExtractor
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal object PositionedBoxStack {

    enum class Mode {
        /** Every child on the overlay, as before: nothing to stack, or declined. */
        OVERLAY,
        /** No absolute child at all: the ordinary block flow. */
        FLOW,
        /** The in-flow children in one column, the absolute ones on the overlay. */
        COLUMN_AND_OVERLAY,
    }

    /**
     * How the children of the BLOCK container [box], relative or a containing
     * block by its transform, are laid out.
     * [clearanceCovers] = a FloatClearance plan places the floats inside it.
     */
    fun mode(box: IRComponent, clearanceCovers: Boolean): Mode {
        val children = box.children.orEmpty()
        val inFlow = children.filter(::isInFlow)
        // One child has nothing to stand below; the overlay is its flow.
        if (inFlow.count { it._tag?.lowercase() != "br" } < 2) return Mode.OVERLAY
        // A negative z-index child sinks below the overlay's own backdrop layer.
        if (inFlow.any { (ItemPlacementExtractor.zIndex(it.properties) ?: 0) < 0 }) return Mode.OVERLAY
        // Wave 59 (L9): text that FloatLooseText put behind a row of floats stands below that row.
        val belowRow = inFlow.any { FloatLooseText.MARK in it.id }
        if (!clearanceCovers && !belowRow && !floatsAreCleared(inFlow)) return Mode.OVERLAY
        if (inFlow.size == children.size) return Mode.FLOW
        // Declined with absolute children beside them: markers and runs count
        // the original child list, an own marker would be drawn twice, a
        // z-index in the column could not compare with the overlay, and a
        // vertical flow does not stack downwards.
        val declined = ListStyleExtractor.uaMarkerDefault(box._tag?.lowercase()) != null ||
            !box.runs.isNullOrEmpty() ||
            keyword(box, "Display") == "LIST_ITEM" ||
            keyword(box, "WritingMode")?.startsWith("HORIZONTAL") == false ||
            inFlow.any { c -> c.properties.any { it.type == "ZIndex" } }
        return if (declined) Mode.OVERLAY else Mode.COLUMN_AND_OVERLAY
    }

    /** [box] with its in-flow children only: what the column renders. */
    fun column(box: IRComponent): IRComponent = box.copy(
        children = box.children.orEmpty().filter(::isInFlow),
        // Drawn once already, by the call that holds the overlay.
        _text = null, pseudos = null,
    )

    /**
     * The column may be higher than the box (CSS 2.1 §11.1.1: it overflows). A
     * percentage height needs the bounded constraint, so it keeps it.
     */
    fun columnModifier(box: IRComponent): Modifier {
        val percent = box.children.orEmpty().any { c ->
            c.properties.any {
                it.type in HEIGHTS && ((it.data as? JsonObject)?.get("type") as? JsonPrimitive)
                    ?.contentOrNull == "percentage"
            }
        }
        return if (percent) Modifier.fillMaxWidth()
        else Modifier.fillMaxWidth().wrapContentHeight(align = Alignment.Top, unbounded = true)
    }

    /** Part of the flow: not absolute, not fixed, and it makes a box at all. */
    fun isInFlow(c: IRComponent): Boolean =
        keyword(c, "Position").let { it != "ABSOLUTE" && it != "FIXED" } && keyword(c, "Display") != "NONE"

    /**
     * A float has no height in the flow (§9.5), but the block loop gives it its
     * own. The two agree only when the next box clears it and starts exactly at
     * its bottom edge, so without a zero top margin the overlay stays.
     */
    private fun floatsAreCleared(inFlow: List<IRComponent>): Boolean {
        val first = inFlow.indexOfFirst(::floats)
        if (first < 0) return true
        val side = keyword(inFlow[first], "Float")
        val next = inFlow.getOrNull(first + 1) ?: return false
        val clears = keyword(next, "Clear").let { it == "BOTH" || it == side }
        val margin = next.properties.filter { it.type == "MarginTop" || it.type == "MarginBlockStart" }
            .any { ValueExtractors.extractDp(it.data)?.value != 0f }
        return first == 0 && clears && !margin && !floats(next) && inFlow.drop(2).none(::floats)
    }

    private fun floats(c: IRComponent): Boolean = keyword(c, "Float").let { it != null && it != "NONE" }

    private fun keyword(c: IRComponent, type: String): String? =
        c.properties.firstOrNull { it.type == type }
            ?.let { ValueExtractors.extractKeyword(it.data)?.uppercase()?.replace('-', '_') }

    private val HEIGHTS = setOf("Height", "BlockSize")
}
