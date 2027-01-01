// StylePageRows.kt
// Page — the top-level blocks of a page with inline rows among them, one item under the other (split from StylePageFlow, wave 63).
package com.styleconverter.runtime.page

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.layout.InlineBlockAtom

/** In the page's column: [render] draws the root of that number. [flowGaps]: the gap over each root. */
@Composable
internal fun RootSegments(rootSegments: List<InlineBlockAtom.RootSegment>, rootBoxes: List<InlineBlockAtom.RootBox?>, flowGaps: List<Float>, roots: List<IRComponent>, render: @Composable (Int, IRComponent) -> Unit) {
    // wave-34 H1 — the segment walk. A RUN of consecutive
    // inline-block roots becomes ONE §9.4.2 row item (the
    // gap above its FIRST member is the block gap that
    // still applies — the interior ones are gone because
    // inline-level siblings on a line box have none, which
    // H3 already proved via the probe); every other
    // segment is a single root stacked exactly as above.
    // wave-44 U3a: all Spacers read flowGaps — for run
    // members the declared-margin part now lives in the
    // row plan, for everything else flowGaps equals the
    // frozen rootGaps entry.
    rootSegments.forEach { seg ->
        val memberBoxes = seg.indices.mapNotNull { rootBoxes[it] }
        if (seg.isRun && memberBoxes.size == seg.indices.size) {
            val first = seg.indices.first()
            if (flowGaps[first] > 0f) Spacer(Modifier.height(flowGaps[first].dp))
            ComposedRootInlineRow(memberBoxes) {
                // wave-44 U3a — run members render with
                // their packer-owned margin declarations
                // stripped (the facade's shared rule, so
                // iOS strips the identical type set).
                seg.indices.forEach {
                    render(
                        it,
                        com.styleconverter.runtime.layout.InlineBlockAtom
                            .packedMarginStripped(roots[it]),
                    )
                }
            }
        } else {
            // A run whose boxes went missing between the plan
            // and here is a harness bug, not layout state:
            // stack its members like the frozen loop rather
            // than place them against a short plan.
            seg.indices.forEach { i ->
                if (flowGaps[i] > 0f) Spacer(Modifier.height(flowGaps[i].dp))
                render(i, roots[i])
            }
        }
    }
}
