// StylePageFlow.kt
// Page — wave 60: the top-level blocks stacked from top to bottom, moved out of
// the test app's composed canvas. Twin: SwiftUI StylePageFlow.swift.
package com.styleconverter.runtime.page

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.renderer.ComponentHost

/** The in-flow [roots] in one column, with their collapsed margins between them. */
@Composable
internal fun StylePageFlow(
    roots: List<IRComponent>,
    canvasPadding: CanvasPadding,
    canvasMargin: CanvasMargin,
    canvasBodyWidthPx: Float?,
    flowMinHeight: Dp?,
    flowWidth: Dp,
    /** On all of it, paddings and margins of the body included. */
    around: Modifier = Modifier,
) {
    // Wave 63: what belongs over a sticky root, itself a root or in one, is drawn by the column (StickyTurns).
    val turns = com.styleconverter.runtime.layout.position.StickyTurnsLayer
    val layer = turns.of(turns.BODY)
    if (layer != null) {
        turns.Recorded(layer) { StylePageFlow(roots, canvasPadding, canvasMargin, canvasBodyWidthPx, flowMinHeight, flowWidth, around) }
        return
    }
    // FIX 1 (UA default margins) — TITAN Round 4b — per-root effective UA
    // block margins, still the source of the HORIZONTAL blockquote/figure
    // insets below (IR-declared sides zeroed — the runtime's margin applier
    // renders those and wins over UA). Pure/testable helpers in UaBlockMargins.kt.
    val rootMargins = androidx.compose.runtime.remember(roots) {
        roots.map { root ->
            // Wave-17 out-of-flow roots (fixed, or absolute with no
            // positioned ancestor — the canvas root has none) are hoisted to
            // the canvas-root overlay and reserve NO flow space (pin S5), so
            // their UA margins must not inject gap Spacers either — a
            // browser collapses through an out-of-flow box as if it were
            // absent (CSS 2.1 §9.3.1). Same decision function the runtime's
            // hoist uses, so gap math and hoisting can never disagree.
            if (com.styleconverter.runtime.layout.position.CanvasRootHoist
                    .shouldHoistToCanvasRoot(root.properties, hasPositionedAncestor = false)
            ) UaMargins.ZERO
            else effectiveUaMargins(root)
        }
    }
    // RC-A4 (wave 19) — per-root VERTICAL stack plan. FIX 1 only folded the
    // UA-INJECTED margins; IR-DECLARED author margins rendered in full on
    // BOTH adjacent roots and STACKED (safe-001: 20px+20px = 96px root pitch
    // vs the ref's collapsed 76px — every later root drifted +20/40/60px).
    // The plan reads each root's declared block margins through the SAME
    // classifier the runtime's §8.3.1 machinery uses
    // (BlockMarginCollapse.blockMarginsOrNull over MarginExtractor.extract),
    // folds them into the collapsed-gap Spacers, and flags the root for a
    // block-margin STRIP via the LocalCollapsedMargin override channel the
    // renderer already honors. Auto/negative/relative/calc margins bail to
    // the FIX 1 behavior (never new wrongness). Wave-19 follow-up: roots
    // with ZERO flow footprint (canvas-hoisted, or RC1 static-position
    // under an active host) are margin-TRANSPARENT — §8.3.1 collapses the
    // neighbors' margins THROUGH them into ONE gap (see
    // collapsedRootStackGapsPx); only flow-sized out-of-flow roots still
    // bail.
    // wave-52 lane L2: the per-root plan is now the PURE
    // `composedRootStackPlan` in UaBlockMargins.kt (JVM-pinned on the
    // verbatim per-test IR, UaBlockMarginsTest U1–U6; Swift twin
    // UABlockMargin.composedRootStackPlan) — the wave-17…46 lambda that used
    // to live here, verbatim, plus two §8.3.1 corrections: T1 — an RC1
    // static-position root contributes (0,0) and KEEPS its declared margins
    // on the box (they were max()-joined into the collapse set and stripped:
    // clip-path-ellipse-006's `margin: 50px` abspos landed 16 px high); T2 —
    // an EMPTY in-flow root whose block margins are all in the fold collapses
    // THROUGH (text-decoration-propagation-shadow's `height: 0` `<p>`s emitted
    // 16 + 16 for Chrome's one 16). Whether the CanvasRootHoist.Host below
    // will ACTIVATE is decided once here through the SAME function the Host
    // runs (wave 21 A-RC7: any out-of-flow box), so margin transparency, the
    // z-order wrap and the renderer's footprint stay in lockstep.
    val hostActive = androidx.compose.runtime.remember(roots) {
        com.styleconverter.runtime.layout.position.CanvasRootHoist.hostActivates(roots)
    }
    // Wave 63: below a body that is a flex box or a grid they are items, whose margins do not meet.
    val areItems = androidx.compose.runtime.remember(roots) { bodyHasItems(roots) }
    val placeOfRoots = androidx.compose.runtime.remember(areItems) { com.styleconverter.runtime.layout.position.AbsoluteLayer.Items(hasItems = areItems) }
    val rootPlans = androidx.compose.runtime.remember(roots, flowWidth) {
        roots.map { root -> composedRootStackPlan(root, hostActive, flowWidth.value, areItems) }
    }
    // wave-52 lane L2 (T3): which roots the Column lifts above the flow —
    // CSS 2.1 Appendix E step 8 paints positioned descendants with
    // `z-index: auto` AFTER (above) in-flow content, but the RC1 slot mounted
    // in Column order and a LATER in-flow root painted over it
    // (css-flexbox/align-items-007's red `<img>` covered the abspos green:
    // wave51-fix android f 0.9966 colour-vetoed). Only an RC1 root with NO
    // declared z-index, no content and no later step-8 root is lifted (see
    // composedRootsPaintingAboveFlow: a `z-index: -1` box stays BELOW the
    // flow). Same host activation as the fold. Consumed by renderRootAt.
    val rootAboveFlow = androidx.compose.runtime.remember(roots) {
        composedRootsPaintingAboveFlow(roots, hostActive)
    }
    // Wave 64: in an app's page the body's margin and its first block's are one.
    val meeting = PageBodyMargin.meeting(
        roots, roots.firstOrNull { it.role == "body-root" }, (canvasMargin.insetTop + canvasMargin.offsetY).value, canvasMargin.insetBottom.value,
        framedTop = canvasPadding.top.value > 0f, framedBottom = canvasPadding.bottom.value > 0f, hasMinHeight = flowMinHeight != null)
    val rootGaps = androidx.compose.runtime.remember(rootPlans, meeting) {
        // Wave-19 follow-up: the transparency-aware fold — collapses the
        // whole {prev bottom, transparent roots' margins, next top} set to
        // ONE §8.3.1 max() gap instead of one gap per opaque neighbor.
        collapsedRootStackGapsPx(PageBodyMargin.letThrough(rootPlans, roots, meeting), meeting)
    }
    val sticky = com.styleconverter.runtime.layout.position.StickyPage.Local.current
    val walk = androidx.compose.runtime.remember(rootPlans, meeting) { RootWalk.of(roots, PageBodyMargin.letThrough(rootPlans, roots, meeting), rootGaps, meeting) }

    // Document flow: roots stacked top-to-bottom. FIX 1 injects the
    // COLLAPSED UA-default vertical margins as Spacers between roots so
    // the composed page reproduces the browser-ref's inter-`<p>` gaps
    // (rootGaps has size roots+1: [beforeFirst, between…, afterLast]).
    // Any horizontal UA inset (blockquote/figure 40px) wraps the root in
    // a start/end-padded Box. Mirrors the ref's block flow + the web
    // composed canvas's `margin: revert` on the stacked roots.
    // The 16dp canvas padding lives on THIS Column (moved off the
    // outer Box, wave 17) so in-flow content keeps the ref's padded
    // body geometry while the hoist overlay stays unpadded.
    // wave-24 B-RC5: the four sides come from the resolved pad
    // (16dp each unless the body-root declares its own), applied
    // as PHYSICAL start/end here because the WPT composed canvas
    // is always LTR-framed — see CanvasPadding's doc.
    // wave-52 lane L2 (M1): the body-root's DECLARED margin rides
    // THIS Column too — the in-flow stack only, never the Host's
    // hoisted overlay (CSS 2.1 §10.1: a static body is no
    // containing block; those anchor at the ICB). Positive sides
    // add to the resolved pad (margin + padding are additive
    // offsets on one axis, so the sum lands content where Chrome
    // does and the Column's width shrinks like the body's content
    // box); a negative top/left is an OFFSET, which is what
    // a negative body `margin-top` needs (padding cannot
    // pull content up). CanvasMargin.ZERO ⇒ this chain is the
    // wave-24 padding alone, byte-identical.
    Column(modifier = around.fillMaxWidth().padding(
        start  = canvasPadding.left + canvasMargin.insetLeft,
        top    = canvasPadding.top + canvasMargin.insetTop,
        end    = canvasPadding.right + canvasMargin.insetRight,
        bottom = canvasPadding.bottom + canvasMargin.insetBottom,
    ).offset(x = canvasMargin.offsetX, y = canvasMargin.offsetY)
        // Wave 60: the body's minimum height, less its paddings; nothing without one.
        .then(if (flowMinHeight == null) Modifier else Modifier.heightIn(min = flowMinHeight))
        // Wave 58: less the negative gaps between the roots.
        .shortenedByPulls(walk.pulls.totalPx)
        // Wave 63: the box that sticky roots may not leave. The first and the last gap leave a body without padding.
        .then(sticky?.let { page -> with(LocalDensity.current) {
            page.body(walk.pulls.gapsPx[0].dp.toPx(), walk.pulls.gapsPx[roots.size].dp.toPx(), canvasBodyWidthPx?.dp?.toPx()) } } ?: Modifier)
        // Wave 57 (L7 U1): the body's own width; identity without one.
        .canvasBodyWidth(canvasBodyWidthPx)
        .then(turns.shownBy(turns.BODY))) {
        // The inline rows among the roots and the gaps to emit
        // (RootWalk, ComposedRootInlineFlow.kt).
        val rootBoxes = walk.boxes
        val rootSegments = walk.segments
        val flowGaps = walk.pulls.gapsPx
        // The per-root render, extracted VERBATIM from the frozen
        // loop so both walks below emit the identical node for a
        // given root — only the PLACEMENT ever differs. wave-44
        // U3a: the COMPONENT now rides in as a parameter so the
        // run branch can hand in a margin-STRIPPED copy (the
        // packer owns a run member's margins; rendering them too
        // would fight the row's exact member constraints —
        // Compose margins are absolutePadding/offset). Every
        // other call site passes roots[i] unchanged.
        val renderRootAt: @androidx.compose.runtime.Composable (Int, com.styleconverter.runtime.core.ir.IRComponent) -> Unit = { i, root ->
            // RC-A4: a stripped root renders with its block margins
            // ZEROED through the runtime's §8.3.1 override channel
            // (the same substitution MarginApplier performs for
            // collapsing block children) — the declared values now
            // live in the collapsed gap Spacers instead, so adjacent
            // declared margins fold to max() like the browser.
            // Inline (left/right) margins are untouched by the
            // override and still render on the root. Renderers reset
            // the local for children, so the strip is root-only.
            // wave-26 (lane RES residual 3a): this root's HOIST
            // BAND is now folded into rootGaps above (see
            // withHoistBand), so the renderer must NOT emit it a
            // second time as padding outside the root's border
            // box. The channel names this exact root's id, and the
            // extractor's ids are hierarchical, so the suppression
            // cannot leak to a descendant container — no reset
            // plumbing, and nothing outside this loop is ever
            // suppressed.
            val hosted: @androidx.compose.runtime.Composable () -> Unit = {
                androidx.compose.runtime.CompositionLocalProvider(
                    com.styleconverter.runtime.spacing.BlockMarginCollapse
                        .LocalHoistBandSuppressedFor provides root.id,
                    // RC-A4 strip rides the SAME provider call: a
                    // stripped root's block margins are ZEROED
                    // (they live in the gap Spacers instead), an
                    // unstripped root keeps null = "no override",
                    // which is the channel's default and therefore
                    // byte-identical to the pre-wave-26 branch.
                    com.styleconverter.runtime.spacing.BlockMarginCollapse
                        .LocalCollapsedMargin provides
                        (if (rootPlans[i].stripDeclared)
                            com.styleconverter.runtime.spacing.CollapsedMargin(0f, 0f)
                        else null),
                    // Wave 63: an item keeps the margins of its children in it; the plan above counts on it.
                    com.styleconverter.runtime.layout.position.AbsoluteLayer.LocalItems provides placeOfRoots,
                ) { ComponentHost.Render(root) }
            }
            val m = rootMargins[i]
            // The in-flow node: a horizontal UA inset
            // (blockquote/figure) pads the root box left/right and
            // the runtime renders inside it; otherwise the host alone.
            val inFlow: @androidx.compose.runtime.Composable () -> Unit = {
                if (m.left > 0 || m.right > 0) {
                    Box(modifier = com.styleconverter.runtime.layout.position.StickyPage.order(root).padding(start = m.left.dp, end = m.right.dp)) {
                        hosted()
                    }
                } else {
                    // Wave 59: below a heading the page goes on where Chromium has it.
                    val end = HeadingRootEnd.of(roots, flowGaps, i)
                    if (end == null) hosted()
                    else Box(com.styleconverter.runtime.layout.position.StickyPage.order(root).endsLike(end), propagateMinConstraints = true) { hosted() }
                }
            }
            // Wave 58: moved up by the negative gaps above it.
            val pulled: @androidx.compose.runtime.Composable () -> Unit =
                { PulledRoot(walk.pulls.shiftPx[i], sticky?.plan?.level(root) ?: pulledRootZ(root.properties), inFlow) }
            if (sticky != null && rootAboveFlow[i]) {
                // Wave 63: beside a sticky box it has the level of one, so the later of the two is on top.
                Box(Modifier.zIndex(com.styleconverter.runtime.layout.position.StickyPaint.POSITIONED)) { pulled() }
            } else if (rootAboveFlow[i]) {
                // wave-52 lane L2 (T3) — CSS 2.1 Appendix E step 8:
                // the RC1 static-position root is a positioned box
                // with `z-index: auto`, painted AFTER all in-flow
                // roots of this stack (a declared z-index, a
                // content-bearing root, or a later step-8 root
                // keeps the wave-51 order — the else branch).
                // `Modifier.zIndex` reorders
                // the DRAW of this Column child above its siblings
                // without moving anything: the Box wraps the 0×0
                // zeroFlowAnchor report, so the Spacer arithmetic
                // and every slot origin are byte-identical. Hoisted
                // overlays (the Host's own Box, outside this Column)
                // still paint above it, as step 8's later-in-order
                // positioned boxes should. Both renderers already do
                // this for children of positioned containers; the
                // root stack was the one path left out.
                Box(modifier = Modifier.zIndex(1f)) { pulled() }
            } else {
                pulled()
            }
        }
        if (rootSegments == null) {
            // The FROZEN document flow: roots stacked top-to-bottom,
            // one gap Spacer above each.
            roots.indices.forEach { i ->
                // Gap ABOVE this root (collapsed with the previous root's
                // bottom margin; the first root's is its full top margin).
                if (flowGaps[i] > 0f) Spacer(Modifier.height(flowGaps[i].dp))
                renderRootAt(i, roots[i])
            }
        } else {
            RootSegments(rootSegments, rootBoxes, flowGaps, roots, renderRootAt)
        }
        // Trailing gap = the last root's (uncollapsed) bottom margin
        // (flowGaps IS rootGaps for a run-free document; when the
        // LAST root is a run member its declared bottom margin is
        // packer-owned and the neutralized entry emits 0 — the
        // browser consumes it inside the line box, §10.8).
        if (flowGaps[roots.size] > 0f) Spacer(Modifier.height(flowGaps[roots.size].dp))
    }
}
