package com.styleconverter.runtime.table

// wave-54 lane L2 (TB-android) — the CHROME of an ANONYMOUS table: the one
// table box this runtime fabricates itself (TableBodyForest's synthetic
// `#table` → `#row` → `#cell<k>` for a `display: table` body, CSS 2.1 §17.2.1
// rule 2). Two Compose table-renderer behaviours are wrong on it, and both
// were traced to the pixel on wave53-probe CSS2/css21-errata/s-11-1-1b-006
// android (tools/titan/results/wave54-plan/compose-table-body-cell.md §3):
//
//  D1 — the demo stroke. ComponentRenderer's `fabricatedCellBorder`
//       expression is TRUE for a table that DECLARES `Display` and has no
//       `_tag` — exactly the synthetic table — so TableApplier.TableCell
//       painted its 1-dp black "demo default" (NO CSS basis, see
//       TableApplier.LocalTableFabricatedCellBorder) around the empty
//       anonymous cell: the 76-px outline at x 24-43, rows 56-75.
//       §17.2.1: anonymous boxes carry no border (`border` is not inherited);
//       §17.6.1: in the separated model a cell paints only its OWN borders.
//  D2 — the first cell takes the block fill. The anonymous cell, first in
//       the `fillMaxWidth` TableRow, routes to the BLOCK path whose
//       composed-WPT `blockFlowWidth` is `fillMaxWidth()`, so it took the
//       whole 20-px shrink-to-fit table width; the td was then measured at
//       max-width 0 and ExactWidthOverflow painted its 20-px fill
//       start-anchored past its 0-wide slot (x 44-63). §17.5.2.2 (auto
//       layout, room available): each column gets its MAX-CONTENT width —
//       0 for the empty anonymous cell, 20 for the td.
//
// SCOPE — D2 is keyed on ONE marker only the forest creates
// (TableBodyForest.ANONYMOUS_ROLE). D1 was too, until wave 57 (lane L11, U1)
// took the stroke from EVERY table in WPT capture, in both border models: the
// renderer now passes `fabricatedDefault = !capture`.
//
// iOS needs none of this (TableSeparatedLayout sizes each cell at its ideal
// size and paints no demo stroke); web lets Chrome run §17.2.1 itself.

import androidx.compose.runtime.compositionLocalOf                  // the per-table hug switch
import androidx.compose.ui.Modifier                                    // hugColumn's receiver
import com.styleconverter.runtime.core.ir.IRComponent                  // chrome's input (the TABLE-routed box)
import com.styleconverter.runtime.core.renderer.ComposedTreeRules      // the shared row of loose cells
import com.styleconverter.runtime.layout.IntrinsicChannel              // the guarded max-content read

object TableCellHug {

    /**
     * Do the current table's cells take their column's max-content width
     * (§17.5.2.2) instead of the BLOCK path's fill? Provided per table by
     * `TableApplier.Table(cellsHugContent = …)`, so a nested table resets it
     * to its own value. `false` is the frozen behaviour of every table.
     */
    val LocalTableCellsHugContent = compositionLocalOf { false }

    /**
     * The two chrome decisions for one table box at the renderer's
     * `TableApplier.Table(…)` call.
     *
     * @property stroke may the separated-model cells paint the applier's
     *   demo default stroke (TableApplier.Table's `fabricatedCellBorder`).
     * @property hug do the cells size at max-content (`cellsHugContent`).
     */
    data class Chrome(val stroke: Boolean, val hug: Boolean)

    /**
     * Pure (component + one Boolean in, two Booleans out) so the whole
     * decision is pinned on the JVM against verbatim corpus payloads
     * (TableCellHugTest) — the TableBoxTree "extract the decision" idiom.
     *
     * @param component the box the renderer routed to `DisplayType.TABLE`.
     * @param fabricatedDefault may this host's tables show the demo stroke at
     *   all: `false` in WPT capture, `true` everywhere else.
     */
    fun chrome(component: IRComponent, fabricatedDefault: Boolean): Chrome {
        // The only box this runtime fabricates as a table (TableBodyForest).
        val anonymous = TableBodyForest.isAnonymous(component)
        return Chrome(
            // D1: §17.2.1 — an anonymous table's cells carry no border.
            stroke = fabricatedDefault && !anonymous,
            // D2: §17.5.2.2 — its columns take their max-content widths.
            // Wave 57 (L10 U6): so do those of a table CalcHeightCells rewrote.
            // Wave 58 (L30 U2): and of one whose loose cells got a shared row.
            hug = anonymous || CalcHeightCells.isRewritten(component) || ComposedTreeRules.hasSharedRow(component) ||
                (!fabricatedDefault && isAutoRow(component)),
        )
    }

    /**
     * Wave 58 (L7 U7) — is [table] ONE row of several cells, some without a width, and
     * without a width of its own? The first such cell took the whole row and pushed
     * the next one out (css-tables/baseline-empty-cell-001 lost its second cell). The
     * cells of several rows need one plan for all: not here.
     */
    private fun isAutoRow(table: IRComponent): Boolean {
        fun IRComponent.declares(type: String) = properties.any { it.type == type }
        // An absolute box in the table is no row of it (§9.3).
        val cells = TableRowBoxes.boxed(TableBoxTree.rowsOf(table.children, useUaTagDefaults = true))
            .filterNot(AnonymousTableFixup::isOutOfFlow)
            .singleOrNull()?.children ?: return false
        return cells.size > 1 && cells.any { !it.declares("Width") } &&
            !table.declares("Width") && !table.declares("TableLayout")
    }

    /** What TableApplier.TableCell adds of its own around a cell. */
    enum class DemoStroke { NONE, BOX, RIGHT_AND_BOTTOM }

    /**
     * Which demo stroke one cell gets (wave 57, lane L11 U1).
     *
     * @param fabricated the table's `fabricatedCellBorder`.
     * @param collapse is the table in the collapsing border model (§17.6.2)?
     * @param bordersShared do its cells already overlap on one shared border?
     */
    fun demoStroke(fabricated: Boolean, collapse: Boolean, bordersShared: Boolean): DemoStroke = when {
        !fabricated -> DemoStroke.NONE                  // real cell styling: nothing is added
        !collapse -> DemoStroke.BOX                     // separated demo cells: a full outline each
        // The cells carry the real shared border: a demo line would stand half a pixel beside it.
        bordersShared -> DemoStroke.NONE
        else -> DemoStroke.RIGHT_AND_BOTTOM             // two sides, so neighbours do not draw a line twice
    }

    /** Logged ONCE by IntrinsicChannel.probe when a cell subtree refuses the intrinsic read. */
    internal const val CELL_HUG_REFUSAL =
        "CSS 2.1 §17.5.2 column max-content skipped — this anonymous cell's " +
            "subtree has no intrinsic channel; the cell keeps the fill."
}

/**
 * Size a table cell at its max-content width when [enabled] (§17.5.2.2 auto
 * layout with room: each column gets its max-content width); otherwise the
 * receiver ITSELF, so a non-hugging table's modifier chain is the frozen one
 * node-for-node.
 *
 * Built on [IntrinsicChannel.widthAtMaxIntrinsic] — the same guarded
 * primitive TableApplier.Table already spends on the table's own
 * shrink-to-fit width (whose read on wave53-probe answered 20 = 0 + 20 for
 * this very subtree). The incoming Row bound still clamps the result, so
 * the used width is `min(max-content, remaining)`; on refusal (a
 * SubcomposeLayout below the cell) the cell keeps the fill, logged once
 * with [TableCellHug.CELL_HUG_REFUSAL] — never a dead capture.
 */
fun Modifier.hugColumn(enabled: Boolean): Modifier =
    if (!enabled) this                                                      // frozen chain, no extra node
    else with(IntrinsicChannel) {                                           // member-extension scope
        this@hugColumn.widthAtMaxIntrinsic(                                 // Modifier.width(IntrinsicSize.Max), guarded
            logTag = "TableCellHug",                                        // logcat points at THIS mechanism
            refusalContext = TableCellHug.CELL_HUG_REFUSAL,                 // what was skipped, what is kept
        )
    }
