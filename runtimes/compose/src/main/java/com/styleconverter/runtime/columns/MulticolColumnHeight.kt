package com.styleconverter.runtime.columns

import androidx.compose.runtime.MutableState
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import com.styleconverter.runtime.layout.IntrinsicChannel

/**
 * css-multicol-2 `column-height` with `column-wrap: nowrap`: ONE row of columns of a declared
 * height. The columns are as tall as `column-height`, not as the container, and content that does
 * not fit in `column-count` of them continues in further columns that overflow sideways
 * (css-multicol-1 §8.2). WPT css-multicol/column-height-005: a 50 x 400 box, two 25px columns of
 * 100px, a 400px child — four columns, a 100px square.
 *
 * Only that part of Level 2 is built. A `column-height` that makes ROWS (`column-wrap` auto or
 * wrap) is refused and logged; it keeps the Level 1 render. The Swift twin is
 * MulticolColumnHeight.swift, with the same rows in its tests.
 */
internal object MulticolColumnHeight {

    /** Above this many columns the replay costs more than the picture is worth (as MulticolOverfullColumns). */
    private const val MAX_COLUMNS = 64

    /** The height of the single row, or null when this pass has nothing to do or must refuse. */
    fun singleRowHeight(config: MultiColumnConfig, logFallback: (String) -> Unit): Dp? {
        // `auto`, absent, or a value without a px size: the Level 1 columns.
        val height = config.columnHeight?.takeIf { it.value > 0f } ?: return null
        // The initial `auto` computes to `wrap` once there is a column height.
        if (!config.columnNowrap) {
            logFallback("column-height with wrapping columns: rows of columns are not built")
            return null
        }
        // The rules are painted for `column-count` columns and the container's height.
        if (config.ruleStyle != ColumnRuleStyle.NONE) {
            logFallback("column-height with a column rule: the rules would keep the container's height")
            return null
        }
        return height
    }

    /** Why this pass cannot run on a container with a row height, or null when it can. */
    fun outOfReach(vertical: Boolean, widthKnown: Boolean): String? = when {
        // The slices run down a horizontal column; a vertical one is cut sideways.
        vertical -> "column-height in a vertical writing mode"
        // No used width, no used column width (css-multicol-1 §3).
        !widthKnown -> "column-height in a container of unknown width"
        else -> null
    }

    /**
     * How many columns a child of [childPx] needs at [rowPx] each; null when the caller's own
     * path is right already or this pass cannot know.
     */
    fun columnCount(childPx: Int, rowPx: Int, usedCount: Int, fillAuto: Boolean): Int? {
        // It fits in one column: nothing to break.
        if (rowPx <= 0 || childPx <= rowPx) return null
        val needed = (childPx.toLong() + rowPx - 1) / rowPx
        // Balancing content that fits makes shorter columns; that height is not worked out here.
        if (!fillAuto && needed <= usedCount) return null
        return if (needed > MAX_COLUMNS) null else needed.toInt()
    }

    /**
     * Measures and places the sole child and publishes one fragment per column for the caller's
     * drawWithContent replay. Null (before anything is measured) keeps the caller's own path.
     */
    fun MeasureScope.measureSingleRow(
        measurables: List<Measurable>,
        constraints: Constraints,
        // Null outside WPT capture, like in every other fragment pass.
        childSpecs: List<MulticolSpannerFlow.ChildSpec>?,
        config: MultiColumnConfig,
        usedCount: Int,
        columnWidthPx: Int,
        gapPx: Int,
        // True when the container has its own height, which it keeps.
        definiteBlockSize: Boolean,
        // Written only in the placement block (the B-RC6 contract of MultiColumnApplier).
        fragmentsBridge: MutableState<List<FragmentGeometry.Fragment>>,
        logFallback: (String) -> Unit
    ): MeasureResult? {
        // Asked first, so that a document without the property is never probed or logged.
        val rowPx = singleRowHeight(config, logFallback)?.roundToPx() ?: return null
        // Horizontal columns only, and a real column width.
        outOfReach(config.verticalWritingMode, constraints.maxWidth != Constraints.Infinity)?.let {
            logFallback(it)
            return null
        }
        val spec = childSpecs?.singleOrNull()
        val inFlow = spec != null && with(MulticolSpannerFlow) { spec.role.isFlow }
        // An empty box of a declared height may be cut anywhere; text and children may not.
        if (measurables.size != 1 || spec == null || !inFlow || spec.cloneDeclared ||
            !spec.explicitBlockSize || !spec.monolithicContent
        ) {
            logFallback("column-height on anything but one empty in-flow box with a declared height")
            return null
        }
        // An intrinsic question first: a measurable may be measured only once.
        val natural = IntrinsicChannel.probe(
            logTag = "MulticolColumnHeight",
            refusalContext = "the child has no intrinsic channel; its columns keep the container's height."
        ) { measurables[0].minIntrinsicHeight(columnWidthPx) } ?: return null
        val count = columnCount(natural, rowPx, usedCount, config.fill == ColumnFill.AUTO) ?: return null
        // One continuous box, cut into slices (css-break-3 §5.4 `slice`).
        val placeable = measurables[0].measure(
            constraints.copy(
                minWidth = 0, maxWidth = columnWidthPx, minHeight = 0, maxHeight = Constraints.Infinity
            )
        )
        val fragments = FragmentGeometry.fragmentGeometry(
            childBlockSizePx = placeable.height,
            columnBlockSizePx = rowPx,
            columnWidthPx = columnWidthPx,
            columnGapPx = gapPx,
            columnCount = count
        )
        // The further columns are ink overflow: they never widen the container.
        return layout(constraints.maxWidth, if (definiteBlockSize) constraints.maxHeight else rowPx) {
            fragmentsBridge.value = fragments
            // Placed once; every column comes from the replay.
            placeable.place(0, 0)
        }
    }
}
