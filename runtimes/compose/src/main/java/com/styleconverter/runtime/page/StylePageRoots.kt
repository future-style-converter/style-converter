// StylePageRoots.kt
// Page — wave 60: what the page's canvas reads out of a document, and the
// top-level blocks as it stacks them. Beside it: StylePageBodyBox.kt (the
// body's padding and margin), StylePageOwnedBody.kt (its minimum height, and who
// draws its box) and StylePageBackground.kt (what is painted behind the blocks). Twin: SwiftUI StylePageRoots.swift.
package com.styleconverter.runtime.page

import androidx.compose.ui.unit.Dp
import com.styleconverter.runtime.background.RootBackgroundPropagation
import com.styleconverter.runtime.core.ir.IRComponent

/**
 * The document as the page's canvas needs it. Pure reads, no drawing state.
 *
 * @property roots the top-level blocks as the document has them.
 * @property frame the white border the test pictures have round the page (0 in an app).
 */
internal class StylePageRoots(val roots: List<IRComponent>, val frame: Dp) {
    /** Frame plus the body's own padding per side. A body that holds the page's words and blocks itself
     *  is a box with that padding: counted here as well it stood on the page twice (wave 60, round 6). */
    val resolvedPadding: CanvasPadding = resolveComposedCanvasPadding(
        roots.filterNot { it.role == "body-root" && (!it.children.isNullOrEmpty() || !it._text.isNullOrBlank()) }, frame)

    /** The body's own margin per side. */
    val resolvedMargin: CanvasMargin = resolveComposedCanvasMargin(roots)
}

/**
 * wave-53 lane L3 — the two forest rewrites the composed canvas adds AFTER the
 * wave-52 M1 margin strip + T6 hoisted-UA-margin map (the composable applies
 * those first, verbatim, then calls this). Each is identity for a document it
 * does not concern, so 1431 of the 1435 documents come back unchanged:
 *  - item A: the body-root loses the image layers the canvas paints;
 *  - item B: a table body's in-flow run becomes one synthetic table (runtime
 *    TableBodyForest, CSS 2.1 §17.2.1 rule 2 + §8.3).
 * Commutes with T6 (that map touches canvas-hoisted roots only; neither step
 * here touches one). One function so ComposedCanvasTableBodyTest pins the
 * REAL chain the Column stacks.
 */
internal fun composedCanvasRoots(
    roots: List<IRComponent>,
    rootImagePlan: RootBackgroundPropagation.Plan?,
): List<IRComponent> {
    // Item A: the body-root minus the image layers the canvas owns.
    val owned = RootBackgroundPropagation.withCanvasOwnedRootBackground(roots, rootImagePlan)
    // Item B: a table body's in-flow run as one synthetic table (identity otherwise).
    val tabled = com.styleconverter.runtime.table.TableBodyForest.rewrite(owned)
    // wave-56 L13 (U2/U3): floated body children get a block parent, so the
    // runtime's float rules (CSS 2.1 §9.5) reach them (identity otherwise).
    // Wave 60: a page with a float among its blocks becomes one block (RootFloatFlow).
    val floated = com.styleconverter.runtime.layout.RootFloatFlow.rewrite(com.styleconverter.runtime.layout.RootFloatForest.rewrite(tabled))
    // wave-57 L10 U4: a one-item grid's used row and column (identity otherwise).
    val soled = com.styleconverter.runtime.layout.grid.GridSoleItem.rewrite(floated)
    // wave-58 L29 U4: form controls next to each other share a line (identity otherwise).
    // Wave 60: what makes no box is not there for the layout (identity otherwise).
    val drawn = com.styleconverter.runtime.layout.NoBox.pruned(com.styleconverter.runtime.layout.RootControlLine.rewrite(soled))
    // Wave 60: one line in the document's own measure stays one (identity without measured sizes).
    return com.styleconverter.runtime.layout.MeasuredLine.applied(drawn)
}
