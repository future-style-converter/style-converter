package com.styleconverter.runtime.typography.inline

// Wave 58 (lane L31, U3) — `line-clamp` on an element whose lines are in its
// block children (`<div class="clamp"><p>…</p><p>…</p></div>`).
// css-overflow-4 §5: the lines are counted through the blocks, and the block
// ellipsis stands at the end of the last line before the clamp, in whichever
// block holds it (§4.2). The runtimes capped the element's HEIGHT only: the
// right lines were shown, without the marker (block-ellipsis-012).
//
// The first block with content gets the clamp handed down as a declaration of
// its own, with `followed` when content stands behind that block — so its text
// places the marker by the one rule every clamped run uses (ClampedRunLines).
// A block that is itself a container hands on the same way when it is drawn.
//
// What is NOT handed (the height cap stays, as before): the lines of a second
// or later block — how many the blocks before it take is known only after
// layout — and a first block that is no plain block box. Capture-gated by the
// caller. Twin of the SwiftUI runtime's ClampHandoff.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.typography.wrapping.DrawnLineClamp
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object ClampHandoff {

    /** Declarations that make a child something else than a block in the flow
     *  (out of flow, a formatting context of its own whose lines are not
     *  counted — css-overflow-4 §5 — or lines in another direction). */
    private val NOT_PLAIN = setOf(
        "Position", "Float", "Overflow", "OverflowX", "OverflowY", "WritingMode",
        "ColumnCount", "ColumnWidth", "LineClamp", "MaxLines")

    /** Does [kid] put anything on a line? */
    private fun hasContent(kid: IRComponent): Boolean {
        if (LineBoxChildMetrics.keyword(kid.properties, "Display") == "none") return false
        return !kid._text.isNullOrBlank() || !kid.children.isNullOrEmpty()
    }

    /** Out of the flow (CSS 2.1 §9.3, §9.5): such a box holds none of the
     *  clamped element's lines, so it is no content standing behind a block. */
    private fun outOfFlow(kid: IRComponent): Boolean {
        val position = LineBoxChildMetrics.keyword(kid.properties, "Position")
        if (position == "absolute" || position == "fixed") return true
        return LineBoxChildMetrics.keyword(kid.properties, "Float").let { it != null && it != "none" }
    }

    /** A block box in the flow of its parent. */
    private fun isPlainBlock(kid: IRComponent): Boolean {
        val display = LineBoxChildMetrics.keyword(kid.properties, "Display")
        if (display != null && display != "block") return false
        if (kid._tag == "br" || kid.role == "line-break") return false
        return kid.properties.none { it.type in NOT_PLAIN } && kid.selectors.isEmpty() && kid.media.isEmpty()
    }

    /** [root] with its clamp handed to the first block that has content, or the same instance. */
    fun resolve(root: IRComponent): IRComponent {
        val kids = root.children
        if (kids.isNullOrEmpty()) return root
        // A drawn fixed-count clamp only (`no-ellipsis` and `max-lines` draw no marker).
        val cap = DrawnLineClamp.cap(root.properties) ?: return root
        // Text of the element's own comes first: its lines are counted where it is drawn.
        if (!root._text.isNullOrBlank() || !root.runs.isNullOrEmpty()) return root
        val at = kids.indexOfFirst(::hasContent)
        if (at < 0) return root
        // A first block with a clamp of its own — handed here on an earlier
        // pass, or the author's — draws that clamp itself: nothing to hand
        // and nothing declined, so nothing to log.
        if (kids[at].properties.any { it.type == "LineClamp" }) return root
        if (!isPlainBlock(kids[at])) {
            // No silent fallthrough: named once per element, the height cap stays.
            runCatching { android.util.Log.i("ClampHandoff", "${root.name}: the first block is no plain block — height cap only") }
            return root
        }
        val followed = DrawnLineClamp.followed(root.properties) || kids.drop(at + 1).any { hasContent(it) && !outOfFlow(it) }
        val handed = IRProperty("LineClamp", buildJsonObject {
            put("type", "lines")
            put("count", cap)
            // Left out when false, like every optional key.
            if (followed) put("followed", true)
        })
        return root.copy(children = kids.mapIndexed { i, kid ->
            if (i == at) kid.copy(properties = kid.properties + handed) else kid
        })
    }
}
